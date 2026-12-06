package app.awavenue.c001apk.data.stores

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.random.Random

/**
 * Anonymous Wandoujia M90 batch update checker & detail download resolver ported from
 * `HSSkyBoy/AppMarket` (Apache-2.0) `WandoujiaApi.kt`.
 */
class WandoujiaStoreClient(
    baseClient: OkHttpClient,
    private val identity: String = randomHex(16),
) : StoreClient {
    override val source: StoreSource = StoreSource.WANDOUJIA

    private val http = baseClient.newBuilder()
        .callTimeout(12, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val joinedAt = System.currentTimeMillis()

    override suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate> =
        withContext(Dispatchers.IO) {
            val eligible = installed
                .filter { !it.isSystemApp && it.packageName.isNotBlank() && it.versionCode > 0L }
                .distinctBy { it.packageName }
            if (eligible.isEmpty()) return@withContext emptyList()

            val localByPkg = eligible.associateBy { it.packageName }
            val content = buildJsonArray {
                eligible.forEach { app ->
                    add(
                        buildJsonObject {
                            put("packageName", app.packageName)
                            put("versionName", app.versionName)
                            put("versionCode", app.versionCode)
                            put("signature", "")
                            put("isSystemApp", 0)
                            put("installedTime", 0L)
                            put("RFF", "")
                            put("ZFF", "")
                        },
                    )
                }
            }
            val envelope = buildJsonObject {
                put("id", requestId())
                put("client", clientIdentity())
                put(
                    "data",
                    buildJsonObject {
                        put("flags", 1081)
                        put("content", content)
                    },
                )
                put("sign", "")
            }
            val bodyText = postM90("/api/resource.app.checkUpdateV1", envelope)
            parseCheckUpdateResponse(bodyText, localByPkg, onlyNewer = true)
        }

    override suspend fun lookupPackage(installed: StorePackage): StoreUpdate? =
        withContext(Dispatchers.IO) {
            if (installed.packageName.isBlank()) return@withContext null
            val content = buildJsonArray {
                add(
                    buildJsonObject {
                        put("packageName", installed.packageName)
                        put("versionName", "")
                        put("versionCode", 1L)
                        put("signature", "")
                        put("isSystemApp", 0)
                        put("installedTime", 0L)
                        put("RFF", "")
                        put("ZFF", "")
                    },
                )
            }
            val envelope = buildJsonObject {
                put("id", requestId())
                put("client", clientIdentity())
                put(
                    "data",
                    buildJsonObject {
                        put("flags", 1081)
                        put("content", content)
                    },
                )
                put("sign", "")
            }
            val bodyText = postM90("/api/resource.app.checkUpdateV1", envelope)
            parseCheckUpdateResponse(
                bodyText = bodyText,
                localByPackage = mapOf(installed.packageName to installed),
                onlyNewer = false,
            ).firstOrNull()
        }

    override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload =
        withContext(Dispatchers.IO) {
            val isHistorical = update.metadata[META_HISTORICAL] == "1"
            val freshUrl = if (!isHistorical && update.appId > 0L) {
                runCatching {
                    val detail = fetchDetailObject(update.appId)
                    detail.str("downloadUrl")
                }.getOrNull().orEmpty()
            } else {
                ""
            }
            val rawUrl = freshUrl.ifBlank { update.downloadUrl }
            if (rawUrl.isBlank()) {
                throw IllegalStateException("豌豆荚未返回有效的下载地址")
            }
            buildStoreDownload(rawUrl, update.sizeBytes)
        }

    suspend fun lookupHistory(
        packageName: String,
        appId: Long = 0L,
        offset: Int = 0,
    ): StoreHistoryPage = withContext(Dispatchers.IO) {
        val normalizedPkg = packageName.trim()
        if (normalizedPkg.isBlank()) return@withContext StoreHistoryPage(emptyList())
        val requestAppId = appId.coerceAtLeast(0L)
        val data = buildJsonObject {
            put("offset", offset)
            put("appId", requestAppId)
            put("count", HISTORY_PAGE_SIZE)
            put("packageName", normalizedPkg)
            put("page", offset / HISTORY_PAGE_SIZE + 1)
        }
        val envelope = buildJsonObject {
            put("id", requestId())
            put("client", clientIdentity())
            put("data", data)
            put("sign", WandoujiaM90.directSign(data))
            put("encrypt", "md5")
        }
        val bodyText = postJson("/api/resource.app.getHistoryInfo", envelope)
        parseHistoryResponse(bodyText, requestAppId, normalizedPkg)
    }

    internal fun parseHistoryResponse(
        bodyText: String,
        fallbackAppId: Long,
        fallbackPackageName: String,
    ): StoreHistoryPage {
        val root = runCatching { json.parseToJsonElement(bodyText) as? JsonObject }.getOrNull()
            ?: throw IllegalStateException("豌豆荚历史版本响应格式异常")
        val stateCode = (root["state"] as? JsonObject)?.long("code", -1L) ?: -1L
        if (stateCode == MISSING_PARAM_CODE && fallbackAppId <= 0L) {
            return StoreHistoryPage(emptyList())
        }
        requireSuccess(root, "历史版本")
        val dataObj = root["data"] as? JsonObject
            ?: return StoreHistoryPage(emptyList(), appId = fallbackAppId)
        val respAppId = dataObj.long("appId").takeIf { it > 0L } ?: fallbackAppId
        val respPkg = dataObj.str("packageName").ifBlank { fallbackPackageName }
        val displayName = dataObj.str("appName").ifBlank { respPkg }
        val iconUrl = dataObj.str("icon")
        val versions = dataObj["previousVersions"] as? JsonArray ?: JsonArray(emptyList())
        val items = versions.mapNotNull { el ->
            val item = el as? JsonObject ?: return@mapNotNull null
            val downloadUrl = item.str("downloadUrl")
            if (downloadUrl.isBlank()) return@mapNotNull null
            val versionCode = item.long("versionCode")
            if (versionCode <= 0L) return@mapNotNull null
            val sizeFromUrl = urlParameter(downloadUrl, "size")?.toLongOrNull()?.takeIf { it > 0L }
            val sizeBytes = sizeFromUrl ?: (item.long("size").coerceAtLeast(0L) * 1024L)
            val updatedSeconds = item.long("updateTime").takeIf { it > 0L } ?: item.long("createTime")
            StoreHistoryVersion(
                packageName = respPkg,
                displayName = displayName,
                versionName = item.str("versionName"),
                versionCode = versionCode,
                sizeBytes = sizeBytes,
                source = StoreSource.WANDOUJIA,
                updatedAt = if (updatedSeconds > 0L) updatedSeconds * 1000L else 0L,
                minSdkVersion = item.long("minSdkVersion").toInt(),
                iconUrl = iconUrl,
                appId = respAppId,
                downloadUrl = downloadUrl,
                metadata = mapOf(
                    META_HISTORICAL to "1",
                    "versionId" to item.long("versionId").toString(),
                ),
            )
        }
        val nextOffset = (dataObj["nextOffset"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.takeIf { it >= 0 }
        return StoreHistoryPage(
            items = items,
            appId = respAppId,
            nextOffset = nextOffset?.takeIf { items.isNotEmpty() },
        )
    }

    internal fun buildStoreDownload(rawUrl: String, fallbackSizeBytes: Long): StoreDownload {
        val url = appendSequence(rawUrl, System.currentTimeMillis())
        val sizeBytes = urlParameter(url, "size")?.toLongOrNull()?.takeIf { it > 0L } ?: fallbackSizeBytes
        val md5 = urlParameter(url, "md5").orEmpty().lowercase()
        val headers = mapOf(
            "Accept" to "image/gif, image/jpeg, image/pjpeg, */*",
            "Accept-Language" to "zh-CN",
            "User-Agent" to DOWNLOAD_USER_AGENT,
            "Charset" to "UTF-8",
            "p" to Random.nextInt(Int.MAX_VALUE).toString(),
            "u" to Random.nextInt(Int.MAX_VALUE).toString(),
        )
        return StoreDownload(
            url = url,
            headers = headers,
            expectedDigest = md5,
            sizeBytes = sizeBytes,
        )
    }

    internal fun parseCheckUpdateResponse(
        bodyText: String,
        localByPackage: Map<String, StorePackage>,
        onlyNewer: Boolean,
    ): List<StoreUpdate> {
        val root = runCatching { json.parseToJsonElement(bodyText) as? JsonObject }.getOrNull()
            ?: throw IllegalStateException("豌豆荚更新响应格式异常")
        requireSuccess(root, "更新检查")
        val content = (root["data"] as? JsonObject)?.get("content") as? JsonArray ?: return emptyList()
        val out = mutableListOf<StoreUpdate>()
        for (element in content) {
            val item = element as? JsonObject ?: continue
            val pkg = item.str("packageName")
            if (pkg.isBlank()) continue
            val local = localByPackage[pkg] ?: continue
            val versionCode = item.long("versionCode")
            if (versionCode <= 0L) continue
            if (onlyNewer && versionCode <= local.versionCode) continue
            val downloadUrl = item.str("downloadUrl")
            val sizeFromUrl = urlParameter(downloadUrl, "size")?.toLongOrNull() ?: 0L
            val sizeBytes = item.long("totalSize").takeIf { it > 0L }
                ?: sizeFromUrl.takeIf { it > 0L }
                ?: (item.long("size").coerceAtLeast(0L) * 1024L)
            out += StoreUpdate(
                packageName = pkg,
                displayName = item.str("name").ifBlank { pkg },
                versionName = item.str("versionName"),
                versionCode = versionCode,
                sizeBytes = sizeBytes,
                changeLog = plainText(item.str("verDesc")),
                iconUrl = item.str("iconUrl"),
                source = StoreSource.WANDOUJIA,
                appId = item.long("id"),
                downloadUrl = downloadUrl,
            )
        }
        return out
    }

    private fun fetchDetailObject(appId: Long): JsonObject {
        val data = buildJsonArray {
            add(
                buildJsonObject {
                    put("service", "resource.app.getDetail")
                    put(
                        "data",
                        buildJsonObject {
                            put("screenWidth", 1080)
                            put("appId", appId)
                        },
                    )
                },
            )
        }
        val reqId = requestId()
        val envelope = buildJsonObject {
            put("id", reqId)
            put("client", clientIdentity())
            put("data", data)
            put("sign", WandoujiaM90.combineSign(reqId, data))
            put("encrypt", "md5")
        }
        val bodyText = postJson("/api2/combine", envelope)
        val root = json.parseToJsonElement(bodyText) as? JsonObject
            ?: throw IllegalStateException("豌豆荚详情响应格式异常")
        requireSuccess(root, "应用详情")
        val items = root["data"] as? JsonArray
        val detailEntry = items?.firstOrNull { el ->
            (el as? JsonObject)?.str("service") == "resource.app.getDetail"
        } as? JsonObject ?: throw IllegalStateException("豌豆荚未返回应用详情")
        requireSuccess(detailEntry, "应用详情")
        return (detailEntry["data"] as? JsonObject)?.get("app") as? JsonObject
            ?: throw IllegalStateException("豌豆荚未收录该应用")
    }

    private fun postM90(path: String, envelope: JsonObject): String {
        val compressed = gzip(envelope.toString().encodeToByteArray())
        val encrypted = WandoujiaM90.encodeRequest(compressed)
        val request = Request.Builder()
            .url("$API_BASE$path")
            .header("User-Agent", API_USER_AGENT)
            .post(encrypted.toRequestBody(FORM_MEDIA_TYPE))
            .build()
        http.newCall(request).execute().use { response ->
            val raw = response.body.bytes()
            if (!response.isSuccessful) {
                throw IllegalStateException("豌豆荚更新接口异常 HTTP ${response.code}")
            }
            return gunzip(WandoujiaM90.decodeResponse(raw)).decodeToString()
        }
    }

    private fun postJson(path: String, envelope: JsonObject): String {
        val request = Request.Builder()
            .url("$API_BASE$path")
            .header("User-Agent", API_USER_AGENT)
            .post(envelope.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body.string()
            if (!response.isSuccessful) {
                throw IllegalStateException("豌豆荚详情接口异常 HTTP ${response.code}")
            }
            return text
        }
    }

    private fun requireSuccess(root: JsonObject, operation: String) {
        val state = root["state"] as? JsonObject
        val code = state?.long("code", -1L) ?: -1L
        if (code == SUCCESS_CODE) return
        val message = state?.str("tips").orEmpty().ifBlank { state?.str("msg").orEmpty() }
        throw IllegalStateException(message.ifBlank { "豌豆荚${operation}失败 ($code)" })
    }

    private fun clientIdentity(): JsonObject = buildJsonObject {
        put("caller", WandoujiaM90.CALLER)
        put(
            "ex",
            buildJsonObject {
                put("osVersion", 35)
                put("ch", "wap_seo_others_homepage")
                put("productId", PRODUCT_ID)
                put("brand", "generic")
                put("udid", identity)
                put("utdid", identity.take(24))
                put("utoken", "")
                put("joinTime", joinedAt)
                put("aid", identity)
            },
        )
        put("guestMode", true)
        put("versionCode", API_VERSION_CODE)
        put("VName", API_VERSION_NAME)
        put("puid", "")
        put("uuid", identity)
        put("umid", "")
        put("recognition", "0_0")
        put("androidId", identity.take(16))
    }

    private fun requestId(): Long = System.currentTimeMillis() * 1000L + Random.nextInt(1000)

    private fun gzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(bytes.size)
        GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    private fun gunzip(bytes: ByteArray): ByteArray =
        GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }

    private fun appendSequence(url: String, sequence: Long): String {
        if (SEQ_REGEX.containsMatchIn(url)) return url
        return url + if ('?' in url) "&seq=$sequence" else "?seq=$sequence"
    }

    private fun urlParameter(url: String, name: String): String? =
        url.substringAfter('?', "").split('&').firstNotNullOfOrNull { part ->
            val separator = part.indexOf('=')
            if (separator <= 0 || part.substring(0, separator) != name) null else part.substring(separator + 1)
        }

    private fun plainText(html: String): String =
        html.replace(BREAK_REGEX, "\n")
            .replace(HTML_TAG_REGEX, "")
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .trim()

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.long(key: String, default: Long = 0L): Long =
        (this[key] as? JsonPrimitive)?.longOrNull
            ?: (this[key] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
            ?: default

    private companion object {
        const val API_BASE = "https://w-api.pp.cn"
        const val API_VERSION_CODE = 803110002
        const val API_VERSION_NAME = "8.3.11.2"
        const val PRODUCT_ID = 2011
        const val HISTORY_PAGE_SIZE = 20
        const val META_HISTORICAL = "historical"
        const val SUCCESS_CODE = 2000000L
        const val MISSING_PARAM_CODE = 5000020L
        const val API_USER_AGENT = "Dalvik/2.1.0 (Linux; U; Android 15; AppMarket)"
        const val DOWNLOAD_USER_AGENT =
            "Mozilla/4.0 (compatible; MSIE 7.0; Windows NT 5.2; Trident/4.0; " +
                ".NET CLR 1.1.4322; .NET CLR 2.0.50727; .NET CLR 3.0.04506.30; " +
                ".NET CLR 3.0.4506.2152; .NET CLR 3.5.30729)"
        val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded".toMediaType()
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val BREAK_REGEX = Regex("""<\\?/?br\s*/?>""", RegexOption.IGNORE_CASE)
        val HTML_TAG_REGEX = Regex("<[^>]+>")
        val SEQ_REGEX = Regex("(?:^|[?&])seq=")

        fun randomHex(len: Int): String =
            UUID.randomUUID().toString().replace("-", "").take(len)
    }
}
