package app.awavenue.c001apk.data

import app.awavenue.c001apk.model.ContentFilterPreferences
import app.awavenue.c001apk.model.decodeContentFilter
import app.awavenue.c001apk.model.toJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BackupKind(val wire: String, val label: String) {
    Preferences("preferences", "配置"),
    Full("full", "完整配置"),
    ;

    companion object {
        fun fromWire(value: String?): BackupKind? = entries.firstOrNull { it.wire == value }
    }
}

data class ConfigBackupSnapshot(
    val kind: BackupKind,
    val settingsEntries: JsonObject,
    val contentFilter: ContentFilterPreferences,
    val blockedUsers: List<String>,
    val blockedTopics: List<String>,
    val localFollowSecretEnabled: Boolean,
    val localFollowUsers: List<LocalFollowUser>,
    val favFeeds: Map<String, FavHistoryItem>,
    val historyFeeds: Map<String, FavHistoryItem>,
    val searchHistory: List<String>,
    val githubSources: List<GitHubUpdateSource>,
    val ignoredUpdates: List<IgnoredAppUpdate>,
    val accountsVault: JsonObject? = null,
    val sessid: String = "",
)

data class BackupPreview(
    val kind: BackupKind,
    val exportedAt: Long,
    val appVersion: String,
    val settingsCount: Int,
    val blockedUsersCount: Int,
    val blockedTopicsCount: Int,
    val localFollowCount: Int,
    val favCount: Int,
    val historyCount: Int,
    val searchHistoryCount: Int,
    val githubSourceCount: Int,
    val ignoredUpdateCount: Int,
    val accountCount: Int,
    val activeAccountName: String?,
    val snapshot: ConfigBackupSnapshot,
)

data class BackupRestoreResult(
    val kind: BackupKind,
    val accountCount: Int,
)

object ConfigBackupCodec {
    const val FORMAT_ID = "c001apk-config-backup"
    const val CURRENT_VERSION = 1

    private val prettyJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val NON_PORTABLE_SETTINGS_KEYS = setOf(
        "fullBackupUnlocked",
        "installTime",
        "szlmId",
        "versionName",
        "apiVersion",
        "versionCode",
        "manufacturer",
        "brand",
        "model",
        "buildNumber",
        "sdkInt",
        "androidVersion",
        "xAppDevice",
    )

    fun defaultFileName(kind: BackupKind, now: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))
        return when (kind) {
            BackupKind.Preferences -> "c001apk-config-$stamp.json"
            BackupKind.Full -> "c001apk-full-config-$stamp.json"
        }
    }

    fun encode(
        snapshot: ConfigBackupSnapshot,
        appVersion: String,
        exportedAt: Long = System.currentTimeMillis(),
    ): String {
        val safeSettings = if (snapshot.kind == BackupKind.Preferences) {
            filterSettingsForPreferences(snapshot.settingsEntries)
        } else {
            snapshot.settingsEntries
        }
        val sections = buildJsonObject {
            put("settings", safeSettings)
            put("contentFilter", snapshot.contentFilter.toJson())
            put(
                "blacklist",
                buildJsonObject {
                    put("users", encodeStringArray(snapshot.blockedUsers))
                    put("topics", encodeStringArray(snapshot.blockedTopics))
                },
            )
            put(
                "localFollow",
                buildJsonObject {
                    put("secretEnabled", JsonPrimitive(snapshot.localFollowSecretEnabled))
                    put(
                        "users",
                        buildJsonArray {
                            snapshot.localFollowUsers.forEach { user ->
                                add(
                                    buildJsonObject {
                                        put("uid", JsonPrimitive(user.uid))
                                        put("name", JsonPrimitive(user.name))
                                        put("avatar", JsonPrimitive(user.avatar))
                                    },
                                )
                            }
                        },
                    )
                },
            )
            put(
                "history",
                buildJsonObject {
                    put("favs", encodeHistoryMap(snapshot.favFeeds))
                    put("history", encodeHistoryMap(snapshot.historyFeeds))
                },
            )
            put("searchHistory", encodeStringArray(snapshot.searchHistory))
            put(
                "githubSources",
                buildJsonArray { snapshot.githubSources.forEach { add(it.toJson()) } },
            )
            put(
                "ignoredUpdates",
                buildJsonArray { snapshot.ignoredUpdates.forEach { add(it.toJson()) } },
            )
            if (snapshot.kind == BackupKind.Full) {
                put("accounts", snapshot.accountsVault ?: JsonObject(emptyMap()))
                put("session", buildJsonObject { put("sessid", JsonPrimitive(snapshot.sessid)) })
            }
        }
        val root = buildJsonObject {
            put("format", JsonPrimitive(FORMAT_ID))
            put("version", JsonPrimitive(CURRENT_VERSION))
            put("kind", JsonPrimitive(snapshot.kind.wire))
            put("exportedAt", JsonPrimitive(exportedAt))
            put("appVersion", JsonPrimitive(appVersion))
            put("sections", sections)
        }
        return prettyJson.encodeToString(JsonObject.serializer(), root)
    }

    fun decodeAndValidate(raw: String, expectedKind: BackupKind): BackupPreview {
        val root = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            ?: throw IllegalArgumentException("配置文件不是有效的 JSON 对象")

        val format = (root["format"] as? JsonPrimitive)?.contentOrNull
        if (format != FORMAT_ID) {
            throw IllegalArgumentException("不是有效的 c001apk 配置文件")
        }

        val version = (root["version"] as? JsonPrimitive)?.intOrNull ?: 0
        if (version !in 1..CURRENT_VERSION) {
            throw IllegalArgumentException("配置文件版本不受支持（v$version）")
        }

        val kind = BackupKind.fromWire((root["kind"] as? JsonPrimitive)?.contentOrNull)
            ?: throw IllegalArgumentException("配置文件类型无效")

        if (kind != expectedKind) {
            val message = when (kind) {
                BackupKind.Full -> "这是完整配置备份（含登录凭证），请使用“导入完整配置”"
                BackupKind.Preferences -> "这是普通配置备份（不含登录凭证），请使用“导入配置”"
            }
            throw IllegalArgumentException(message)
        }

        val sections = root["sections"] as? JsonObject
            ?: throw IllegalArgumentException("配置文件缺少 sections 数据")

        val exportedAt = (root["exportedAt"] as? JsonPrimitive)?.longOrNull ?: 0L
        val appVersion = (root["appVersion"] as? JsonPrimitive)?.contentOrNull.orEmpty()

        val rawSettings = sections["settings"] as? JsonObject ?: JsonObject(emptyMap())
        val settingsEntries = if (kind == BackupKind.Preferences) {
            filterSettingsForPreferences(rawSettings)
        } else {
            rawSettings
        }

        val contentFilter = (sections["contentFilter"] as? JsonObject)
            ?.let { decodeContentFilter(it.toString()) }
            ?: ContentFilterPreferences()

        val blacklistObj = sections["blacklist"] as? JsonObject
        val blockedUsers = decodeStringArray(blacklistObj?.get("users"))
        val blockedTopics = decodeStringArray(blacklistObj?.get("topics"))

        val localFollowObj = sections["localFollow"] as? JsonObject
        val localFollowSecret = (localFollowObj?.get("secretEnabled") as? JsonPrimitive)?.booleanOrNull ?: false
        val localFollowUsers = (localFollowObj?.get("users") as? JsonArray)
            ?.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val uid = (obj["uid"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                if (uid.isEmpty()) return@mapNotNull null
                LocalFollowUser(
                    uid = uid,
                    name = (obj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                    avatar = (obj["avatar"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                )
            }
            .orEmpty()

        val historyObj = sections["history"] as? JsonObject
        val favFeeds = decodeHistoryMap(historyObj?.get("favs"))
        val historyFeeds = decodeHistoryMap(historyObj?.get("history"))
        val searchHistory = decodeStringArray(sections["searchHistory"])

        val githubSources = (sections["githubSources"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.let(GitHubUpdateSource::fromJson) }
            .orEmpty()
        val ignoredUpdates = (sections["ignoredUpdates"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.let(IgnoredAppUpdate::fromJson) }
            .orEmpty()

        val accountsVault = if (kind == BackupKind.Full) {
            sections["accounts"] as? JsonObject ?: JsonObject(emptyMap())
        } else {
            null
        }
        val sessid = if (kind == BackupKind.Full) {
            ((sections["session"] as? JsonObject)?.get("sessid") as? JsonPrimitive)?.contentOrNull.orEmpty()
        } else {
            ""
        }

        val savedAccounts = if (kind == BackupKind.Full) {
            (accountsVault?.get("accounts") as? JsonArray)
                ?.mapNotNull(SavedAccount::decode)
                .orEmpty()
        } else {
            emptyList()
        }
        val activeUid = if (kind == BackupKind.Full) {
            (accountsVault?.get("activeUid") as? JsonPrimitive)?.takeIf { it != JsonNull }?.contentOrNull
        } else {
            null
        }
        val activeAccountName = activeUid?.let { uid ->
            savedAccounts.firstOrNull { it.uid == uid }?.displayName?.ifBlank { uid } ?: uid
        }

        val snapshot = ConfigBackupSnapshot(
            kind = kind,
            settingsEntries = settingsEntries,
            contentFilter = contentFilter,
            blockedUsers = blockedUsers,
            blockedTopics = blockedTopics,
            localFollowSecretEnabled = localFollowSecret,
            localFollowUsers = localFollowUsers,
            favFeeds = favFeeds,
            historyFeeds = historyFeeds,
            searchHistory = searchHistory,
            githubSources = githubSources,
            ignoredUpdates = ignoredUpdates,
            accountsVault = accountsVault,
            sessid = sessid,
        )

        return BackupPreview(
            kind = kind,
            exportedAt = exportedAt,
            appVersion = appVersion,
            settingsCount = settingsEntries.size,
            blockedUsersCount = blockedUsers.size,
            blockedTopicsCount = blockedTopics.size,
            localFollowCount = localFollowUsers.size,
            favCount = favFeeds.size,
            historyCount = historyFeeds.size,
            searchHistoryCount = searchHistory.size,
            githubSourceCount = githubSources.size,
            ignoredUpdateCount = ignoredUpdates.size,
            accountCount = savedAccounts.size,
            activeAccountName = activeAccountName,
            snapshot = snapshot,
        )
    }

    private fun filterSettingsForPreferences(entries: JsonObject): JsonObject =
        JsonObject(entries.filterKeys { it !in NON_PORTABLE_SETTINGS_KEYS })

    private fun encodeStringArray(values: List<String>): JsonArray =
        buildJsonArray { values.forEach { add(JsonPrimitive(it)) } }

    private fun decodeStringArray(element: Any?): List<String> =
        (element as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            .orEmpty()

    private fun encodeHistoryMap(values: Map<String, FavHistoryItem>): JsonObject =
        buildJsonObject { values.forEach { (id, item) -> put(id, item.toJson()) } }

    private fun decodeHistoryMap(element: Any?): Map<String, FavHistoryItem> {
        val obj = element as? JsonObject ?: return emptyMap()
        return buildMap {
            for ((key, value) in obj) {
                val entryObj = value as? JsonObject ?: continue
                val item = FavHistoryItem.fromJson(entryObj)
                if (item.id.isNotEmpty()) put(key, item)
            }
        }
    }
}

/**
 * Exports and restores c001apk settings, rules, and local data — and optionally full account
 * credentials + device identity when full backup mode is unlocked.
 */
class ConfigBackupRepository(
    private val settings: AppSettings,
    private val contentFilter: ContentFilterStore,
    private val blacklist: BlacklistStore,
    private val localFollow: LocalFollowStore,
    private val history: HistoryStore,
    private val searchHistory: SearchHistoryStore,
    private val githubSources: GitHubUpdateSourceStore,
    private val ignoredUpdates: IgnoredAppUpdateStore,
    private val accounts: AccountStore,
    private val session: SessionStore,
    private val appVersion: String,
) {
    fun exportJson(kind: BackupKind): String {
        val includeSensitive = kind == BackupKind.Full
        val snapshot = ConfigBackupSnapshot(
            kind = kind,
            settingsEntries = settings.exportPreferenceEntries(includeDeviceIdentity = includeSensitive),
            contentFilter = contentFilter.preferences,
            blockedUsers = blacklist.userBlacklist,
            blockedTopics = blacklist.topicBlacklist,
            localFollowSecretEnabled = localFollow.secretEnabled,
            localFollowUsers = localFollow.users,
            favFeeds = history.exportMap(HistoryType.Fav),
            historyFeeds = history.exportMap(HistoryType.History),
            searchHistory = searchHistory.keywords,
            githubSources = githubSources.allSources(),
            ignoredUpdates = ignoredUpdates.allIgnored(),
            accountsVault = if (includeSensitive) accounts.exportVault() else null,
            sessid = if (includeSensitive) session.sessid else "",
        )
        return ConfigBackupCodec.encode(snapshot, appVersion = appVersion)
    }

    fun inspectBackup(raw: String, expectedKind: BackupKind): BackupPreview =
        ConfigBackupCodec.decodeAndValidate(raw, expectedKind)

    fun applyBackup(preview: BackupPreview): BackupRestoreResult {
        val snapshot = preview.snapshot
        val includeSensitive = snapshot.kind == BackupKind.Full
        settings.applyPreferenceEntries(snapshot.settingsEntries, includeDeviceIdentity = includeSensitive)
        contentFilter.save(snapshot.contentFilter)
        blacklist.replaceAll(snapshot.blockedUsers, snapshot.blockedTopics)
        localFollow.replaceAll(snapshot.localFollowUsers, snapshot.localFollowSecretEnabled)
        history.replaceAll(snapshot.favFeeds, snapshot.historyFeeds)
        searchHistory.replaceAll(snapshot.searchHistory)
        githubSources.replaceAll(snapshot.githubSources)
        ignoredUpdates.replaceAll(snapshot.ignoredUpdates)
        if (includeSensitive) {
            accounts.restoreVault(snapshot.accountsVault, snapshot.sessid)
        }
        return BackupRestoreResult(
            kind = snapshot.kind,
            accountCount = preview.accountCount,
        )
    }
}
