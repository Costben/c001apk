package app.awavenue.c001apk.data

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.io.File

data class IgnoredAppUpdate(
    val packageName: String,
    val appName: String = "",
    val permanent: Boolean = false,
    val ignoredVersionCode: Long = 0L,
    val ignoredVersionTag: String = "",
    val ignoredDisplayVersion: String = "",
    val updatedAt: Long = 0L,
) {
    fun matchesCoolapk(remoteVersionCode: Long?): Boolean {
        if (permanent) return true
        if (remoteVersionCode == null || ignoredVersionCode <= 0L) return false
        return remoteVersionCode <= ignoredVersionCode
    }

    fun matchesGitHub(release: GitHubAppRelease): Boolean {
        if (permanent) return true
        if (ignoredVersionTag.isEmpty()) return false
        if (release.tagName == ignoredVersionTag) return true
        return !GitHubReleaseMatcher.isNewerRelease(ignoredVersionTag, release)
    }

    fun toJson(): JsonObject = buildJsonObject {
        put("packageName", JsonPrimitive(packageName))
        put("appName", JsonPrimitive(appName))
        put("permanent", JsonPrimitive(permanent))
        put("ignoredVersionCode", JsonPrimitive(ignoredVersionCode))
        put("ignoredVersionTag", JsonPrimitive(ignoredVersionTag))
        put("ignoredDisplayVersion", JsonPrimitive(ignoredDisplayVersion))
        put("updatedAt", JsonPrimitive(updatedAt))
    }

    companion object {
        fun fromJson(obj: JsonObject): IgnoredAppUpdate? {
            val pkg = (obj["packageName"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
            if (pkg.isEmpty()) return null
            return IgnoredAppUpdate(
                packageName = pkg,
                appName = (obj["appName"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                permanent = (obj["permanent"] as? JsonPrimitive)?.booleanOrNull ?: false,
                ignoredVersionCode = (obj["ignoredVersionCode"] as? JsonPrimitive)?.longOrNull ?: 0L,
                ignoredVersionTag = (obj["ignoredVersionTag"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                ignoredDisplayVersion = (obj["ignoredDisplayVersion"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                updatedAt = (obj["updatedAt"] as? JsonPrimitive)?.longOrNull ?: 0L,
            )
        }

        fun encodeList(items: List<IgnoredAppUpdate>): String =
            buildJsonArray { items.forEach { add(it.toJson()) } }.toString()

        fun decodeList(raw: String): List<IgnoredAppUpdate> =
            (Json.parseToJsonElement(raw) as? JsonArray)
                ?.mapNotNull { (it as? JsonObject)?.let(::fromJson) }
                .orEmpty()
    }
}

/**
 * Persists per-app update ignore rules: either ignoring a single offered version (re-enabling
 * automatically once a newer version ships) or permanently ignoring updates for the package.
 */
class IgnoredAppUpdateStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, FILE_NAME)
    private val entries = mutableStateMapOf<String, IgnoredAppUpdate>()

    init {
        if (file.isFile) {
            runCatching {
                IgnoredAppUpdate.decodeList(file.readText())
            }.getOrDefault(emptyList()).forEach { item ->
                entries[item.packageName] = item
            }
        }
    }

    fun allIgnored(): List<IgnoredAppUpdate> =
        entries.values.sortedByDescending { it.updatedAt }

    fun count(): Int = entries.size

    fun ignorePermanently(packageName: String, appName: String) {
        if (packageName.isBlank()) return
        entries[packageName] = IgnoredAppUpdate(
            packageName = packageName,
            appName = appName.ifBlank { packageName },
            permanent = true,
            updatedAt = System.currentTimeMillis(),
        )
        persist()
    }

    fun ignoreThisVersion(
        packageName: String,
        appName: String,
        versionCode: Long = 0L,
        versionTag: String = "",
        displayVersion: String = "",
    ) {
        if (packageName.isBlank()) return
        entries[packageName] = IgnoredAppUpdate(
            packageName = packageName,
            appName = appName.ifBlank { packageName },
            permanent = false,
            ignoredVersionCode = versionCode,
            ignoredVersionTag = versionTag,
            ignoredDisplayVersion = displayVersion,
            updatedAt = System.currentTimeMillis(),
        )
        persist()
    }

    fun unignore(packageName: String) {
        if (entries.remove(packageName) != null) {
            persist()
        }
    }

    fun replaceAll(items: List<IgnoredAppUpdate>) {
        entries.clear()
        items.forEach { entries[it.packageName] = it }
        persist()
    }

    fun isCoolapkIgnored(packageName: String, remoteVersionCode: Long?): Boolean =
        entries[packageName]?.matchesCoolapk(remoteVersionCode) == true

    fun isGitHubIgnored(packageName: String, release: GitHubAppRelease): Boolean =
        entries[packageName]?.matchesGitHub(release) == true

    private fun persist() {
        val snapshot = entries.values.toList()
        runCatching {
            val tmp = File(appContext.filesDir, "$FILE_NAME.tmp")
            tmp.writeText(IgnoredAppUpdate.encodeList(snapshot))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    private companion object {
        const val FILE_NAME = "ignored_app_updates.json"
    }
}
