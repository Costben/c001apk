package app.awavenue.c001apk.data.stores

import app.awavenue.c001apk.data.stores.StoreCrypto.isHexMd5
import app.awavenue.c001apk.data.stores.StoreCrypto.isHexSha256
import app.awavenue.c001apk.data.stores.StoreCrypto.upgradeHttps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Anonymous Tencent MyApp (应用宝) H5 `wechat-apkinfo` client ported from
 * `HSSkyBoy/AppMarket` (Apache-2.0) `TencentApi.kt` and `TencentParser.kt`.
 */
internal class TencentStoreClient(
    baseClient: OkHttpClient,
) : StoreClient {
    override val source: StoreSource = StoreSource.TENCENT

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private val lookupCache = ConcurrentHashMap<String, Pair<Long, StoreUpdate?>>()

    override suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate> {
        val candidates = installed.filter { it.packageName.isNotBlank() && it.versionCode > 0L }
        if (candidates.isEmpty()) return emptyList()
        val permits = Semaphore(CONCURRENCY)
        return withTimeoutOrNull(18_000L) {
            withContext(Dispatchers.IO) {
                coroutineScope {
                    candidates.map { local ->
                        async {
                            runCatching { permits.withPermit { lookupCached(local.packageName) } }.getOrNull()
                                ?.takeIf { it.versionCode > local.versionCode }
                        }
                    }.awaitAll().filterNotNull()
                }
            }
        }.orEmpty()
    }

    override suspend fun lookupPackage(installed: StorePackage): StoreUpdate? {
        if (installed.packageName.isBlank()) return null
        return withTimeoutOrNull(8_000L) {
            withContext(Dispatchers.IO) {
                runCatching { lookupCached(installed.packageName) }.getOrNull()
            }
        }
    }

    override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload =
        withContext(Dispatchers.IO) {
            val fresh = runCatching { lookupCached(update.packageName, force = true) }.getOrNull() ?: update
            val url = fresh.downloadUrl.upgradeHttps()
            if (!url.startsWith("https://", ignoreCase = true)) {
                throw IllegalStateException("应用宝暂未返回可用的 HTTPS 下载地址")
            }
            val digest = fresh.metadata["sha256"]?.takeIf { it.isHexSha256() }
                ?: fresh.metadata["md5"]?.takeIf { it.isHexMd5() }
                .orEmpty()
            StoreDownload(
                url = url,
                expectedDigest = digest,
                sizeBytes = fresh.sizeBytes.takeIf { it > 0L } ?: update.sizeBytes,
            )
        }

    private fun lookupCached(packageName: String, force: Boolean = false): StoreUpdate? {
        val key = packageName.trim()
        val now = System.currentTimeMillis()
        if (!force) {
            lookupCache[key]?.takeIf { now - it.first < CACHE_TTL_MILLIS }?.let { return it.second }
        }
        val body = buildJsonObject { put("packagename", key) }.toString()
        val req = Request.Builder()
            .url(APK_INFO_URL)
            .header("User-Agent", BROWSER_UA)
            .post(body.toRequestBody(JSON_MEDIA))
            .build()
        val (code, text) = try {
            client.executeText(req)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        if (code !in 200..299) return null
        val parsed = parseDetail(key, text)
        if (lookupCache.size >= CACHE_LIMIT) {
            lookupCache.keys.firstOrNull()?.let { lookupCache.remove(it) }
        }
        lookupCache[key] = now to parsed
        return parsed
    }

    companion object {
        internal fun parseDetail(packageName: String, body: String): StoreUpdate? {
            val root = runCatching { StoreJson.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
            if (root.str("ret") != "0") return null
            val record = root.obj("app_detail_records")?.obj(packageName) ?: return null
            val apk = record.obj("apk_all_data")?.takeIf { it.str("package_name") == packageName } ?: return null
            val info = record.obj("app_info")
            val url = apk.str("url").upgradeHttps()
            if (url.isBlank() || info?.str("online_status") == "0") return null
            val versionCode = apk.long("version_code")
            if (versionCode <= 0L) return null
            val sha256 = apk.str("sha256").lowercase().takeIf { it.isHexSha256() }.orEmpty()
            val md5 = apk.str("apk_md5").lowercase().takeIf { it.isHexMd5() }.orEmpty()
            val signer = apk.str("signatureSha256").lowercase().takeIf { it.isHexSha256() }.orEmpty()
            return StoreUpdate(
                packageName = packageName,
                displayName = apk.str("name").ifBlank { info?.str("name").orEmpty() }.ifBlank { packageName },
                versionName = apk.str("version_name"),
                versionCode = versionCode,
                sizeBytes = apk.long("size_byte").coerceAtLeast(0L),
                changeLog = apk.str("feature").trim(),
                iconUrl = apk.str("logo256").ifBlank { apk.str("logo_big") }.upgradeHttps(),
                source = StoreSource.TENCENT,
                appId = apk.long("app_id"),
                downloadUrl = url,
                requiredSigners = listOfNotNull(signer.takeIf { it.isNotBlank() }),
                metadata = buildMap {
                    if (sha256.isNotBlank()) put("sha256", sha256)
                    if (md5.isNotBlank()) put("md5", md5)
                },
            )
        }

        private const val APK_INFO_URL = "https://upage.html5.qq.com/wechat-apkinfo"
        private const val BROWSER_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private const val CONCURRENCY = 8
        private const val CACHE_LIMIT = 256
        private const val CACHE_TTL_MILLIS = 3 * 60 * 1000L
    }
}
