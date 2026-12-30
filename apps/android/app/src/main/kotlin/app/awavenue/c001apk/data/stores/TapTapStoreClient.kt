package app.awavenue.c001apk.data.stores

import app.awavenue.c001apk.data.stores.StoreCrypto.isHexMd5
import app.awavenue.c001apk.data.stores.StoreCrypto.upgradeHttps
import app.awavenue.c001apk.data.stores.StoreCrypto.urlEncodeParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Anonymous TapTap batch lookup & APK resolver ported from `HSSkyBoy/AppMarket` (Apache-2.0)
 * `TapTapApi.kt` and `TapTapProtocol.kt`.
 */
internal class TapTapStoreClient(
    baseClient: OkHttpClient,
    uidSeed: String = "00000000000000000000000000000000",
    private val supportedAbis: () -> List<String> = ::deviceSupportedAbis,
) : StoreClient {
    override val source: StoreSource = StoreSource.TAPTAP

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val uid = formatUuid(StoreCrypto.md5Hex("taptap-uid:$uidSeed"))
    private val xUa =
        "V=1&PN=TapTap&VN=$VN&VN_CODE=$VN_CODE&LOC=CN&LANG=zh_CN&CH=organic-direct_index" +
            "&UID=$uid&NT=1&SR=1080x2400&DEB=Android&DEM=AppMarket&OSV=16"

    override suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate> {
        val candidates = installed.filter { it.packageName.isNotBlank() && it.versionCode > 0L }
        if (candidates.isEmpty()) return emptyList()
        return withTimeoutOrNull(14_000L) {
            withContext(Dispatchers.IO) {
                val byPkg = candidates.associateBy { it.packageName.lowercase() }
                candidates.chunked(BATCH_SIZE).flatMap { batch ->
                    runCatching { fetchApps(batch.map { it.packageName }) }.getOrDefault(emptyList())
                }.mapNotNull { update ->
                    val local = byPkg[update.packageName.lowercase()] ?: return@mapNotNull null
                    if (update.versionCode <= local.versionCode) null else update
                }.distinctBy { it.packageName }
            }
        }.orEmpty()
    }

    override suspend fun lookupPackage(installed: StorePackage): StoreUpdate? {
        if (installed.packageName.isBlank()) return null
        return withTimeoutOrNull(8_000L) {
            withContext(Dispatchers.IO) {
                runCatching {
                    fetchApps(listOf(installed.packageName)).firstOrNull {
                        it.packageName.equals(installed.packageName, ignoreCase = true)
                    }
                }.getOrNull()
            }
        }
    }

    override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload =
        withContext(Dispatchers.IO) {
            val fresh = runCatching { fetchApps(listOf(update.packageName)).firstOrNull() }.getOrNull()
            val apkId = fresh?.metadata?.get("apkId")?.toLongOrNull()?.takeIf { it > 0L }
                ?: update.metadata["apkId"]?.toLongOrNull()?.takeIf { it > 0L }
                ?: throw IllegalStateException("TapTap 暂未提供该应用的安装包")

            val root = signedForm(
                path = "/apk/v1/detail",
                values = linkedMapOf(
                    "node" to uid,
                    "referer" to "search",
                    "end_point" to "d1",
                    "auto_download" to "0",
                    "sandbox" to "1",
                    "abi" to primaryDeviceAbi(supportedAbis()),
                    "id" to apkId.toString(),
                    "screen_densities" to "xxhdpi",
                ),
            )
            val apk = root.obj("data")?.obj("apk")
                ?: throw IllegalStateException("TapTap 未返回安装包信息")
            val url = apk.str("download").upgradeHttps()
            if (!url.startsWith("https://", ignoreCase = true)) {
                throw IllegalStateException("TapTap 未返回有效的 HTTPS 下载地址")
            }
            val md5 = apk.str("md5").lowercase().takeIf { it.isHexMd5() }
                ?: fresh?.metadata?.get("md5")?.takeIf { it.isHexMd5() }
                ?: update.metadata["md5"]?.takeIf { it.isHexMd5() }
                .orEmpty()
            StoreDownload(
                url = url,
                expectedDigest = md5,
                sizeBytes = apk.long("size").takeIf { it > 0L } ?: fresh?.sizeBytes ?: update.sizeBytes,
            )
        }

    private fun fetchApps(packageNames: List<String>): List<StoreUpdate> {
        val ids = packageNames.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
        if (ids.isEmpty()) return emptyList()
        val root = signedForm(
            path = "/app/v1/mini-multi-get",
            values = linkedMapOf(
                "identifiers" to ids.joinToString(","),
                "abi" to primaryDeviceAbi(supportedAbis()),
            ),
        )
        val list = root.obj("data")?.arr("list") ?: return emptyList()
        return (0 until list.size).mapNotNull { i ->
            list.objAt(i)?.let(::parseAppRecord)
        }
    }

    private fun signedForm(path: String, values: LinkedHashMap<String, String>): JsonObject {
        values["time"] = (System.currentTimeMillis() / 1000L).toString()
        values["nonce"] = randomNonce()
        values["sign"] = tapTapFormSignature(values, xUa)
        val query = urlEncodeParameters(mapOf("X-UA" to xUa))
        val req = Request.Builder()
            .url("$BASE_URL$path?$query")
            .header("User-Agent", TAPTAP_UA)
            .post(urlEncodeParameters(values).toRequestBody(FORM_MEDIA))
            .build()
        val (code, text) = client.executeText(req)
        if (code !in 200..299) throw IllegalStateException("TapTap HTTP $code")
        val root = StoreJson.parseToJsonElement(text) as JsonObject
        if (!root.bool("success")) {
            val err = root.obj("data")?.str("error_description").orEmpty()
                .ifBlank { root.obj("data")?.str("msg").orEmpty() }
            throw IllegalStateException(err.ifBlank { "TapTap 请求失败" })
        }
        return root
    }

    private fun parseAppRecord(app: JsonObject): StoreUpdate? {
        val pkg = app.str("identifier").trim()
        if (pkg.isBlank()) return null
        val download = app.obj("download")
        val apkId = download?.long("apk_id") ?: 0L
        val apk = download?.obj("apk") ?: return null
        val versionCode = apk.long("version_code")
        if (apkId <= 0L || versionCode <= 0L) return null
        val md5 = apk.str("md5").lowercase().takeIf { it.isHexMd5() }.orEmpty()
        return StoreUpdate(
            packageName = pkg,
            displayName = app.str("title").ifBlank { pkg },
            versionName = apk.str("version_name"),
            versionCode = versionCode,
            sizeBytes = apk.long("size").coerceAtLeast(0L),
            changeLog = plainText(app.obj("whatsnew")?.str("text").orEmpty()),
            iconUrl = app.obj("icon")?.str("url").orEmpty().upgradeHttps(),
            source = StoreSource.TAPTAP,
            appId = app.long("id"),
            metadata = buildMap {
                put("apkId", apkId.toString())
                if (md5.isNotBlank()) put("md5", md5)
            },
        )
    }

    private fun randomNonce(): String = buildString(5) {
        repeat(5) { append(NONCE_ALPHABET[Random.nextInt(NONCE_ALPHABET.length)]) }
    }

    companion object {
        internal fun tapTapFormSignature(fields: Map<String, String>, xUa: String): String {
            val canonical = (fields.map { (k, v) -> "$k=$v" } + "X-UA=$xUa")
                .sorted()
                .joinToString("&")
            return StoreCrypto.md5Hex(canonical + FORM_SALT)
        }

        private fun formatUuid(hex32: String): String =
            "${hex32.take(8)}-${hex32.substring(8, 12)}-${hex32.substring(12, 16)}-${hex32.substring(16, 20)}-${hex32.substring(20, 32)}"

        private fun plainText(raw: String): String =
            raw.replace(HTML_BR, "\n")
                .replace(HTML_TAG, "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .trim()

        private const val BASE_URL = "https://api.taptapdada.com"
        private const val VN = "2.96.12-rel.100100"
        private const val VN_CODE = "296121001"
        private const val TAPTAP_UA = "TapTap/2.96.12-rel#100100 (com.taptap; build:$VN_CODE; Android 16) Okhttp/3.12.1"
        private const val FORM_SALT = "PeCkE6Fu0B10Vm9BKfPfANwCUAn5POcs"
        private const val NONCE_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
        private const val BATCH_SIZE = 40
        private val FORM_MEDIA = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()
        private val HTML_BR = Regex("<br\\s*[^>]*>", RegexOption.IGNORE_CASE)
        private val HTML_TAG = Regex("<[^>]+>")
    }
}
