package app.awavenue.c001apk.data.stores

import app.awavenue.c001apk.data.stores.StoreCrypto.upgradeHttps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.math.absoluteValue

/**
 * Anonymous Samsung Galaxy Store (China endpoint) client ported from `HSSkyBoy/AppMarket`
 * (Apache-2.0) `SamsungProtocol.kt`, `SamsungXml.kt`, and `SamsungApi.kt`.
 */
internal class SamsungStoreClient(
    baseClient: OkHttpClient,
    private val installationId: String = "c001apk-samsung-anonymous",
    private val supportedAbis: () -> List<String> = ::deviceSupportedAbis,
) : StoreClient {
    override val source: StoreSource = StoreSource.SAMSUNG

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val stduk: String = StoreCrypto.sha256Hex("${installationId}kjk3syk6wkj5")

    override suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate> {
        val candidates = installed.filter { it.packageName.isNotBlank() && it.versionCode > 0L }
        if (candidates.isEmpty()) return emptyList()
        return withTimeoutOrNull(16_000L) {
            withContext(Dispatchers.IO) {
                val byPkg = candidates.associateBy { it.packageName.lowercase() }
                candidates.chunked(UPDATE_BATCH_SIZE).flatMap { batch ->
                    runCatching { requestUpdateBatch(batch) }.getOrDefault(emptyList())
                }.mapNotNull { product ->
                    val pkg = product.value("GUID", "packageName").trim()
                    val local = byPkg[pkg.lowercase()] ?: return@mapNotNull null
                    val update = product.toStoreUpdate(local.packageName) ?: return@mapNotNull null
                    if (update.versionCode <= local.versionCode) null else update
                }.distinctBy { it.packageName }
            }
        }.orEmpty()
    }

    override suspend fun lookupPackage(installed: StorePackage): StoreUpdate? {
        if (installed.packageName.isBlank()) return null
        return withTimeoutOrNull(10_000L) {
            withContext(Dispatchers.IO) {
                val searchRes = runCatching {
                    val params = baseParams().apply {
                        put("keyword", installed.packageName)
                        put("imgWidth", "135")
                        put("imgHeight", "135")
                        put("alignOrder", "bestMatch")
                        put("startNum", "1")
                        put("endNum", "10")
                        put("contentType", "all")
                        put("storeContentType", "Apps")
                        put("status", "0")
                        put("qlDomainCode", "sa")
                        put("qlDeviceType", "phone")
                        put("qlInputMethod", "")
                        put("runestoneYn", "N")
                    }
                    call("2040", "searchProductListEx2Notc", params).lists
                        .firstOrNull { it.value("GUID", "packageName").equals(installed.packageName, ignoreCase = true) }
                }.getOrNull() ?: return@withContext null

                val productId = searchRes.value("productID")
                val guid = searchRes.value("GUID", "packageName").ifBlank { installed.packageName }
                val detail = runCatching {
                    val main = call(
                        "2290",
                        "guidProductDetailExMain",
                        baseParams().apply {
                            put("GUID", guid)
                            put("productID", productId)
                            put("productImgWidth", "135")
                            put("productImgHeight", "135")
                            put("lkAppIncludedYN", "Y")
                            put("predeployed", "0")
                            put("triggeredFrom", "detail")
                        },
                    ).lists.firstOrNull().orEmpty()
                    val overview = call(
                        "2291",
                        "guidProductDetailExOverview",
                        baseParams().apply {
                            put("GUID", guid)
                            put("productID", productId)
                            put("imgWidth", "1080")
                            put("imgHeight", "1920")
                            put("runestoneYn", "N")
                            put("userAge", "")
                        },
                    ).lists.firstOrNull().orEmpty()
                    overview + main
                }.getOrDefault(searchRes)

                detail.toStoreUpdate(guid)
            }
        }
    }

    override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload =
        withContext(Dispatchers.IO) {
            val productId = update.metadata["productId"].orEmpty()
            val guid = update.metadata["guid"].orEmpty().ifBlank { update.packageName }
            val linkProduct = update.metadata["linkProduct"] == "1"
            val tencentLast = update.metadata["lastInterface"].orEmpty()

            if (linkProduct) {
                val info = tencentDownloadInfo(guid, tencentLast)
                val uri = info.value("downLoadURI", "downloadURI").upgradeHttps()
                if (!uri.startsWith("https://", ignoreCase = true)) {
                    throw IllegalStateException("三星商店未返回有效的 HTTPS 下载地址")
                }
                val orderParams = baseParams().apply {
                    put("productID", productId)
                    put("GUID", guid)
                    put("autoUpdateYN", "N")
                    put("versionCode", update.versionCode.toString())
                }
                runCatching { call("3013", "createOrderForTencent", orderParams) }
                return@withContext StoreDownload(
                    url = uri,
                    sizeBytes = info.value("contentsSize", "installSize").toLongOrNull() ?: update.sizeBytes,
                )
            }

            val statelessParams = linkedMapOf(
                "GUID" to guid,
                "imei" to installationId,
                "stduk" to stduk,
                "extuk" to installationId,
                "dowloadType" to "new",
                "autoUpdateYN" to "N",
                "deepLinkSource" to "N",
                "predeployed" to "0",
                "resumeYN" to "N",
                "productID" to productId,
            )
            var values = runCatching {
                call("2311", "downloadEx2", statelessParams).lists.firstOrNull().orEmpty()
            }.getOrDefault(emptyMap())

            if (values.value("downLoadURI", "downloadURI").isBlank()) {
                val purchaseParams = baseParams().apply {
                    put("productID", productId)
                    put("couponIssuedSEQ", "")
                    put("GUID", guid)
                    put("paymentAmountPrice", "")
                    put("testPurchaseYn", "N")
                    put("autoUpdateYN", "N")
                    put("deepLinkSource", "N")
                    put("resumeYN", "N")
                    put("userID", "")
                    put("predeployed", "0")
                }
                values = runCatching {
                    call("3010", "easybuyPurchase", purchaseParams).lists.firstOrNull().orEmpty()
                }.getOrDefault(emptyMap())
            }

            if (values.value("downLoadURI", "downloadURI").isBlank()) {
                values = runCatching { tencentDownloadInfo(guid, tencentLast) }.getOrDefault(emptyMap())
            }

            val uri = values.value("downLoadURI", "downloadURI").upgradeHttps()
            if (!uri.startsWith("https://", ignoreCase = true)) {
                throw IllegalStateException("三星应用商店暂未返回可用的 HTTPS 下载地址")
            }
            StoreDownload(
                url = uri,
                sizeBytes = values.value("contentsSize", "installSize").toLongOrNull() ?: update.sizeBytes,
            )
        }

    private fun tencentDownloadInfo(guid: String, lastInterface: String): Map<String, String> {
        val params = linkedMapOf(
            "stduk" to stduk,
            "extuk" to installationId,
            "GUID" to guid,
            "tencentSource" to "general",
            "lastInterfaceName" to lastInterface.ifBlank { "searchProductListEx2Notc" },
        )
        val res = call("2801", "downloadInfoForTencent", params)
        return res.lists.firstOrNull().orEmpty()
    }

    private fun requestUpdateBatch(batch: List<StorePackage>): List<Map<String, String>> {
        val loadApp = batch.joinToString("||") { item ->
            "${item.packageName}@@${item.versionCode}@1@N"
        }
        val params = baseParams().apply {
            put("imgWidth", "135")
            put("imgHeight", "135")
            put("loadApp", loadApp)
            put("predeployed", "0")
            put("justForCount", "N")
            put("autoUpdateYN", "N")
        }
        return call("2389", "getUpdateList", params).lists
    }

    private fun baseParams(): LinkedHashMap<String, String> = linkedMapOf(
        "imei" to installationId,
        "stduk" to stduk,
        "extuk" to installationId,
    )

    private fun call(id: String, name: String, params: Map<String, String>): XmlResponse {
        val body = buildRequestXml(id, name, params)
        val url = "$CHINA_ODC?reqId=$id&ot=01&ct=B"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "image/webp")
            .post(body.toRequestBody(TEXT_MEDIA))
            .build()
        val (code, text) = client.executeText(req)
        if (code !in 200..299) throw IllegalStateException("Samsung HTTP $code")
        val parsed = parseResponseXml(text)
        if (parsed.returnCode != 0) throw IllegalStateException("Samsung error ${parsed.returnCode}")
        return parsed
    }

    internal fun buildRequestXml(id: String, name: String, params: Map<String, String>): String {
        val abis = supportedAbis()
        val primaryAbi = primaryDeviceAbi(abis)
        val abiFeature = if (is64BitAbiList(abis)) "abi64=$primaryAbi" else "abi32=$primaryAbi"
        val nowMs = System.currentTimeMillis()
        val isoNow = Instant.ofEpochMilli(nowMs).toString()
        val hour = isoNow.take(13).filter(Char::isDigit).padEnd(10, '0')
        val day = isoNow.drop(8).take(2).toIntOrNull()?.toString() ?: "1"
        val txId = day + StoreCrypto.sha256Hex("${stduk}${hour}GalaxyApps").take(7)
        return buildString(1024) {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\" ?>")
            append("<SamsungProtocol")
            attr("networkType", "0")
            attr("version2", VERSION_NAME)
            attr("lang", "CHI")
            attr("openApiVersion", "36")
            attr("deviceModel", "SM-S9280")
            attr("deviceMakerName", "samsung")
            attr("deviceMakerType", "0")
            attr("mcc", "460")
            attr("mnc", "00")
            attr("csc", "CHC")
            attr("odcVersion", VERSION_NAME)
            attr("storeFilter", "")
            attr("supportFeature", "")
            attr("version", "7.8")
            attr("filter", "1")
            attr("odcType", "01")
            attr("storeMode", "0")
            attr("cacheVersion", "1")
            attr("systemId", nowMs.toString())
            attr("sessionId", installationId)
            attr("logId", stduk.take(16))
            attr("deviceFeature", "locale=CHI||$abiFeature||oneUiVersion=60100")
            attr("userMode", "0")
            append('>')
            append("<request")
            attr("name", name)
            attr("id", id)
            attr("numParam", params.size.toString())
            attr("transactionId", txId)
            append('>')
            params.forEach { (k, v) ->
                append("<param name=\"").append(escapeXml(k)).append("\">")
                append(escapeXml(v))
                append("</param>")
            }
            append("</request></SamsungProtocol>")
        }
    }

    private fun Map<String, String>.toStoreUpdate(fallbackPkg: String): StoreUpdate? {
        if (value("playStoreProductYN").equals("Y", true)) return null
        if (value("installable").equals("N", true) || value("installableYN").equals("N", true)) return null
        val guid = value("GUID", "packageName").ifBlank { fallbackPkg }.trim()
        val productId = value("productID")
        val versionCode = value("versionCode").toLongOrNull() ?: 0L
        if (guid.isBlank() || versionCode <= 0L) return null
        val linkProduct = value("linkProductYn") == "1"
        val lastInterface = value("usedApi", "lastInterfaceName")
        val appId = productId.toLongOrNull()
            ?: guid.fold(1125899906842597L) { acc, c -> acc * 31 + c.code }.absoluteValue.coerceAtLeast(1L)
        return StoreUpdate(
            packageName = guid,
            displayName = value("productName").ifBlank { guid },
            versionName = value("version"),
            versionCode = versionCode,
            sizeBytes = value("realContentSize", "realContentsSize", "contentsSize").toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
            changeLog = value("updateDescription"),
            iconUrl = value("productImgUrl", "productImgURL").upgradeHttps(),
            source = StoreSource.SAMSUNG,
            appId = appId,
            metadata = buildMap {
                put("productId", productId)
                put("guid", guid)
                if (linkProduct) put("linkProduct", "1")
                if (lastInterface.isNotBlank()) put("lastInterface", lastInterface)
            },
        )
    }

    private fun Map<String, String>.value(vararg keys: String): String {
        keys.forEach { key -> entries.firstOrNull { it.key.equals(key, true) }?.value?.let { return it } }
        return ""
    }

    private fun StringBuilder.attr(name: String, value: String) {
        append(' ').append(name).append("=\"").append(escapeXml(value)).append('"')
    }

    private data class XmlNode(
        val name: String,
        val attrs: Map<String, String>,
        val text: String,
        val children: List<XmlNode>,
    ) {
        fun namedValues(): Map<String, String> = buildMap {
            fun visit(node: XmlNode) {
                node.children.forEach { child ->
                    child.attrs["name"]?.let { k -> if (k !in this) put(k, child.text.trim()) }
                    visit(child)
                }
            }
            visit(this@XmlNode)
        }
    }

    internal data class XmlResponse(val returnCode: Int, val lists: List<Map<String, String>>)

    companion object {
        internal fun parseResponseXml(raw: String): XmlResponse {
            val root = parseXml(raw)
            val response = if (root.name.equals("response", true)) root else findChild(root, "response")
                ?: error("Missing Samsung response node")
            val lists = response.children.filter { it.name.equals("list", true) }
            return XmlResponse(
                returnCode = response.attrs["returnCode"]?.toIntOrNull() ?: -1,
                lists = lists.map(XmlNode::namedValues),
            )
        }

        private fun findChild(node: XmlNode, name: String): XmlNode? {
            node.children.forEach { if (it.name.equals(name, true)) return it }
            node.children.forEach { findChild(it, name)?.let { found -> return found } }
            return null
        }

        private class MutableXml(
            val name: String,
            val attrs: Map<String, String>,
            val text: StringBuilder = StringBuilder(),
            val children: MutableList<MutableXml> = mutableListOf(),
        ) {
            fun freeze(): XmlNode = XmlNode(name, attrs, decodeXml(text.toString()), children.map(MutableXml::freeze))
        }

        private fun parseXml(raw: String): XmlNode {
            val doc = MutableXml("#doc", emptyMap())
            val stack = mutableListOf(doc)
            var idx = 0
            while (idx < raw.length) {
                val lt = raw.indexOf('<', idx)
                if (lt < 0) {
                    stack.last().text.append(raw.substring(idx))
                    break
                }
                if (lt > idx) stack.last().text.append(raw.substring(idx, lt))
                when {
                    raw.startsWith("<!--", lt) -> {
                        val end = raw.indexOf("-->", lt + 4)
                        idx = if (end < 0) raw.length else end + 3
                    }
                    raw.startsWith("<![CDATA[", lt) -> {
                        val end = raw.indexOf("]]>", lt + 9)
                        val vEnd = if (end < 0) raw.length else end
                        stack.last().text.append(raw.substring(lt + 9, vEnd))
                        idx = if (end < 0) raw.length else end + 3
                    }
                    raw.startsWith("<?", lt) -> {
                        val end = raw.indexOf("?>", lt + 2)
                        idx = if (end < 0) raw.length else end + 2
                    }
                    raw.startsWith("<!", lt) -> {
                        val end = tagEnd(raw, lt + 2)
                        idx = if (end < 0) raw.length else end + 1
                    }
                    raw.startsWith("</", lt) -> {
                        val end = raw.indexOf('>', lt + 2)
                        if (stack.size > 1) stack.removeAt(stack.lastIndex)
                        idx = if (end < 0) raw.length else end + 1
                    }
                    else -> {
                        val end = tagEnd(raw, lt + 1)
                        if (end < 0) break
                        var body = raw.substring(lt + 1, end).trim()
                        val selfClose = body.endsWith('/')
                        if (selfClose) body = body.dropLast(1).trimEnd()
                        val nameEnd = body.indexOfFirst(Char::isWhitespace).let { if (it < 0) body.length else it }
                        val rawName = body.substring(0, nameEnd)
                        val node = MutableXml(rawName.substringAfter(':'), parseAttrs(body.substring(nameEnd)))
                        stack.last().children += node
                        if (!selfClose) stack += node
                        idx = end + 1
                    }
                }
            }
            return (doc.children.firstOrNull() ?: error("Empty XML")).freeze()
        }

        private fun tagEnd(raw: String, start: Int): Int {
            var quote: Char? = null
            for (i in start until raw.length) {
                val c = raw[i]
                if (quote == null && (c == '"' || c == '\'')) quote = c
                else if (quote == c) quote = null
                else if (quote == null && c == '>') return i
            }
            return -1
        }

        private fun parseAttrs(raw: String): Map<String, String> = buildMap {
            var i = 0
            while (i < raw.length) {
                while (i < raw.length && raw[i].isWhitespace()) i++
                val start = i
                while (i < raw.length && !raw[i].isWhitespace() && raw[i] != '=') i++
                if (i == start) break
                val key = raw.substring(start, i).substringAfter(':')
                while (i < raw.length && raw[i].isWhitespace()) i++
                if (i >= raw.length || raw[i] != '=') continue
                i++
                while (i < raw.length && raw[i].isWhitespace()) i++
                if (i >= raw.length || (raw[i] != '"' && raw[i] != '\'')) continue
                val q = raw[i++]
                val vStart = i
                while (i < raw.length && raw[i] != q) i++
                put(key, decodeXml(raw.substring(vStart, i)))
                if (i < raw.length) i++
            }
        }

        private fun escapeXml(value: String): String = buildString(value.length + 16) {
            value.forEach { c ->
                append(
                    when (c) {
                        '&' -> "&amp;"
                        '<' -> "&lt;"
                        '>' -> "&gt;"
                        '"' -> "&quot;"
                        '\'' -> "&apos;"
                        else -> c
                    },
                )
            }
        }

        private fun decodeXml(raw: String): String {
            var v = raw
            repeat(3) {
                val decoded = v
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace("&quot;", "\"")
                    .replace("&apos;", "'")
                    .replace("&amp;", "&")
                if (decoded == v) return v
                v = decoded
            }
            return v
        }

        private const val CHINA_ODC = "https://cn-ms.galaxyappstore.com/ods.as"
        private const val VERSION_NAME = "4.6.08.11"
        private const val UPDATE_BATCH_SIZE = 80
        private val TEXT_MEDIA = "text/plain; charset=utf-8".toMediaType()
    }
}
