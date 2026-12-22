package app.awavenue.c001apk.data

import app.awavenue.c001apk.model.ContentFilterPreferences
import app.awavenue.c001apk.model.ContentRule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigBackupTest {
    private fun sampleSettings(): JsonObject = buildJsonObject {
        put("darkMode", buildJsonObject { put("t", JsonPrimitive("i")); put("v", JsonPrimitive(2)) })
        put("fontScale", buildJsonObject { put("t", JsonPrimitive("f")); put("v", JsonPrimitive(1.1f)) })
        put("showEmoji", buildJsonObject { put("t", JsonPrimitive("b")); put("v", JsonPrimitive(false)) })
        put("homeTabName", buildJsonObject { put("t", JsonPrimitive("s")); put("v", JsonPrimitive("Follow")) })
        put(
            "homeTabOrder",
            buildJsonObject { put("t", JsonPrimitive("s")); put("v", JsonPrimitive("Follow,Feed,Hot,App,Topic,Product,CoolPic")) },
        )
        put(
            "bottomBarItems",
            buildJsonObject { put("t", JsonPrimitive("s")); put("v", JsonPrimitive("Home,Notifications,Mine")) },
        )
        put("wideBottomBarAlwaysCentered", buildJsonObject { put("t", JsonPrimitive("b")); put("v", JsonPrimitive(true)) })
        // Sensitive keys intentionally injected to verify Preferences strips them.
        put("szlmId", buildJsonObject { put("t", JsonPrimitive("s")); put("v", JsonPrimitive("secret-szlm")) })
        put("xAppDevice", buildJsonObject { put("t", JsonPrimitive("s")); put("v", JsonPrimitive("secret-device")) })
        put("fullBackupUnlocked", buildJsonObject { put("t", JsonPrimitive("b")); put("v", JsonPrimitive(true)) })
    }

    private fun sampleSnapshot(kind: BackupKind): ConfigBackupSnapshot = ConfigBackupSnapshot(
        kind = kind,
        settingsEntries = sampleSettings(),
        contentFilter = ContentFilterPreferences(
            enabled = true,
            rules = listOf(ContentRule(id = "r1", title = "屏蔽推广", terms = listOf("广告", "推广"))),
        ),
        blockedUsers = listOf("10001", "10002"),
        blockedTopics = listOf("抽奖"),
        localFollowSecretEnabled = true,
        localFollowUsers = listOf(LocalFollowUser("20001", "酷友A", "https://example.com/a.jpg")),
        favFeeds = mapOf(
            "9001" to FavHistoryItem("9001", "20001", "酷友A", "", "收藏内容", "Pixel", 100L, 200L),
        ),
        historyFeeds = mapOf(
            "9002" to FavHistoryItem("9002", "20002", "酷友B", "", "历史内容", "OnePlus", 150L, 250L),
        ),
        searchHistory = listOf("coui", "c001apk"),
        githubSources = listOf(GitHubUpdateSource("com.example.app", "owner/repo", true, 300L)),
        ignoredUpdates = listOf(IgnoredAppUpdate("com.example.ignored", "Ignored", permanent = true)),
        accountsVault = buildJsonObject {
            put(
                "accounts",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("uid", JsonPrimitive("88888"))
                            put("username", JsonPrimitive("Tester"))
                            put("token", JsonPrimitive("secret-token-value"))
                        },
                    )
                },
            )
            put("activeUid", JsonPrimitive("88888"))
        },
        sessid = "secret-sessid-value",
    )

    @Test
    fun preferencesBackupExcludesCredentialsAndDeviceIdentity() {
        val raw = ConfigBackupCodec.encode(sampleSnapshot(BackupKind.Preferences), appVersion = "2.2.4", exportedAt = 1234L)
        assertFalse(raw.contains("secret-token-value"))
        assertFalse(raw.contains("secret-sessid-value"))
        assertFalse(raw.contains("secret-szlm"))
        assertFalse(raw.contains("secret-device"))
        assertFalse(raw.contains("fullBackupUnlocked"))

        val root = Json.parseToJsonElement(raw) as JsonObject
        val sections = root["sections"] as JsonObject
        assertFalse(sections.containsKey("accounts"))
        assertFalse(sections.containsKey("session"))

        val preview = ConfigBackupCodec.decodeAndValidate(raw, BackupKind.Preferences)
        assertEquals(BackupKind.Preferences, preview.kind)
        assertEquals(7, preview.settingsCount)
        assertTrue(preview.snapshot.settingsEntries.containsKey("homeTabName"))
        assertTrue(preview.snapshot.settingsEntries.containsKey("homeTabOrder"))
        assertTrue(preview.snapshot.settingsEntries.containsKey("bottomBarItems"))
        assertTrue(preview.snapshot.settingsEntries.containsKey("wideBottomBarAlwaysCentered"))
        assertEquals(0, preview.accountCount)
        assertNull(preview.activeAccountName)
        assertEquals(listOf("10001", "10002"), preview.snapshot.blockedUsers)
        assertEquals(listOf("coui", "c001apk"), preview.snapshot.searchHistory)
        assertEquals("owner/repo", preview.snapshot.githubSources.single().repo)
    }

    @Test
    fun fullBackupRoundTripsAccountsSessionAndDeviceParams() {
        val raw = ConfigBackupCodec.encode(sampleSnapshot(BackupKind.Full), appVersion = "2.2.4", exportedAt = 5678L)
        assertTrue(raw.contains("secret-token-value"))
        assertTrue(raw.contains("secret-sessid-value"))
        assertTrue(raw.contains("secret-szlm"))
        assertTrue(raw.contains("secret-device"))

        val preview = ConfigBackupCodec.decodeAndValidate(raw, BackupKind.Full)
        assertEquals(BackupKind.Full, preview.kind)
        assertEquals(1, preview.accountCount)
        assertEquals("Tester", preview.activeAccountName)
        assertEquals("secret-sessid-value", preview.snapshot.sessid)
        val accounts = (preview.snapshot.accountsVault?.get("accounts") as JsonArray)
        assertEquals(1, accounts.size)
        assertEquals(1, preview.favCount)
        assertEquals(1, preview.historyCount)
        assertEquals(1, preview.githubSourceCount)
        assertEquals(1, preview.ignoredUpdateCount)
    }

    @Test(expected = IllegalArgumentException::class)
    fun importingFullBackupAsPreferencesIsRejected() {
        val fullRaw = ConfigBackupCodec.encode(sampleSnapshot(BackupKind.Full), appVersion = "2.2.4")
        ConfigBackupCodec.decodeAndValidate(fullRaw, BackupKind.Preferences)
    }

    @Test(expected = IllegalArgumentException::class)
    fun importingPreferencesAsFullBackupIsRejected() {
        val prefsRaw = ConfigBackupCodec.encode(sampleSnapshot(BackupKind.Preferences), appVersion = "2.2.4")
        ConfigBackupCodec.decodeAndValidate(prefsRaw, BackupKind.Full)
    }

    @Test(expected = IllegalArgumentException::class)
    fun foreignJsonFormatIsRejected() {
        val foreign = """{"format":"other-app","version":1,"kind":"preferences","sections":{}}"""
        ConfigBackupCodec.decodeAndValidate(foreign, BackupKind.Preferences)
    }
}
