package app.awavenue.c001apk.data.stores

import app.awavenue.c001apk.data.stores.StoreCrypto.isHexSha256
import app.awavenue.c001apk.data.stores.StoreCrypto.upgradeHttps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Anonymous Honor App Market client ported from `HSSkyBoy/AppMarket` (Apache-2.0)
 * `HonorCompatibility.kt`, `HonorProtocol.kt`, `HonorModels.kt`, and `HonorApi.kt`.
 */
internal class HonorStoreClient(
    baseClient: OkHttpClient,
    private val instanceId: String = "c001apk-honor-anonymous",
    private val supportedAbis: () -> List<String> = ::deviceSupportedAbis,
) : StoreClient {
    override val source: StoreSource = StoreSource.HONOR

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val udid: String = StoreCrypto.sha256Hex("honor-udid:$instanceId")
    private val androidId: String = StoreCrypto.sha256Hex("honor-android:$instanceId").take(16)
    private val randomId: String = formatUuid(StoreCrypto.sha256Hex("honor-random:$instanceId"))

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
                val root = runCatching {
                    post(DETAIL_PATH, detailPayload(installed.packageName))
                }.getOrNull() ?: return@withContext null
                val data = root.obj("data") ?: return@withContext null
                if (!data.str("pName").equals(installed.packageName, ignoreCase = true)) return@withContext null
                parseRecord(data)
            }
        }
    }

    override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload =
        withContext(Dispatchers.IO) {
            val detailRoot = runCatching {
                post(
                    DOWNLOAD_DETAIL_PATH,
                    buildJsonObject { putJsonArray("pNames") { add(update.packageName) } },
                )
            }.getOrNull()
            val record = detailRoot?.obj("data")?.arr("apps")?.let { arr ->
                (0 until arr.size).mapNotNull { arr.objAt(it) }
                    .firstOrNull { it.str("pName").equals(update.packageName, ignoreCase = true) }
            }
            val targetValue = record ?: runCatching {
                post(DETAIL_PATH, detailPayload(update.packageName)).obj("data")
            }.getOrNull()

            if (targetValue != null) {
                val apks = targetValue.arr("apks")
                if (apks != null && apks.size > 1) {
                    throw IllegalStateException("暂不支持荣耀多分包应用下载，请在荣耀应用市场内更新")
                }
                val part = apks?.objAt(0) ?: targetValue
                val metaPath = part.str("downloadUrlMetaPath").ifBlank { targetValue.str("downloadUrlMetaPath") }
                val directUrl = part.str("downUrl").ifBlank { targetValue.str("downUrl") }
                val size = part.long("fileSize", targetValue.long("fileSize")).coerceAtLeast(0L)
                val resolvedUrl = resolveDownloadUrl(metaPath, directUrl, update.packageName, size)
                if (!resolvedUrl.startsWith("https://", ignoreCase = true)) {
                    throw IllegalStateException("荣耀未提供可下载的 HTTPS APK 地址")
                }
                val sha256 = targetValue.str("apkIdentifier").lowercase().takeIf { it.isHexSha256() }.orEmpty()
                return@withContext StoreDownload(
                    url = resolvedUrl,
                    expectedDigest = sha256,
                    sizeBytes = size.takeIf { it > 0L } ?: update.sizeBytes,
                )
            }

            val fallbackUrl = update.downloadUrl.ifBlank { update.metadata["downloadUrl"].orEmpty() }.upgradeHttps()
            val fallbackMeta = update.metadata["metaPath"].orEmpty()
            val resolvedFallback = resolveDownloadUrl(fallbackMeta, fallbackUrl, update.packageName, update.sizeBytes)
            if (!resolvedFallback.startsWith("https://", ignoreCase = true)) {
                throw IllegalStateException("荣耀未返回有效的安装包下载地址")
            }
            StoreDownload(
                url = resolvedFallback,
                expectedDigest = update.metadata["sha256"].orEmpty().takeIf { it.isHexSha256() }.orEmpty(),
                sizeBytes = update.sizeBytes,
            )
        }

    private fun requestUpdatesBatch(batch: List<StorePackage>): List<StoreUpdate> {
        val payload = buildJsonObject {
            put("fr", "ry000")
            putJsonArray("appLst") {
                batch.forEach { item ->
                    addJsonObject {
                        put("pName", item.packageName)
                        put("ver", item.versionCode)
                        put("versionName", item.versionName)
                        put("sha256", "")
                        putJsonArray("sha256List") {}
                        put("identifier", EMPTY_SHA256)
                        put("installSourcePkg", "")
                        putJsonArray("resourceIdentifierList") {}
                        putJsonArray("bundleList") {}
                    }
                }
            }
        }
        val root = post(UPDATE_PATH, payload)
        val requested = batch.mapTo(hashSetOf()) { it.packageName.lowercase() }
        val appLst = root.arr("appLst") ?: return emptyList()
        return (0 until appLst.size).mapNotNull { i ->
            val value = appLst.objAt(i) ?: return@mapNotNull null
            val pkg = value.str("pName").trim()
            if (pkg.isBlank() || pkg.lowercase() !in requested) return@mapNotNull null
            parseRecord(value)
        }
    }

    private fun parseRecord(value: JsonObject): StoreUpdate? {
        val pkg = value.str("pName").trim()
        val versionCode = value.long("verCode")
        if (pkg.isBlank() || versionCode <= 0L) return null
        val apks = value.arr("apks")
        if (apks != null && apks.size > 1) return null
        val part = apks?.objAt(0)
        val directUrl = part?.str("downUrl").orEmpty().ifBlank { value.str("downUrl") }.upgradeHttps()
        val metaPath = part?.str("downloadUrlMetaPath").orEmpty().ifBlank { value.str("downloadUrlMetaPath") }
        val sha256 = value.str("apkIdentifier").lowercase().takeIf { it.isHexSha256() }.orEmpty()
        val signerSingle = value.str("sha256").lowercase().takeIf { it.isHexSha256() }
        val signerList = value.arr("sha256List").strings().map { it.lowercase() }.filter { it.isHexSha256() }
        val signers = (listOfNotNull(signerSingle) + signerList).distinct()
        return StoreUpdate(
            packageName = pkg,
            displayName = value.str("name", pkg),
            versionName = value.str("verName"),
            versionCode = versionCode,
            sizeBytes = (part?.long("fileSize") ?: value.long("fileSize")).coerceAtLeast(0L),
            changeLog = value.str("verUptDes"),
            iconUrl = value.str("imgUrl").upgradeHttps(),
            source = StoreSource.HONOR,
            appId = value.long("id"),
            downloadUrl = directUrl,
            requiredSigners = signers,
            metadata = buildMap {
                if (sha256.isNotBlank()) put("sha256", sha256)
                if (metaPath.isNotBlank()) put("metaPath", metaPath)
                if (directUrl.isNotBlank()) put("downloadUrl", directUrl)
            },
        )
    }

    private fun resolveDownloadUrl(metaPath: String, directUrl: String, pkg: String, size: Long): String {
        if (metaPath.isNotBlank()) {
            val urls = runCatching {
                val root = post(
                    DISPATCH_PATH,
                    buildJsonObject {
                        put("biz", "AppmarketUpdateDownload")
                        putJsonObject("downloadObject") {
                            put("name", pkg)
                            put("path", metaPath)
                            put("size", size)
                        }
                        putJsonObject("deviceInfo") {
                            put("deviceId", "")
                            put("ip", "127.0.0.1")
                            put("accept", "http")
                        }
                        putJsonObject("scene") { put("code", "") }
                    },
                )
                extractDispatchUrls(root)
            }.getOrDefault(emptyList())
            val usable = urls.firstOrNull { isUsableHttpsUrl(it) } ?: urls.firstOrNull()
            if (!usable.isNullOrBlank()) return usable
        }
        return directUrl.takeIf { it.startsWith("https://", ignoreCase = true) }.orEmpty()
    }

    private fun extractDispatchUrls(root: JsonObject): List<String> = when (val data = root["data"]) {
        is JsonObject -> data.arr("uriList").strings().filter { it.startsWith("https://", true) }
        is JsonArray -> (0 until data.size).mapNotNull {
            data.objAt(it)?.str("link")?.takeIf { u -> u.startsWith("https://", true) }
        }
        else -> emptyList()
    }

    private fun isUsableHttpsUrl(url: String): Boolean {
        if (!url.startsWith("https://", true)) return false
        return runCatching {
            val req = Request.Builder().url(url).head().build()
            client.newCall(req).execute().use { it.code in 200..399 }
        }.getOrDefault(false)
    }

    private fun post(path: String, payload: JsonObject): JsonObject {
        val timestamp = System.currentTimeMillis()
        val traceId = StoreCrypto.md5Hex("$instanceId:$timestamp").take(32)
        val bodyObj = buildJsonObject {
            payload.forEach { (k, v) -> put(k, v) }
            if ("tInfo" !in payload) put("tInfo", terminalInfo(timestamp))
        }
        val body = bodyObj.toString()
        val sig = sign(path, timestamp, traceId, body)
        val req = Request.Builder()
            .url(CN_API_BASE + path)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("x-uuid", instanceId)
            .header("apkVer", APK_VERSION)
            .header("flavor", "product")
            .header("No-ECDH", "1")
            .header("traceId", traceId)
            .header("areaId", "CN")
            .header("udid", udid)
            .header("androidId", androidId)
            .header("uid", "")
            .header("model", MODEL_CODE)
            .header("sysVersion", SYS_VERSION)
            .header("magicSysVersion", MAGIC_VERSION)
            .header("androidVersion", OS_VER)
            .header("launchType", "-1")
            .header("caller", CLIENT_PACKAGE)
            .header("language", "zh-CN")
            .header("userType", "1")
            .header("market-timestamp", timestamp.toString())
            .header("market-package-name", CLIENT_PACKAGE)
            .header("market-sign-type", "HmacSHA256")
            .header("market-sign-value", sig)
            .post(body.toRequestBody(JSON_MEDIA))
            .build()
        val (code, text) = client.executeText(req)
        if (code !in 200..299) throw IllegalStateException("荣耀服务 HTTP $code")
        val root = StoreJson.parseToJsonElement(text) as JsonObject
        val errCode = root.int("errorCode", root.str("errorCode").toIntOrNull() ?: 0)
        if (errCode != 0) throw IllegalStateException("荣耀接口错误 $errCode")
        return root
    }

    private fun detailPayload(packageName: String): JsonObject = buildJsonObject {
        put("adIntegrationScene", 0)
        put("aiRecommendType", 0)
        put("applyId", 0)
        put("isAd", false)
        put("isInternal", 0)
        put("needGameNodeList", false)
        put("needGift", false)
        put("orderSceneFlag", 0)
        put("orderType", 0)
        put("pName", packageName)
        put("pkgChannel", -1)
        put("redirectNoAvailableAppLandingPage", 0)
        put("resId", 0)
        put("resType", 1)
        put("subChannel", "")
    }

    internal fun terminalInfo(timestamp: Long): JsonObject = buildJsonObject {
        val abis = supportedAbis()
        val primaryAbi = primaryDeviceAbi(abis)
        put("accessToken", "")
        put("activationFlag", -1)
        put("ageLimit", 3)
        put("androidId", androidId)
        put("androidApiVersion", API_VERSION)
        put("apkVer", APK_VERSION.toInt())
        put("apkVerName", APK_VERSION_NAME)
        put("carrier", "Unknown")
        put("chId", "HONOR_01")
        putJsonObject("compatibilityVar") {
            put("cpuAbi", primaryAbi)
            put("bintranslatorEnable", -1)
            put("cpuAbilist", abis.joinToString(","))
            put("hasHCore", 1)
        }
        putJsonArray("compressScenes") { add(1) }
        put("connectionType", 2)
        put("cpu", primaryAbi)
        put("deliveryCountry", "cn")
        put("deviceMode", 1)
        put("dpi", "560")
        put("hman", "HONOR")
        put("htype", MODEL_CODE)
        put("isDark", false)
        put("isDemoType", 0)
        put("isH5", 0)
        put("isMonkey", 0)
        put("isParallelSpace", 1)
        put("isPersonalRecommend", true)
        put("isRecommend", false)
        put("kidsMode", false)
        put("language", "zh-CN")
        put("magicVersion", SYS_VERSION)
        put("marketType", 0)
        put("miniGameInstall", 0)
        put("netType", 3)
        put("os", 0)
        put("osVer", OS_VER)
        put("pName", CLIENT_PACKAGE)
        put("patchSdkVersion", 0)
        put("randomId", randomId)
        put("requestSource", 1)
        put("resolution", "1264x2800")
        put("source", "1")
        put("spreadModelName", SPREAD_MODEL)
        put("subTerminalType", "1_1")
        put("supportGms", 0)
        put("telecomOper", "")
        put("terminalType", 1)
        put("timestamp", timestamp)
        put("udid", udid)
        put("userId", "")
        put("userType", "1")
        put("oaid", "")
    }

    companion object {
        internal fun sign(path: String, timestamp: Long, traceId: String, body: String): String {
            val requestKey = Base64.getDecoder().decode(REQUEST_KEY_BASE64)
            val headerJson = "{\"market-timestamp\":\"$timestamp\",\"traceId\":\"$traceId\"}"
            val message = (path + headerJson + body).encodeToByteArray()
            val signKey = requestKey + StoreCrypto.sha256(message)
            return StoreCrypto.hmacSha256(signKey, message).toHex()
        }

        private fun formatUuid(hex32: String): String =
            "${hex32.take(8)}-${hex32.substring(8, 12)}-${hex32.substring(12, 16)}-${hex32.substring(16, 20)}-${hex32.substring(20, 32)}"

        private const val REQUEST_KEY_BASE64 = "OTNZNTk0a0JPVGtDNkEyOWdlcWRTQkxTNXUxU1RwQVE="
        private const val CN_API_BASE = "https://appmarket-api-drcn.hispace.hihonorcloud.com"
        private const val CLIENT_PACKAGE = "com.hihonor.appmarket"
        private const val APK_VERSION = "160107301"
        private const val APK_VERSION_NAME = "16.1.7.301"
        private const val MODEL_CODE = "PTP-AN00"
        private const val SPREAD_MODEL = "HONOR Magic7"
        private const val OS_VER = "16"
        private const val API_VERSION = "36"
        private const val SYS_VERSION = "10.0.0"
        private const val MAGIC_VERSION = "MagicOS_10.0.0"
        private const val USER_AGENT = "Dalvik/2.1.0 (Linux; U; Android $OS_VER; $MODEL_CODE Build/HONOR$MODEL_CODE) $CLIENT_PACKAGE/$APK_VERSION"
        private const val EMPTY_SHA256 = "0000000000000000000000000000000000000000000000000000000000000000"
        private const val DETAIL_PATH = "/api/market/app/v2/detail/byname/query"
        private const val DOWNLOAD_DETAIL_PATH = "/api/market/app/v3/detail/bynames/query"
        private const val UPDATE_PATH = "/api/system/updater/v1/check/app/update"
        private const val DISPATCH_PATH = "/downloaddispatch/download/appmarket/getUriList"
        private const val UPDATE_BATCH_SIZE = 120
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
