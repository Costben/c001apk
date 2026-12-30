package app.awavenue.c001apk.data.stores

import app.awavenue.c001apk.data.stores.StoreCrypto.isHexSha256
import app.awavenue.c001apk.data.stores.StoreCrypto.upgradeHttps
import app.awavenue.c001apk.data.stores.StoreCrypto.urlEncodeParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.math.absoluteValue

/**
 * Anonymous Huawei AppGallery client ported from `HSSkyBoy/AppMarket` (Apache-2.0)
 * `HuaweiProtocol.kt`, `HuaweiApi.kt`, and `HuaweiModels.kt`.
 */
internal class HuaweiStoreClient(
    baseClient: OkHttpClient,
    installSeed: String = "c001apk-huawei-anonymous",
    private val supportedAbis: () -> List<String> = ::deviceSupportedAbis,
) : StoreClient {
    override val source: StoreSource = StoreSource.HUAWEI

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val installId: String = deterministicUuid(installSeed)
    private val deviceId: String = StoreCrypto.sha256Hex(installId)
    private val sessionMutex = Mutex()

    @Volatile
    private var cachedSessionSign: String? = null

    override suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate> {
        val candidates = installed.filter { it.packageName.isNotBlank() && it.versionCode > 0L }
        if (candidates.isEmpty()) return emptyList()
        return withTimeoutOrNull(16_000L) {
            withContext(Dispatchers.IO) {
                candidates.chunked(UPDATE_BATCH_SIZE).flatMap { batch ->
                    runCatching { requestUpdatesBatch(batch) }.getOrDefault(emptyList())
                }.distinctBy { it.packageName }
            }
        }.orEmpty()
    }

    override suspend fun lookupPackage(installed: StorePackage): StoreUpdate? {
        if (installed.packageName.isBlank()) return null
        return withTimeoutOrNull(10_000L) {
            withContext(Dispatchers.IO) {
                runCatching { fetchDetail(installed.packageName) }.getOrNull()
            }
        }
    }

    override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload =
        withContext(Dispatchers.IO) {
            val detail = runCatching { fetchDetail(update.packageName) }.getOrNull()
            val candidate = detail?.takeIf { it.versionCode >= update.versionCode } ?: update
            val url = candidate.downloadUrl.ifBlank { candidate.metadata["downloadUrl"].orEmpty() }.upgradeHttps()
            if (!url.startsWith("https://", ignoreCase = true)) {
                throw IllegalStateException("华为应用市场未返回安全的完整包地址")
            }
            if (isQuickApp(url)) {
                throw IllegalStateException("暂不支持快应用安装包")
            }
            val sha256 = candidate.metadata["sha256"].orEmpty().lowercase().takeIf { it.isHexSha256() }
                ?: update.metadata["sha256"].orEmpty().lowercase().takeIf { it.isHexSha256() }
                .orEmpty()
            StoreDownload(
                url = url,
                expectedDigest = sha256,
                sizeBytes = candidate.sizeBytes.takeIf { it > 0L } ?: update.sizeBytes,
            )
        }

    private suspend fun requestUpdatesBatch(batch: List<StorePackage>): List<StoreUpdate> {
        val appBits = if (is64BitAbiList(supportedAbis())) 2 else 1
        val params = buildJsonArray {
            batch.forEach { item ->
                add(
                    buildJsonObject {
                        put("package", item.packageName)
                        put("versionCode", item.versionCode)
                        put("oldVersion", item.versionName)
                        put("targetSdkVersion", 35)
                        put("fSha2", "")
                        put("appBits", appBits)
                        put("pkgMode", 0)
                        put("isPre", if (item.isSystemApp) 2 else 0)
                        put("maple", 0)
                        put("installationFree", 0)
                        put("shellApkVer", 0)
                    },
                )
            }
        }
        val fields = mapOf(
            "json" to buildJsonObject { put("params", params) }.toString(),
            "supportDiffTypes" to "[0]",
            "maxMem" to "4194304",
            "isWlanIdle" to "0",
            "isFetchAllGxxApps" to "0",
            "installCheck" to "0",
            "isFullUpgrade" to "0",
        )
        val root = post(method = "client.diffUpgrade2", version = "1.2", fields = fields)
        val requested = batch.mapTo(hashSetOf()) { it.packageName.lowercase() }
        val items = (root.arr("list").objects() + root.arr("notRcmList").objects())
        return items.mapNotNull { item ->
            val pkg = item.str("package").ifBlank { item.str("packageName") }.trim()
            if (pkg.isBlank() || pkg.lowercase() !in requested) return@mapNotNull null
            parseRecord(item, isUpdateList = true)
        }
    }

    private suspend fun fetchDetail(packageName: String): StoreUpdate? {
        val batchRoot = runCatching {
            post(
                method = "client.batchAppDetail",
                version = API_VERSION,
                fields = mapOf("idType" to "2", "idList" to packageName),
            )
        }.getOrNull()
        batchRoot?.arr("appList")?.objects()
            ?.mapNotNull { parseRecord(it, isUpdateList = false) }
            ?.filter { it.packageName.equals(packageName, ignoreCase = true) }
            ?.maxByOrNull { it.versionCode }
            ?.let { return it }

        val detailRoot = post(
            method = "client.appDetailById",
            version = API_VERSION,
            fields = mapOf("package" to packageName),
        )
        return detailRoot.arr("detailInfo").objects()
            .mapNotNull { parseRecord(it, isUpdateList = false) }
            .filter { it.packageName.equals(packageName, ignoreCase = true) }
            .maxByOrNull { it.versionCode }
    }

    private fun parseRecord(value: JsonObject, isUpdateList: Boolean): StoreUpdate? {
        val pkg = value.str("package").ifBlank { value.str("packageName") }.trim()
        val versionCode = value.long("versionCode")
        if (pkg.isBlank() || versionCode <= 0L) return null
        if (value.int("btnDisable") != 0) return null
        if (value.int("packingType") != 0 || value.long("bundleSize") > 0L) return null

        val rawUrl = if (isUpdateList) {
            val isDiff = value.int("isDiff") != 0 || value.long("diffSize") > 0L
            value.str("fullDownUrl").ifBlank { if (!isDiff) value.str("downurl") else "" }
        } else {
            value.str("downurl").ifBlank { value.str("url") }
        }.upgradeHttps()
        if (isQuickApp(rawUrl)) return null

        val sha256 = value.str("sha256").lowercase().takeIf { it.isHexSha256() }.orEmpty()
        val signers = value.arr("sSha2").strings().map { it.lowercase() }.filter { it.isHexSha256() }
        val size = value.long("fullSize", value.long("size")).coerceAtLeast(0L)
        val rawId = value.str("appid").ifBlank { value.str("id") }
        val versionName = if (isUpdateList) {
            value.str("version").ifBlank { value.str("appVersionName").ifBlank { value.str("versionName") } }
        } else {
            value.str("versionName").ifBlank { value.str("appVersionName").ifBlank { value.str("version") } }
        }
        return StoreUpdate(
            packageName = pkg,
            displayName = value.str("name").ifBlank { value.str("appName") }.ifBlank { pkg },
            versionName = versionName,
            versionCode = versionCode,
            sizeBytes = size,
            changeLog = value.str("newFeatures"),
            iconUrl = value.str("icoUri").ifBlank { value.str("icon") }.upgradeHttps(),
            source = StoreSource.HUAWEI,
            appId = numericId(rawId),
            downloadUrl = rawUrl,
            requiredSigners = signers,
            metadata = buildMap {
                if (sha256.isNotBlank()) put("sha256", sha256)
                if (rawUrl.isNotBlank()) put("downloadUrl", rawUrl)
            },
        )
    }

    private suspend fun post(
        method: String,
        version: String,
        fields: Map<String, String>,
    ): JsonObject {
        var sign = ensureSessionSign()
        var response = rawPost(method, version, sign, fields)
        if (isSessionFailure(response)) {
            cachedSessionSign = null
            sign = ensureSessionSign(force = true)
            response = rawPost(method, version, sign, fields)
        }
        val code = response.int("rtnCode", response.str("rtnCode").toIntOrNull() ?: 0)
        if (code != 0) throw IllegalStateException("华为应用市场返回错误码 $code")
        return response
    }

    private suspend fun ensureSessionSign(force: Boolean = false): String {
        if (!force) cachedSessionSign?.let { return it }
        return sessionMutex.withLock {
            if (!force) cachedSessionSign?.let { return@withLock it }
            val root = rawPost(FRONT_METHOD, API_VERSION, "", emptyMap())
            val code = root.int("rtnCode", root.str("rtnCode").toIntOrNull() ?: 0)
            if (code != 0) throw IllegalStateException("华为会话初始化失败 $code")
            val sign = root.str("sign").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("华为会话未返回 sign")
            cachedSessionSign = sign
            sign
        }
    }

    private fun rawPost(
        method: String,
        version: String,
        sign: String,
        fields: Map<String, String>,
    ): JsonObject {
        val abis = supportedAbis()
        val sysBits = if (is64BitAbiList(abis)) "2" else "1"
        val primaryAbi = primaryDeviceAbi(abis)
        val values = linkedMapOf(
            "method" to method,
            "ver" to version,
            "clientPackage" to HUAWEI_PACKAGE,
            "clientVersionCode" to HUAWEI_VERSION_CODE,
            "packageName" to HUAWEI_PACKAGE,
            "thirdPartyPkg" to HUAWEI_PACKAGE,
            "version" to HUAWEI_VERSION_NAME,
            "versionCode" to HUAWEI_VERSION_CODE,
            "channelId" to "background",
            "cno" to "4010001",
            "code" to "0200",
            "locale" to "zh_CN",
            "manufacturer" to "HUAWEI",
            "brand" to "HUAWEI",
            "phoneType" to MODEL,
            "firmwareVersion" to ANDROID_VERSION,
            "osBrand" to "emui",
            "sysBits" to sysBits,
            "accountZone" to "CN",
            "lastPhyZone" to "CN",
            "needServiceZone" to "0",
            "zone" to "1",
            "serviceType" to "0",
            "net" to "1",
            "runMode" to "2",
            "recommendSwitch" to "1",
            "adSwitch" to "0",
            "agCapability" to "1111",
            "deviceSpecParams" to buildJsonObject {
                put("abis", primaryAbi)
                put("dpi", "480")
                put("preferLan", "zh")
            }.toString(),
            "deviceId" to deviceId,
            "deviceIdType" to "9",
            "deviceIdRealType" to "4",
            "oaidTrack" to "-2",
            "ts" to System.currentTimeMillis().toString(),
        ).apply {
            if (sign.isNotBlank()) put("sign", sign)
            putAll(fields)
        }
        val encoded = urlEncodeParameters(values.toSortedMap())
        val gzipped = StoreCrypto.gzip(encoded.encodeToByteArray())
        val req = Request.Builder()
            .url(CN_GATEWAY)
            .header("Accept", "application/json")
            .header("Accept-Encoding", "identity")
            .header("Content-Encoding", "gzip")
            .header("User-Agent", HUAWEI_UA)
            .header("X-Traffic-Retry", "0")
            .post(gzipped.toRequestBody(GZIP_MEDIA))
            .build()
        val (code, bytes) = client.executeBytes(req)
        if (code == 401 || code == 403) {
            return JsonObject(mapOf("rtnCode" to JsonPrimitive(-401)))
        }
        if (code !in 200..299) throw IllegalStateException("华为应用市场 HTTP $code")
        val text = StoreCrypto.gunzip(bytes).decodeToString()
        return StoreJson.parseToJsonElement(text) as JsonObject
    }

    private fun isSessionFailure(root: JsonObject): Boolean {
        val code = root.int("rtnCode", root.str("rtnCode").toIntOrNull() ?: 0)
        return code == -401 || (code != 0 && root.str("rtnDesc").contains("sign", ignoreCase = true))
    }

    private fun isQuickApp(url: String): Boolean =
        url.substringBefore('?').endsWith(".rpk", ignoreCase = true)

    private fun JsonArray?.objects(): List<JsonObject> =
        this?.mapNotNull { it as? JsonObject }.orEmpty()

    private fun numericId(raw: String): Long {
        raw.substringBefore("__").substringBefore('?').removePrefix("app|").removePrefix("C")
            .toLongOrNull()?.takeIf { it > 0L }?.let { return it }
        return raw.fold(1125899906842597L) { acc, c -> acc * 31 + c.code }.absoluteValue.coerceAtLeast(1L)
    }

    companion object {
        private fun deterministicUuid(seed: String): String {
            val h = StoreCrypto.sha256Hex("huawei-install:$seed")
            return "${h.take(8)}-${h.substring(8, 12)}-${h.substring(12, 16)}-${h.substring(16, 20)}-${h.substring(20, 32)}"
        }

        private const val CN_GATEWAY = "https://store-drcn.hispace.dbankcloud.com/hwmarket/api/clientApi"
        private const val FRONT_METHOD = "client.front2"
        private const val API_VERSION = "1.1"
        private const val HUAWEI_PACKAGE = "com.huawei.appmarket"
        private const val HUAWEI_VERSION_CODE = "160601300"
        private const val HUAWEI_VERSION_NAME = "16.6.1"
        private const val MODEL = "NOH-AN00"
        private const val ANDROID_VERSION = "12"
        private const val HUAWEI_UA = "Android/1.0"
        private const val UPDATE_BATCH_SIZE = 50
        private val GZIP_MEDIA = "application/x-gzip".toMediaType()
    }
}
