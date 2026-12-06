package app.awavenue.c001apk.data.stores

import app.awavenue.c001apk.data.stores.StoreCrypto.isHexMd5
import app.awavenue.c001apk.data.stores.StoreCrypto.upgradeHttps
import app.awavenue.c001apk.data.stores.StoreCrypto.urlEncodeParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

/**
 * Anonymous OPPO / HeyTap App Store client ported from `HSSkyBoy/AppMarket` (Apache-2.0)
 * `OppoSigner.kt`, `OppoProto.kt`, and `OppoApi.kt`.
 */
internal class OppoStoreClient(
    baseClient: OkHttpClient,
    private val instanceId: String = DEFAULT_INSTANCE_ID,
) : StoreClient {
    override val source: StoreSource = StoreSource.OPPO

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    override suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate> {
        if (installed.isEmpty()) return emptyList()
        return withTimeoutOrNull(14_000L) {
            withContext(Dispatchers.IO) {
                val bytes = request(
                    method = "POST",
                    url = "$CN_HOST/update/global/v1/check",
                    body = encodeUpdateRequest(installed),
                )
                parseResources(bytes)
                    .filterNot { it.isAd || it.packageName.isBlank() }
                    .distinctBy { it.packageName }
                    .map { it.toStoreUpdate() }
            }
        }.orEmpty()
    }

    override suspend fun lookupPackage(installed: StorePackage): StoreUpdate? {
        if (installed.packageName.isBlank()) return null
        return withTimeoutOrNull(10_000L) {
            withContext(Dispatchers.IO) {
                val probe = installed.copy(versionCode = 0L)
                val fromUpdate = runCatching {
                    val bytes = request(
                        method = "POST",
                        url = "$CN_HOST/update/global/v1/check",
                        body = encodeUpdateRequest(listOf(probe)),
                    )
                    parseResources(bytes).firstOrNull { !it.isAd && it.packageName == installed.packageName }
                }.getOrNull()
                if (fromUpdate != null) return@withContext fromUpdate.toStoreUpdate()

                val searchUrl = buildUrl(
                    "/search/v2/search",
                    mapOf(
                        "start" to "0",
                        "inputWord" to installed.packageName,
                        "size" to "10",
                        "keyword" to installed.packageName,
                        "searchType" to "10",
                    ),
                )
                val searchRes = runCatching {
                    parseResources(request("POST", searchUrl, byteArrayOf(0x0a, 0x00)))
                        .firstOrNull { !it.isAd && it.packageName == installed.packageName }
                }.getOrNull() ?: return@withContext null

                val detailRes = runCatching { fetchDetail(searchRes.appId, installed.packageName) }.getOrNull()
                (detailRes ?: searchRes).toStoreUpdate()
            }
        }
    }

    override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload =
        withContext(Dispatchers.IO) {
            val detail = if (update.appId > 0L) {
                runCatching { fetchDetail(update.appId, update.packageName) }.getOrNull()
            } else {
                null
            }
            val candidateUrl = detail?.url?.takeIf { it.isNotBlank() }
                ?: update.downloadUrl.ifBlank { update.metadata["downloadUrl"].orEmpty() }
            if (!candidateUrl.startsWith("http", ignoreCase = true) || isUnsupportedDelivery(candidateUrl)) {
                throw IllegalStateException("OPPO 未返回完整 APK 下载地址")
            }

            if (isDownloadMetadataUrl(candidateUrl)) {
                val wrap = parseDownloadFileWrap(request("GET", candidateUrl, null))
                if (wrap.code != HTTP_OK || wrap.files.isEmpty()) {
                    throw IllegalStateException("OPPO 未返回有效的安装包文件")
                }
                if (wrap.files.size > 1) {
                    throw IllegalStateException("暂不支持直接下载 OPPO 多分包应用，请在商店内更新")
                }
                val file = wrap.files.first()
                val fileUrl = file.url.upgradeHttps()
                if (!fileUrl.startsWith("https://", ignoreCase = true) || isUnsupportedDelivery(fileUrl)) {
                    throw IllegalStateException("OPPO 未返回安全的 HTTPS APK 地址")
                }
                val headers = OppoSigner.headers("GET", fileUrl, instanceId)
                    .filterKeys { it in CDN_DOWNLOAD_HEADERS }
                return@withContext StoreDownload(
                    url = fileUrl,
                    headers = headers,
                    expectedDigest = file.md5.lowercase().takeIf { it.isHexMd5() }.orEmpty(),
                    sizeBytes = file.size.takeIf { it > 0L } ?: wrap.size.takeIf { it > 0L } ?: update.sizeBytes,
                )
            }

            val finalUrl = candidateUrl.upgradeHttps()
            val headers = OppoSigner.headers("GET", finalUrl, instanceId)
                .filterKeys { it in DOWNLOAD_HEADERS }
            val md5 = detail?.md5?.lowercase()?.takeIf { it.isHexMd5() }
                ?: update.metadata["md5"]?.lowercase()?.takeIf { it.isHexMd5() }
                .orEmpty()
            StoreDownload(
                url = finalUrl,
                headers = headers,
                expectedDigest = md5,
                sizeBytes = detail?.size?.takeIf { it > 0L } ?: update.sizeBytes,
            )
        }

    private fun fetchDetail(appId: Long, packageName: String): OppoResource? {
        val url = buildUrl(
            "/detail/v5/$appId",
            linkedMapOf(
                "query" to DETAIL_FIELDS,
                "installationMode" to "0",
                "notFilterVerId" to "0",
                "extAtd" to "0",
                "source" to "1",
                "appId" to appId.toString(),
            ),
        )
        val resources = parseResources(request("GET", url, null))
        return resources.firstOrNull { it.packageName == packageName }
            ?: resources.firstOrNull { it.appId == appId }
    }

    private fun request(method: String, url: String, body: ByteArray?): ByteArray {
        val headers = OppoSigner.headers(method, url, instanceId)
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> builder.header(k, v) }
        builder.header("Accept-Encoding", "gzip")
        if (body != null) {
            builder.header("Content-Encoding", "gzip")
            builder.method(method, StoreCrypto.gzip(body).toRequestBody(PROTO_MEDIA))
        } else {
            builder.method(method, null)
        }
        val (code, bytes) = client.executeBytes(builder.build())
        if (code !in 200..299) throw IllegalStateException("OPPO 服务返回 HTTP $code")
        return StoreCrypto.gunzip(bytes)
    }

    private fun buildUrl(path: String, params: Map<String, String> = emptyMap()): String =
        if (params.isEmpty()) "$CN_HOST$path" else "$CN_HOST$path?${urlEncodeParameters(params)}"

    private fun OppoResource.toStoreUpdate(): StoreUpdate = StoreUpdate(
        packageName = packageName,
        displayName = displayName.ifBlank { packageName },
        versionName = versionName,
        versionCode = versionCode,
        sizeBytes = size,
        changeLog = changeLog,
        iconUrl = icon.upgradeHttps(),
        source = StoreSource.OPPO,
        appId = appId,
        downloadUrl = url,
        metadata = buildMap {
            if (md5.isHexMd5()) put("md5", md5.lowercase())
            if (url.isNotBlank()) put("downloadUrl", url)
        },
    )

    private fun isUnsupportedDelivery(url: String): Boolean =
        url.contains("incfs", ignoreCase = true) || url.endsWith(".dm", ignoreCase = true)

    private fun isDownloadMetadataUrl(url: String): Boolean =
        url.startsWith("https://api-cn.store.heytapmobi.com/download/v2/", ignoreCase = true) ||
            url.startsWith("https://api-store-gl.heytapmobile.com/download/v2/", ignoreCase = true) ||
            url.startsWith("https://api-store-gl.heytapmobile.com/download/overseas/v2/", ignoreCase = true)

    companion object {
        private const val CN_HOST = "https://api-cn.store.heytapmobi.com"
        private const val DETAIL_FIELDS = "1,2,3,4,5,6,7,8,9,10,12,15,16,17,18,19,20,22,26,27,30,32,56,64,102,107,112,201"
        private const val HTTP_OK = 200
        private const val DEFAULT_INSTANCE_ID = "c001apk-oppo-anonymous"
        private val PROTO_MEDIA = OppoSigner.ACCEPT.toMediaType()
        private val DOWNLOAD_HEADERS = setOf(
            "User-Agent", "Accept", "oak", "id", "ocs", "appid", "appversion",
            "pkg-ver", "romver", "t", "sign", "sg", "user-region", "system-locale",
            "supported-locales", "locale",
        )
        private val CDN_DOWNLOAD_HEADERS = setOf("User-Agent")

        private const val UPGRADE_REQ_CLASS = "com.heytap.cdo.global.update.domain.UpgradeReqV2"

        internal fun encodeUpdateRequest(installed: List<StorePackage>): ByteArray {
            val requests = installed.map { app ->
                encodeMessage(
                    encodeStringField(127, UPGRADE_REQ_CLASS),
                    encodeStringField(1, app.packageName),
                    encodeLongField(2, app.versionCode),
                    encodeStringField(3, "0"),
                    encodeLongField(4, 0L),
                    encodeLongField(6, 35L),
                    encodeStringField(10, ""),
                    encodeStringField(11, ""),
                    encodeLongField(12, 0L),
                    encodeLongField(13, 0L),
                )
            }
            return encodeMessage(
                *requests.map { encodeBytesField(1, it) }.toTypedArray(),
                encodeLongField(3, 0L),
                encodeLongField(5, 0L),
            )
        }

        internal fun parseResources(bytes: ByteArray): List<OppoResource> {
            val result = ArrayList<OppoResource>()
            val seen = HashSet<String>()

            fun visit(msg: OppoMsg, promotedContext: Boolean = false) {
                val classNames = msg.all(127).mapNotNull { it.raw?.decodeToString() }
                val promoted = promotedContext || classNames.any(::isPromotionContainer)
                val pkg = msg.string(7)
                if (pkg.contains('.')) {
                    val url = msg.string(22)
                    val changeLog = msg.string(102).takeUnless(::isImageUrl).orEmpty()
                    val res = OppoResource(
                        appId = msg.long(1),
                        versionId = msg.long(2),
                        packageName = pkg,
                        displayName = msg.string(3),
                        versionName = msg.string(8),
                        versionCode = msg.long(9),
                        size = msg.long(10),
                        md5 = msg.string(12),
                        icon = msg.string(14),
                        url = url,
                        changeLog = changeLog,
                        isAd = promoted || msg.long(23) > 0L || url.contains("ref=com.ad.", ignoreCase = true),
                    )
                    val key = "${res.appId}:${res.versionId}:${res.packageName}:${res.versionCode}:${res.isAd}"
                    if (seen.add(key) && res.appId > 0L && res.versionCode > 0L) result += res
                }
                msg.fields.asSequence()
                    .filter { it.wireType == 2 && it.raw != null }
                    .mapNotNull { field -> field.raw?.let(::parseProto)?.takeIf { it.fields.isNotEmpty() } }
                    .forEach { visit(it, promoted) }
            }

            visit(parseProto(bytes))
            return result
        }

        internal fun parseDownloadFileWrap(bytes: ByteArray): OppoDownloadWrap {
            val res = parseProto(bytes)
            val files = res.all(3).mapNotNull { field ->
                val f = res.child(field) ?: return@mapNotNull null
                val hasType = f.all(127).any { it.raw?.decodeToString()?.endsWith(".DownloadFileInfoDto") == true }
                if (!hasType && f.string(7).isBlank() && f.string(8).isBlank()) return@mapNotNull null
                OppoDownloadFile(
                    md5 = f.string(5),
                    cdnUrl = f.string(7),
                    fallbackUrl = f.string(8),
                    size = f.long(10).takeIf { it > 0L } ?: f.long(9),
                )
            }
            return OppoDownloadWrap(
                code = res.long(1).toInt(),
                files = files,
                size = res.long(4),
            )
        }

        private fun isPromotionContainer(className: String): Boolean {
            val simple = className.substringAfterLast('.')
            return simple == "BannerCardDto" || simple == "ListBannerCardDto" ||
                simple == "ListCarouselBannerCardDto" || simple == "GlobalBannerCardDto" || simple.startsWith("Ad")
        }

        private fun isImageUrl(value: String): Boolean =
            (value.startsWith("https://", true) || value.startsWith("http://", true)) &&
                IMAGE_EXT.containsMatchIn(value.substringBefore('?'))

        private val IMAGE_EXT = Regex("\\.(?:png|jpe?g|webp|gif)$", RegexOption.IGNORE_CASE)
    }

    internal data class OppoResource(
        val appId: Long,
        val versionId: Long,
        val packageName: String,
        val displayName: String,
        val versionName: String,
        val versionCode: Long,
        val size: Long,
        val md5: String,
        val icon: String,
        val url: String,
        val changeLog: String,
        val isAd: Boolean,
    )

    internal data class OppoDownloadFile(
        val md5: String,
        val cdnUrl: String,
        val fallbackUrl: String,
        val size: Long,
    ) {
        val url: String get() = cdnUrl.ifBlank { fallbackUrl }
    }

    internal data class OppoDownloadWrap(
        val code: Int,
        val files: List<OppoDownloadFile>,
        val size: Long,
    )
}

private fun encodeMessage(vararg fields: ByteArray): ByteArray {
    val total = fields.sumOf { it.size }
    val result = ByteArray(total)
    var pos = 0
    fields.forEach {
        it.copyInto(result, pos)
        pos += it.size
    }
    return result
}

private fun encodeVarint(value: Long): ByteArray {
    var cur = value
    val out = ArrayList<Byte>(10)
    while (cur and -0x80L != 0L) {
        out += ((cur and 0x7fL) or 0x80L).toByte()
        cur = cur ushr 7
    }
    out += cur.toByte()
    return out.toByteArray()
}

private fun encodeLongField(number: Int, value: Long): ByteArray =
    encodeVarint((number.toLong() shl 3) or 0L) + encodeVarint(value)

private fun encodeStringField(number: Int, value: String): ByteArray =
    encodeBytesField(number, value.encodeToByteArray())

private fun encodeBytesField(number: Int, value: ByteArray): ByteArray =
    encodeVarint((number.toLong() shl 3) or 2L) + encodeVarint(value.size.toLong()) + value

private fun parseProto(bytes: ByteArray): OppoMsg {
    val fields = ArrayList<OppoField>()
    var offset = 0
    while (offset < bytes.size) {
        var value = 0L
        var shift = 0
        var keyRead = false
        while (offset < bytes.size && shift <= 63) {
            val part = bytes[offset++].toInt() and 0xff
            value = value or ((part and 0x7f).toLong() shl shift)
            if ((part and 0x80) == 0) { keyRead = true; break }
            shift += 7
        }
        if (!keyRead) break
        val number = (value ushr 3).toInt()
        val wireType = (value and 7L).toInt()
        if (number <= 0) break
        when (wireType) {
            0 -> {
                var v = 0L; var s = 0; var ok = false
                while (offset < bytes.size && s <= 63) {
                    val part = bytes[offset++].toInt() and 0xff
                    v = v or ((part and 0x7f).toLong() shl s)
                    if ((part and 0x80) == 0) { ok = true; break }
                    s += 7
                }
                if (!ok) break
                fields += OppoField(number, wireType, varint = v)
            }
            1 -> {
                if (offset + 8 > bytes.size) break
                offset += 8
                fields += OppoField(number, wireType)
            }
            2 -> {
                var len = 0L; var s = 0; var ok = false
                while (offset < bytes.size && s <= 63) {
                    val part = bytes[offset++].toInt() and 0xff
                    len = len or ((part and 0x7f).toLong() shl s)
                    if ((part and 0x80) == 0) { ok = true; break }
                    s += 7
                }
                if (!ok || len < 0L || len > bytes.size - offset) break
                val end = offset + len.toInt()
                fields += OppoField(number, wireType, raw = bytes.copyOfRange(offset, end))
                offset = end
            }
            5 -> {
                if (offset + 4 > bytes.size) break
                offset += 4
                fields += OppoField(number, wireType)
            }
            else -> break
        }
    }
    return OppoMsg(fields)
}

private class OppoField(val number: Int, val wireType: Int, val raw: ByteArray? = null, val varint: Long? = null)

private class OppoMsg(val fields: List<OppoField>) {
    fun first(number: Int): OppoField? = fields.firstOrNull { it.number == number }
    fun all(number: Int): List<OppoField> = fields.filter { it.number == number }
    fun long(number: Int, default: Long = 0L): Long = first(number)?.varint ?: default
    fun string(number: Int): String = first(number)?.raw?.decodeToString().orEmpty()
    fun child(field: OppoField): OppoMsg? = field.raw?.let(::parseProto)
}

internal object OppoSigner {
    const val ACCEPT = "application/x2-protostuff; charset=UTF-8"
    private const val OAK = "cdb09c43063ea6bb"
    private const val SECOND_KEY = "09bdc58acb383220be08f4fe8a43775179"
    private const val OBSCURE_CODE =
        "STORENEWMIICeAIBADANBgkqhkiG9w0BAQEFAASCAmIwggJeAgEAAoGBANYFY/UJGSzhIhpx6YM5KJ9yRHc7YeURxzb9tDvJvMfENHlnP3DtVkOIjERbpsSd76fjtZnMWY60TpGLGyrNkvuV40L15JQhHAo9yURpPQoI0eg3SLFmTEI/MUiPRCwfwYf2deqKKlsmMSysYYHX9JiGzQuWiYZaawxprSuiqDGvAgMBAAECgYEAtQ0QV00gGABISljNMy5aeDBBTSBWG2OjxJhxLRbndZM81OsMFysgC7dq+bUS6ke1YrDWgsoFhRxxTtx/2gDYciGp/c/h0Td5pGw7T9W6zo2xWI5oh1WyTnn0Xj17O9CmOk4fFDpJ6bapL+fyDy7gkEUChJ9+p66WSAlsfUhJ2TECQQD5sFWMGE2IiEuz4fIPaDrNSTHeFQQr/ZpZ7VzB2tcG7GyZRx5YORbZmX1jR7l3H4F98MgqCGs88w6FKnCpxDK3AkEA225CphAcfyiH0ShlZxEXBgIYt3V8nQuc/g2KJtiV6eeFkxmOMHbVTPGkARvt5VoPYEjwPTg43oqTDJVtlWagyQJBAOvEeJLno9aHNExvznyD4/pR4hec6qqLNgMyIYMfHCl6d3UodVvC1HO1/nMPl+4GvuRnxuoBtxj/PTe7AlUbYPMCQQDOkf4sVv58tqslO+I6JNyHy3F5RCELtuMUR6rG5x46FLqqwGQbO8ORq+m5IZHTV/Uhr4h6GXNwDQRh1EpVW0gBAkAp/v3tPI1riz6UuG0I6uf5er26yl5evPyPrjrD299L4Qy/1EIunayC7JYcSGlR01+EDYYgwUkec+QgrRC/NstV"

    private const val CHANNEL = "4101"
    private const val CLIENT_VERSION_CODE = "122280"
    private const val CLIENT_VERSION_NAME = "12.22.80"
    private const val HEYTAP_PKG_VERSION = "38"
    private const val STAT_APP_CODE = "210"
    private const val USER_AGENT_STR = "realme/RMX5062/36/16/V16.1.0/$STAT_APP_CODE/$CHANNEL/$CLIENT_VERSION_CODE/$CLIENT_VERSION_NAME"
    private const val OCS_STR = "realme/RMX5062/36/16/V16.1.0/$STAT_APP_CODE/RMX5062_16.0.8.301(CN01)/$CLIENT_VERSION_CODE"

    private val SECONDARY_KEYS = arrayOf(
        "cab2f5d94d4eea71", "3e8d4f1ce5aa6e09", "c5ca81b0391663db", "517e95007dd031cb", "f8730121dba1cf23",
    )
    private val SECONDARY_SALTS = arrayOf(
        "d9275c219e852eb5e60cb5ceccd523b5",
        "6bf7d491e5ab9da2931f91eb4c9a1640",
        "0ca3e6b70c4e0fc4cf53ead33d158e83",
        "464c6045b59a38069a3e585d8bfe3b90",
        "f1184b1998cccddd10aa5b8dd039ef8f",
    )
    private const val HEX = "0123456789ABCDEF"

    fun headers(method: String, url: String, instanceId: String): Map<String, String> {
        val timestamp = System.currentTimeMillis()
        val parsed = URI(url)
        val path = decodeUrlComponent(parsed.rawPath.orEmpty())
        val query = decodeUrlComponent(parsed.rawQuery.orEmpty())
        val openId = openId(instanceId)
        val ocs = formUrlEncode(OCS_STR)
        val ua = formUrlEncode(USER_AGENT_STR)
        val sign = sign(ocs + timestamp + openId + path + query)
        val sgInput = (formUrlEncode(path + query) + ACCEPT + method.lowercase() + openId + timestamp).lowercase()
        val sg = secondarySign(sgInput, sign)
        return linkedMapOf(
            "Accept" to ACCEPT,
            "Content-Type" to ACCEPT,
            "User-Agent" to ua,
            "oak" to OAK,
            "id" to openId,
            "ocs" to ocs,
            "appid" to "realme#20171#CN",
            "appversion" to CLIENT_VERSION_NAME,
            "pkg-ver" to HEYTAP_PKG_VERSION,
            "romver" to HEYTAP_PKG_VERSION,
            "t" to timestamp.toString(),
            "sign" to sign,
            "sg" to sg,
            "user-region" to "CN",
            "system-locale" to "zh-CN",
            "supported-locales" to "zh-CN",
            "locale" to "zh-CN",
        )
    }

    internal fun openId(seed: String): String {
        fun derive(kind: String) = StoreCrypto.sha256Hex("AppMarket/oppo-open-id/v1/$kind\u0000$seed")
        return "/${derive("guid")}/${derive("ouid")}/${derive("duid")}"
    }

    internal fun sign(input: String): String = StoreCrypto.md5(
        key2Bytes() + input.encodeToByteArray() +
            (input.length + 48).toString().encodeToByteArray() + OBSCURE_CODE.encodeToByteArray(),
    ).toHex()

    internal fun secondarySign(input: String, sign: String): String {
        val first = input + OAK + sign
        val firstWithLen = first + first.encodeToByteArray().size.toString()
        val firstDigest = StoreCrypto.md5(firstWithLen.encodeToByteArray())
        val checksum = firstDigest.sumOf { kotlin.math.abs(it.toInt()) % 10 }
        val digit = checksum % 10
        val index = digit % SECONDARY_KEYS.size
        val second = input + SECONDARY_KEYS[index] + SECONDARY_SALTS[index]
        val secondWithLen = second + second.encodeToByteArray().size.toString()
        val digest = if (digit < 5) {
            StoreCrypto.md5(secondWithLen.encodeToByteArray())
        } else {
            StoreCrypto.sha1(secondWithLen.encodeToByteArray())
        }
        return digest.toHex()
    }

    private fun key2Bytes(): ByteArray =
        (OAK + SECOND_KEY.substring(18, 34) + SECOND_KEY.substring(2, 18)).encodeToByteArray()

    private fun decodeUrlComponent(raw: String): String =
        if (raw.isEmpty()) "" else runCatching { URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8") }.getOrDefault(raw)

    private fun formUrlEncode(value: String): String {
        val out = StringBuilder(value.length)
        value.encodeToByteArray().forEach { byte ->
            val code = byte.toInt() and 0xff
            when {
                code == 0x20 -> out.append('+')
                code in 'a'.code..'z'.code || code in 'A'.code..'Z'.code || code in '0'.code..'9'.code ||
                    code == '-'.code || code == '.'.code || code == '*'.code || code == '_'.code -> out.append(code.toChar())
                else -> out.append('%').append(HEX[code ushr 4]).append(HEX[code and 0x0f])
            }
        }
        return out.toString()
    }
}
