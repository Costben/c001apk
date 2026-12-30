package app.awavenue.c001apk.data.stores

import app.awavenue.c001apk.data.stores.StoreCrypto.isHexMd5
import app.awavenue.c001apk.data.stores.StoreCrypto.urlEncodeParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Anonymous vivo App Store client ported from `HSSkyBoy/AppMarket` (Apache-2.0)
 * `VivoUpdateApi.kt`, `VivoApi.kt`, and `VivoJson.kt`.
 */
internal class VivoStoreClient(
    baseClient: OkHttpClient,
    private val supportedAbis: () -> List<String> = ::deviceSupportedAbis,
) : StoreClient {
    override val source: StoreSource = StoreSource.VIVO

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val noRedirectClient: OkHttpClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    override suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate> {
        if (installed.isEmpty()) return emptyList()
        return withTimeoutOrNull(14_000L) {
            withContext(Dispatchers.IO) {
                installed.chunked(MAX_PACKAGES_PER_REQUEST).flatMap { batch ->
                    runCatching { parseUpdateResponse(requestUpdates(batch)) }.getOrDefault(emptyList())
                }.distinctBy { it.packageName }
            }
        }.orEmpty()
    }

    override suspend fun lookupPackage(installed: StorePackage): StoreUpdate? {
        if (installed.packageName.isBlank()) return null
        return withTimeoutOrNull(10_000L) {
            withContext(Dispatchers.IO) {
                val probe = installed.copy(versionCode = 0L)
                val fromBatch = runCatching {
                    parseUpdateResponse(requestUpdates(listOf(probe)))
                        .firstOrNull { it.packageName == installed.packageName }
                }.getOrNull()
                if (fromBatch != null) return@withContext fromBatch
                requestPackageSnapshot(installed.packageName)
            }
        }
    }

    override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload =
        withContext(Dispatchers.IO) {
            var candidateUrl = update.downloadUrl.ifBlank { update.metadata["downloadUrl"].orEmpty() }
            var expectedMd5 = update.metadata["md5"].orEmpty().lowercase()
            var sizeBytes = update.sizeBytes

            if (update.appId > 0L) {
                val info = runCatching { fetchPackageListItem(update.appId) }.getOrNull()
                if (info != null) {
                    if (info.long("problemLevel") >= 1L) {
                        val tip = info.str("problemSearchTips").ifBlank { "vivo 暂不提供该应用的下载" }
                        throw IllegalStateException(tip)
                    }
                    val apkUrl = info.str("download_url")
                    if (apkUrl.isNotBlank()) candidateUrl = vivoHttpsUrl(apkUrl)
                    val itemMd5 = info.str("md5").lowercase()
                    if (itemMd5.isHexMd5()) expectedMd5 = itemMd5
                    val kibSize = info.long("size")
                    if (kibSize > 0L) sizeBytes = kibSize * 1024L
                }
            }

            if (candidateUrl.isBlank()) {
                val snap = requestPackageSnapshot(update.packageName)
                    ?: throw IllegalStateException("vivo 未提供 ${update.displayName} 的下载地址")
                candidateUrl = snap.downloadUrl
                if (sizeBytes <= 0L) sizeBytes = snap.sizeBytes
            }

            val resolved = resolveVivoDownloadAsset(vivoHttpsUrl(candidateUrl))
            if (!resolved.url.startsWith("https://", ignoreCase = true)) {
                throw IllegalStateException("vivo 未返回安全的 HTTPS 下载地址")
            }
            val finalMd5 = resolved.md5.takeIf { it.isHexMd5() }
                ?: expectedMd5.takeIf { it.isHexMd5() }
                .orEmpty()
            StoreDownload(
                url = resolved.url,
                expectedDigest = finalMd5,
                sizeBytes = resolved.size.takeIf { it > 0L } ?: sizeBytes,
            )
        }

    internal fun abiParams(): Map<String, String> {
        val abis = supportedAbis()
        return mapOf(
            "suggest64Bit" to if (is64BitAbiList(abis)) "1" else "0",
            "cpuInfo" to primaryDeviceAbi(abis),
        )
    }

    private fun requestUpdates(batch: List<StorePackage>): JsonObject {
        val packagesValue = batch.joinToString(",") { app ->
            "${app.packageName}|${app.versionCode.coerceAtLeast(0L)}|0"
        }
        val params = linkedMapOf(
            "packages" to packagesValue,
            "querySource" to "2",
            "dbversion" to "0",
            "downgrade" to "0",
            "n" to "0",
            "gpInstalled" to "false",
            "gpLogin" to "false",
            "secondInstallList" to "",
            "patch_sup" to "2",
            "app_version" to DEFAULT_UPDATE_APP_VERSION,
            "appversion" to DEFAULT_UPDATE_APP_VERSION,
            "build_number" to DEFAULT_UPDATE_APP_VERSION,
            "model" to DEFAULT_MODEL,
            "deviceType" to DEFAULT_DEVICE,
            "av" to DEFAULT_SDK,
            "an" to DEFAULT_ANDROID,
            "android_version" to DEFAULT_SDK,
            "android_name" to DEFAULT_ANDROID,
            "sys_build_id" to DEFAULT_BUILD_ID,
            "density" to DEFAULT_DENSITY,
            "screensize" to DEFAULT_SCREEN,
            "mfr" to "vivo",
            "pictype" to "webp",
            "cs" to "0",
        ).apply { putAll(abiParams()) }
        val req = Request.Builder()
            .url(UPDATE_API)
            .header("User-Agent", NATIVE_UA)
            .post(urlEncodeParameters(params).toRequestBody(FORM_MEDIA))
            .build()
        val (code, text) = client.executeText(req)
        if (code !in 200..299) throw IllegalStateException("vivo 更新接口 HTTP $code")
        return StoreJson.parseToJsonElement(text) as JsonObject
    }

    private fun fetchPackageListItem(appId: Long): JsonObject? {
        val params = linkedMapOf(
            "idListStr" to appId.toString(),
            "content_complete" to "1",
            "needUpCmt" to "1",
            "app_version" to DEFAULT_MAIN_APP_VERSION,
        ).apply { putAll(abiParams()) }
        val req = Request.Builder()
            .url("$MAIN_API/port/packageList/")
            .header("User-Agent", NATIVE_UA)
            .post(urlEncodeParameters(params).toRequestBody(FORM_MEDIA))
            .build()
        val (code, text) = client.executeText(req)
        if (code !in 200..299) return null
        val root = StoreJson.parseToJsonElement(text) as? JsonObject ?: return null
        if (root.int("code", root.int("retcode", -1)) != 0) return null
        return root.obj("value")?.arr("appInfoList")?.objAt(0)?.takeIf { it.long("id") > 0L }
    }

    private fun requestPackageSnapshot(packageName: String): StoreUpdate? {
        val params = linkedMapOf(
            "package_name" to packageName,
            "content_complete" to "1",
        ).apply { putAll(abiParams()) }
        val req = Request.Builder()
            .url("$MAIN_API/port/package/")
            .header("User-Agent", NATIVE_UA)
            .post(urlEncodeParameters(params).toRequestBody(FORM_MEDIA))
            .build()
        val (code, text) = try {
            client.executeText(req)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        if (code !in 200..299) return null
        return parsePackageSnapshotXml(text, packageName)
    }

    private fun parseUpdateResponse(root: JsonObject): List<StoreUpdate> {
        val value = root.arr("value") ?: return emptyList()
        return (0 until value.size).mapNotNull { index ->
            val item = value.objAt(index) ?: return@mapNotNull null
            val packageName = item.str("package_name").trim()
            val versionCode = item.long("version_code")
            if (packageName.isBlank() || versionCode <= 0L) return@mapNotNull null
            val md5 = item.str("md5", item.str("originalMd5")).lowercase()
            val rawUrl = vivoHttpsUrl(item.str("download_url"))
            StoreUpdate(
                packageName = packageName,
                displayName = item.str("title_zh", packageName),
                versionName = item.str("version_name"),
                versionCode = versionCode,
                sizeBytes = item.long("size").coerceAtLeast(0L) * 1024L,
                changeLog = vivoPlainText(item.str("update_des")),
                iconUrl = vivoHttpsUrl(item.str("icon_url")),
                source = StoreSource.VIVO,
                appId = item.long("id"),
                downloadUrl = rawUrl,
                metadata = buildMap {
                    if (md5.isHexMd5()) put("md5", md5)
                    if (rawUrl.isNotBlank()) put("downloadUrl", rawUrl)
                },
            )
        }
    }

    private data class ResolvedAsset(
        val url: String,
        val size: Long = 0L,
        val md5: String = "",
    )

    private fun resolveVivoDownloadAsset(url: String): ResolvedAsset {
        var current = vivoHttpsUrl(url)
        repeat(MAX_REDIRECTS) {
            val req = Request.Builder().url(current).head().build()
            noRedirectClient.newCall(req).execute().use { response ->
                when (response.code) {
                    in 300..308 -> {
                        val location = response.header("Location")?.takeIf { it.isNotBlank() }
                            ?: return ResolvedAsset(current)
                        val resolved = resolveLocation(current, location)
                        current = secureVivoDownloadUrl(resolved) ?: if (resolved.startsWith("https://", true)) resolved else current
                    }
                    in 200..299 -> return ResolvedAsset(
                        url = current,
                        size = response.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L } ?: 0L,
                        md5 = response.header("X-Oss-Meta-Md5").orEmpty().lowercase(),
                    )
                    else -> return ResolvedAsset(current)
                }
            }
        }
        return ResolvedAsset(current)
    }

    companion object {
        internal fun parsePackageSnapshotXml(xml: String, fallbackPackage: String): StoreUpdate? {
            if (!PACKAGE_AVAILABLE.containsMatchIn(xml)) return null
            fun tag(name: String): String = Regex(
                "<$name>\\s*<!\\[CDATA\\[(.*?)]]>\\s*</$name>",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
            ).find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()

            val downloadUrl = vivoHttpsUrl(tag("download_url"))
            val appId = tag("id").toLongOrNull()
                ?: PACKAGE_ID_QUERY.find(downloadUrl)?.groupValues?.getOrNull(1)?.toLongOrNull()
                ?: 0L
            val pkg = tag("package_name").ifBlank { fallbackPackage }
            val verCode = tag("version_code").toLongOrNull() ?: 0L
            if (pkg.isBlank() || verCode <= 0L || downloadUrl.isBlank()) return null
            val kibSize = tag("size").toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            return StoreUpdate(
                packageName = pkg,
                displayName = tag("title_zh").ifBlank { pkg },
                versionName = tag("version_name"),
                versionCode = verCode,
                sizeBytes = kibSize * 1024L,
                changeLog = vivoPlainText(tag("introduction")),
                iconUrl = vivoHttpsUrl(tag("icon_url")),
                source = StoreSource.VIVO,
                appId = appId,
                downloadUrl = downloadUrl,
                metadata = mapOf("downloadUrl" to downloadUrl),
            )
        }

        internal fun vivoHttpsUrl(url: String): String = when {
            url.startsWith("http://img.wsdl.vivo.com.cn", ignoreCase = true) ->
                "https://imgwsdl.vivo.com.cn${url.substring("http://img.wsdl.vivo.com.cn".length)}"
            url.startsWith("http://", ignoreCase = true) -> "https://${url.substring(7)}"
            else -> url
        }

        internal fun secureVivoDownloadUrl(candidate: String): String? = runCatching {
            val secure = vivoHttpsUrl(candidate)
            val host = URI(secure).host.orEmpty().lowercase()
            secure.takeIf {
                secure.startsWith("https://", ignoreCase = true) &&
                    (host == "vivo.com.cn" || host.endsWith(".vivo.com.cn"))
            }
        }.getOrNull()

        private fun resolveLocation(base: String, location: String): String = when {
            location.startsWith("https://", ignoreCase = true) -> location
            location.startsWith("http://", ignoreCase = true) -> "https://${location.substring(7)}"
            location.startsWith("//") -> "https:$location"
            location.startsWith("/") -> {
                val origin = Regex("^https?://[^/]+").find(base)?.value
                if (origin == null) base else origin + location
            }
            else -> base
        }

        private fun vivoPlainText(html: String): String =
            html.replace(HTML_BR, "\n")
                .replace(HTML_TAG, "")
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&amp;", "&")
                .trim()

        private const val UPDATE_API = "https://update.appstore.vivo.com.cn/port/packages_update/"
        private const val MAIN_API = "https://main.appstore.vivo.com.cn"
        private const val DEFAULT_UPDATE_APP_VERSION = "61510"
        private const val DEFAULT_MAIN_APP_VERSION = "2100"
        private const val MAX_PACKAGES_PER_REQUEST = 100
        private const val MAX_REDIRECTS = 5
        private const val DEFAULT_DEVICE = "PD2408"
        private const val DEFAULT_MODEL = "V2408A"
        private const val DEFAULT_SDK = "36"
        private const val DEFAULT_ANDROID = "16"
        private const val DEFAULT_BUILD_ID = "V417IR"
        private const val DEFAULT_DENSITY = "4.0"
        private const val DEFAULT_SCREEN = "1440_2560"
        private const val NATIVE_UA = "Dalvik/2.1.0 (Linux; U; Android $DEFAULT_ANDROID; $DEFAULT_MODEL Build/$DEFAULT_BUILD_ID)"
        private val FORM_MEDIA = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()
        private val PACKAGE_AVAILABLE = Regex("<Package\\s+[^>]*info=\"1\"", RegexOption.IGNORE_CASE)
        private val PACKAGE_ID_QUERY = Regex("[?&]id=(\\d+)")
        private val HTML_BR = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
        private val HTML_TAG = Regex("<[^>]+>")
    }
}
