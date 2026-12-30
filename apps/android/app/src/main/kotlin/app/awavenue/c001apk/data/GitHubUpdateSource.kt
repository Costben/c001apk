package app.awavenue.c001apk.data

import android.content.Context
import android.os.Build
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class GitHubUpdateSource(
    val packageName: String,
    val repo: String,
    val includePrerelease: Boolean = false,
    val updatedAt: Long = 0L,
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("packageName", JsonPrimitive(packageName))
        put("repo", JsonPrimitive(repo))
        put("includePrerelease", JsonPrimitive(includePrerelease))
        put("updatedAt", JsonPrimitive(updatedAt))
    }

    companion object {
        fun fromJson(obj: JsonObject): GitHubUpdateSource? {
            val pkg = (obj["packageName"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
            val repo = (obj["repo"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
            if (pkg.isEmpty() || repo.isEmpty()) return null
            return GitHubUpdateSource(
                packageName = pkg,
                repo = repo,
                includePrerelease = (obj["includePrerelease"] as? JsonPrimitive)?.booleanOrNull ?: false,
                updatedAt = (obj["updatedAt"] as? JsonPrimitive)?.longOrNull ?: 0L,
            )
        }

        fun encodeList(items: List<GitHubUpdateSource>): String =
            buildJsonArray { items.forEach { add(it.toJson()) } }.toString()

        fun decodeList(raw: String): List<GitHubUpdateSource> =
            (Json.parseToJsonElement(raw) as? JsonArray)
                ?.mapNotNull { (it as? JsonObject)?.let(::fromJson) }
                .orEmpty()
    }
}

data class GitHubApkAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

data class GitHubAppRelease(
    val repo: String,
    val tagName: String,
    val releaseName: String,
    val htmlUrl: String,
    val notes: String,
    val prerelease: Boolean,
    val publishedAt: Long?,
    val assets: List<GitHubApkAsset>,
) {
    /** Deterministic positive state key for [app.awavenue.c001apk.platform.ApkDownloadManager]. */
    val stateKey: Long
        get() = ((tagName.hashCode().toLong() and 0x7FFF_FFFFL) or 0x1_0000_0000L)

    val displayVersion: String
        get() = tagName.ifBlank { releaseName }

    fun pickApkAsset(abis: List<String> = Build.SUPPORTED_ABIS.toList()): GitHubApkAsset? =
        GitHubReleaseMatcher.pickBestApkAsset(assets, abis)
}

sealed interface GitHubCheckResult {
    data class Success(
        val source: GitHubUpdateSource,
        val release: GitHubAppRelease,
        val hasUpdate: Boolean,
    ) : GitHubCheckResult

    data class Failed(
        val source: GitHubUpdateSource,
        val message: String,
    ) : GitHubCheckResult
}

data class GitHubReleasePage(
    val items: List<GitHubAppRelease>,
    val hasMore: Boolean,
)

/**
 * Persists user-configured GitHub repositories for installed apps (especially open-source apps
 * not listed on Coolapk) and caches release checks across screens.
 */
class GitHubUpdateSourceStore(
    context: Context,
    baseClient: OkHttpClient,
) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, FILE_NAME)
    private val http = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val sources = mutableStateMapOf<String, GitHubUpdateSource>()
    private val cachedChecks = mutableStateMapOf<String, GitHubCheckResult>()

    init {
        if (file.isFile) {
            runCatching {
                GitHubUpdateSource.decodeList(file.readText())
            }.getOrDefault(emptyList()).forEach { source ->
                sources[source.packageName] = source
            }
        }
    }

    fun sourceFor(packageName: String): GitHubUpdateSource? = sources[packageName]

    fun allSources(): List<GitHubUpdateSource> = sources.values.sortedByDescending { it.updatedAt }

    fun cachedResult(packageName: String): GitHubCheckResult? = cachedChecks[packageName]

    fun bind(packageName: String, repoInput: String, includePrerelease: Boolean): GitHubUpdateSource? {
        val normalized = GitHubReleaseMatcher.normalizeRepo(repoInput) ?: return null
        val source = GitHubUpdateSource(
            packageName = packageName,
            repo = normalized,
            includePrerelease = includePrerelease,
            updatedAt = System.currentTimeMillis(),
        )
        sources[packageName] = source
        cachedChecks.remove(packageName)
        persist()
        return source
    }

    fun unbind(packageName: String) {
        if (sources.remove(packageName) != null) {
            cachedChecks.remove(packageName)
            persist()
        }
    }

    fun replaceAll(items: List<GitHubUpdateSource>) {
        sources.clear()
        items.forEach { sources[it.packageName] = it }
        cachedChecks.clear()
        persist()
    }

    suspend fun checkApp(
        source: GitHubUpdateSource,
        installedVersionName: String,
    ): GitHubCheckResult {
        val result = try {
            val release = fetchRelease(source)
            val newer = GitHubReleaseMatcher.isNewerRelease(installedVersionName, release)
            GitHubCheckResult.Success(source = source, release = release, hasUpdate = newer)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            GitHubCheckResult.Failed(source, e.message ?: "无法解析 GitHub Release")
        } catch (_: IOException) {
            GitHubCheckResult.Failed(source, "检查更新失败，请检查网络")
        } catch (_: Exception) {
            GitHubCheckResult.Failed(source, "检查更新失败，请稍后重试")
        }
        cachedChecks[source.packageName] = result
        return result
    }

    suspend fun checkAllInstalled(
        installedVersionsByPackage: Map<String, String>,
    ): List<GitHubCheckResult.Success> = coroutineScope {
        val active = sources.values.filter { it.packageName in installedVersionsByPackage }
        if (active.isEmpty()) return@coroutineScope emptyList()
        active.map { source ->
            async {
                val localVer = installedVersionsByPackage[source.packageName].orEmpty()
                checkApp(source, localVer) as? GitHubCheckResult.Success
            }
        }.awaitAll().filterNotNull()
    }

    suspend fun fetchReleasesPage(
        source: GitHubUpdateSource,
        page: Int = 1,
        perPage: Int = HISTORY_PAGE_SIZE,
    ): GitHubReleasePage = withContext(Dispatchers.IO) {
        val safePage = page.coerceAtLeast(1)
        val safePerPage = perPage.coerceIn(1, 100)
        val endpoint = "https://api.github.com/repos/${source.repo}/releases?per_page=$safePerPage&page=$safePage"
        val body = executeGet(
            endpoint = endpoint,
            notFoundMessage = "未找到仓库或 Release，请核对仓库名称",
        )
        val parsed = GitHubReleaseMatcher.parseReleaseListPage(
            repo = source.repo,
            body = body,
            includePrerelease = source.includePrerelease,
            perPage = safePerPage,
        )
        GitHubReleasePage(items = parsed.first, hasMore = parsed.second)
    }

    private suspend fun fetchRelease(source: GitHubUpdateSource): GitHubAppRelease = withContext(Dispatchers.IO) {
        val endpoint = if (source.includePrerelease) {
            "https://api.github.com/repos/${source.repo}/releases?per_page=15"
        } else {
            "https://api.github.com/repos/${source.repo}/releases/latest"
        }
        val body = executeGet(
            endpoint = endpoint,
            notFoundMessage = if (source.includePrerelease) {
                "未找到仓库或 Release，请核对仓库名称"
            } else {
                "未找到正式版 Release，可开启「包含预发布版本」重试"
            },
        )
        if (source.includePrerelease) {
            GitHubReleaseMatcher.parseReleaseList(source.repo, body).firstOrNull()
                ?: throw IllegalArgumentException("未找到可用的 Release")
        } else {
            GitHubReleaseMatcher.parseSingleRelease(source.repo, body)
        }
    }

    private fun executeGet(endpoint: String, notFoundMessage: String): String {
        val request = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "c001apk-github-updater")
            .build()
        val (code, body) = http.newCall(request).execute().use { it.code to it.body.string() }
        when (code) {
            403, 429 -> throw IllegalArgumentException("GitHub 请求过于频繁，请稍后重试")
            404 -> throw IllegalArgumentException(notFoundMessage)
            !in 200..299 -> throw IllegalArgumentException("GitHub API 返回异常（HTTP $code）")
        }
        return body
    }

    private fun persist() {
        val snapshot = sources.values.toList()
        runCatching {
            val tmp = File(appContext.filesDir, "$FILE_NAME.tmp")
            tmp.writeText(GitHubUpdateSource.encodeList(snapshot))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    private companion object {
        const val FILE_NAME = "github_update_sources.json"
        const val HISTORY_PAGE_SIZE = 20
    }
}

object GitHubReleaseMatcher {
    private val json = Json { ignoreUnknownKeys = true }
    private val REPO_SEGMENT = Regex("""^[A-Za-z0-9_.-]+$""")
    private val PRE_RELEASE_TOKENS = listOf("dev", "nightly", "snapshot", "pre", "alpha", "beta", "rc")
    private val DEBUG_OR_UNSIGNED_REGEX = tokenRegex("debug", "unsigned")
    private val UNIVERSAL_REGEX = tokenRegex("universal", "all", "noarch")
    private val KNOWN_ABI_REGEXES = listOf(
        "arm64-v8a" to tokenRegex("arm64-v8a", "arm64_v8a", "arm64v8a", "aarch64", "arm64", "armv8a", "armv8", "v8a"),
        "armeabi-v7a" to tokenRegex("armeabi-v7a", "armeabi_v7a", "armeabiv7a", "armeabi", "armv7a", "armv7", "v7a", "arm32"),
        "x86_64" to tokenRegex("x86_64", "x86-64", "x8664", "amd64", "x64"),
        "x86" to tokenRegex("x86(?![_-]?64)", "i686", "i386"),
    )

    private fun tokenRegex(vararg tokens: String): Regex =
        Regex("""(?:^|[^a-z0-9])(?:${tokens.joinToString("|")})(?:$|[^a-z0-9])""")

    /** Normalizes `owner/repo` or `https://github.com/owner/repo/...` into `owner/repo`. */
    fun normalizeRepo(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val path = when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> {
                val url = trimmed.toHttpUrlOrNull() ?: return null
                if (!url.host.equals("github.com", ignoreCase = true) &&
                    !url.host.equals("www.github.com", ignoreCase = true)
                ) {
                    return null
                }
                url.pathSegments.filter { it.isNotEmpty() }
            }
            trimmed.startsWith("github.com/", ignoreCase = true) ||
                trimmed.startsWith("www.github.com/", ignoreCase = true) -> {
                trimmed.substringAfter('/').split('/').filter { it.isNotEmpty() }
            }
            else -> trimmed.trim('/').split('/').filter { it.isNotEmpty() }
        }
        if (path.size < 2) return null
        val owner = path[0]
        val repo = path[1].removeSuffix(".git")
        if (!REPO_SEGMENT.matches(owner) || !REPO_SEGMENT.matches(repo)) return null
        return "$owner/$repo"
    }

    fun parseSingleRelease(repo: String, body: String): GitHubAppRelease {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: throw IllegalArgumentException("Release 数据格式异常")
        return parseReleaseObject(repo, root)
            ?: throw IllegalArgumentException("Release 不可用或为草稿")
    }

    fun parseReleaseList(repo: String, body: String): List<GitHubAppRelease> {
        val array = runCatching { json.parseToJsonElement(body) as? JsonArray }.getOrNull()
            ?: throw IllegalArgumentException("Release 列表格式异常")
        return array.mapNotNull { (it as? JsonObject)?.let { obj -> parseReleaseObject(repo, obj) } }
    }

    fun parseReleaseListPage(
        repo: String,
        body: String,
        includePrerelease: Boolean,
        perPage: Int,
    ): Pair<List<GitHubAppRelease>, Boolean> {
        val array = runCatching { json.parseToJsonElement(body) as? JsonArray }.getOrNull()
            ?: throw IllegalArgumentException("Release 列表格式异常")
        val items = array.mapNotNull { (it as? JsonObject)?.let { obj -> parseReleaseObject(repo, obj) } }
            .filter { includePrerelease || !it.prerelease }
        return items to (array.size >= perPage)
    }

    fun isSameVersion(installedVersionName: String, release: GitHubAppRelease): Boolean {
        val localClean = normalizeLooseVersion(installedVersionName)
        if (localClean.isEmpty()) return false
        val tagNorm = normalizeLooseVersion(release.tagName)
        val nameNorm = normalizeLooseVersion(release.releaseName)
        return localClean == tagNorm || (nameNorm.isNotEmpty() && localClean == nameNorm)
    }

    private fun parseReleaseObject(repo: String, obj: JsonObject): GitHubAppRelease? {
        val draft = (obj["draft"] as? JsonPrimitive)?.booleanOrNull ?: true
        if (draft) return null
        val prerelease = (obj["prerelease"] as? JsonPrimitive)?.booleanOrNull ?: false
        val tagName = (obj["tag_name"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
        val releaseName = (obj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
        val htmlUrl = (obj["html_url"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
        if (tagName.isEmpty() || htmlUrl.isEmpty()) return null

        val pageUrl = htmlUrl.toHttpUrlOrNull() ?: return null
        if (pageUrl.scheme != "https" || !pageUrl.host.equals("github.com", ignoreCase = true)) return null

        val assetsArray = (obj["assets"] as? JsonArray).orEmpty()
        val assets = buildList {
            for (element in assetsArray) {
                val assetObj = element as? JsonObject ?: continue
                val name = (assetObj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val downloadUrl = (assetObj["browser_download_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val state = (assetObj["state"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val size = (assetObj["size"] as? JsonPrimitive)?.longOrNull ?: 0L
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                if (state.isNotEmpty() && state != "uploaded") continue
                if (size <= 0L) continue
                val parsed = downloadUrl.toHttpUrlOrNull() ?: continue
                if (parsed.scheme == "https" && parsed.host.equals("github.com", ignoreCase = true)) {
                    add(GitHubApkAsset(name = name, downloadUrl = downloadUrl, sizeBytes = size))
                }
            }
        }
        val notes = (obj["body"] as? JsonPrimitive)?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: "此版本未提供更新说明，请查看 GitHub Release 页面。"
        val publishedAt = (obj["published_at"] as? JsonPrimitive)?.contentOrNull?.let {
            runCatching { java.time.Instant.parse(it).epochSecond }.getOrNull()
        }
        return GitHubAppRelease(
            repo = repo,
            tagName = tagName,
            releaseName = releaseName,
            htmlUrl = htmlUrl,
            notes = notes,
            prerelease = prerelease,
            publishedAt = publishedAt,
            assets = assets,
        )
    }

    fun pickBestApkAsset(assets: List<GitHubApkAsset>, deviceAbis: List<String>): GitHubApkAsset? {
        if (assets.isEmpty()) return null
        if (assets.size == 1) return assets.first()
        return assets.maxByOrNull { asset -> scoreAsset(asset.name, deviceAbis) }
    }

    private fun scoreAsset(fileName: String, deviceAbis: List<String>): Int {
        val lower = fileName.lowercase(Locale.ROOT)
        var score = 0
        if (DEBUG_OR_UNSIGNED_REGEX.containsMatchIn(lower)) score -= 40
        if (UNIVERSAL_REGEX.containsMatchIn(lower)) score += 25

        val matchedAbis = KNOWN_ABI_REGEXES.filter { (_, regex) ->
            regex.containsMatchIn(lower)
        }.map { it.first }

        if (matchedAbis.isEmpty()) {
            // No arch suffix usually means universal APK.
            score += 30
        } else {
            val bestDeviceRank = matchedAbis
                .mapNotNull { abi -> deviceAbis.indexOf(abi).takeIf { it >= 0 } }
                .minOrNull()
            if (bestDeviceRank != null) {
                score += 100 - bestDeviceRank * 20
            } else {
                // Explicitly targets an incompatible ABI.
                score -= 200
            }
        }
        return score
    }

    fun isNewerRelease(installedVersionName: String, release: GitHubAppRelease): Boolean {
        val localClean = installedVersionName.trim()
        val remoteTag = release.tagName.trim()
        if (localClean.isEmpty()) return true

        val localSemver = AppVersion.parseBuild(localClean)
        val remoteSemver = AppVersion.parseRelease(remoteTag)
            ?: AppVersion.parseRelease(release.releaseName.trim())
        if (localSemver != null && remoteSemver != null) {
            return remoteSemver > localSemver
        }

        val localNorm = normalizeLooseVersion(localClean)
        val remoteNorm = normalizeLooseVersion(remoteTag)
        if (localNorm == remoteNorm) return false

        val localNums = extractNumericParts(localNorm)
        val remoteNums = extractNumericParts(remoteNorm)
        if (localNums.isNotEmpty() && remoteNums.isNotEmpty()) {
            val maxLen = maxOf(localNums.size, remoteNums.size)
            for (i in 0 until maxLen) {
                val l = localNums.getOrElse(i) { 0L }
                val r = remoteNums.getOrElse(i) { 0L }
                if (r != l) return r > l
            }
            val localPre = extractPreRank(localNorm)
            val remotePre = extractPreRank(remoteNorm)
            if (localPre != remotePre) return remotePre > localPre
        }
        return false
    }

    private fun normalizeLooseVersion(value: String): String =
        value.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('+')
            .lowercase(Locale.ROOT)

    private fun extractNumericParts(normalized: String): List<Long> {
        val core = normalized.substringBefore('-')
        return Regex("""\d+""").findAll(core)
            .mapNotNull { it.value.toLongOrNull() }
            .toList()
    }

    /** Stable returns Int.MAX_VALUE; pre-release suffixes rank in ascending stability order. */
    private fun extractPreRank(normalized: String): Int {
        val suffix = normalized.substringAfter('-', "")
        if (suffix.isEmpty() || suffix == "release") return Int.MAX_VALUE
        val idx = PRE_RELEASE_TOKENS.indexOfFirst { it in suffix }
        return if (idx >= 0) idx else PRE_RELEASE_TOKENS.size
    }
}
