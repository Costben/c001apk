package app.awavenue.c001apk.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateSourceTest {
    private fun sampleRelease(
        tagName: String,
        releaseName: String = tagName,
        prerelease: Boolean = false,
        assets: List<GitHubApkAsset> = emptyList(),
    ) = GitHubAppRelease(
        repo = "wxxsfxyzm/InstallerX-Revived",
        tagName = tagName,
        releaseName = releaseName,
        htmlUrl = "https://github.com/wxxsfxyzm/InstallerX-Revived/releases/tag/$tagName",
        notes = "notes",
        prerelease = prerelease,
        publishedAt = null,
        assets = assets,
    )

    @Test
    fun normalizeRepoHandlesShortNameAndUrls() {
        assertEquals("owner/repo", GitHubReleaseMatcher.normalizeRepo("owner/repo"))
        assertEquals("owner/repo", GitHubReleaseMatcher.normalizeRepo("  https://github.com/owner/repo/releases/latest  "))
        assertEquals("owner/repo", GitHubReleaseMatcher.normalizeRepo("github.com/owner/repo.git"))
        assertNull(GitHubReleaseMatcher.normalizeRepo("https://gitlab.com/owner/repo"))
        assertNull(GitHubReleaseMatcher.normalizeRepo("only-owner"))
    }

    @Test
    fun parseReleaseFiltersUploadedApksAndSkipsDrafts() {
        val json = """
            [
              {
                "draft": true,
                "prerelease": false,
                "tag_name": "v9.9.9",
                "html_url": "https://github.com/o/r/releases/tag/v9.9.9",
                "assets": []
              },
              {
                "draft": false,
                "prerelease": false,
                "tag_name": "v1.2.3",
                "name": "Release 1.2.3",
                "html_url": "https://github.com/o/r/releases/tag/v1.2.3",
                "body": "changelog",
                "assets": [
                  {"name": "app.apk.sha256", "browser_download_url": "https://github.com/o/r/releases/download/v1.2.3/app.apk.sha256", "state": "uploaded", "size": 64},
                  {"name": "app-arm64-v8a.apk", "browser_download_url": "https://github.com/o/r/releases/download/v1.2.3/app-arm64-v8a.apk", "state": "uploaded", "size": 1024}
                ]
              }
            ]
        """.trimIndent()
        val list = GitHubReleaseMatcher.parseReleaseList("o/r", json)
        assertEquals(1, list.size)
        assertEquals("v1.2.3", list[0].tagName)
        assertEquals(1, list[0].assets.size)
        assertEquals("app-arm64-v8a.apk", list[0].assets[0].name)
    }

    @Test
    fun pickBestApkAssetMatchesDeviceAbiBeforeUniversal() {
        val assets = listOf(
            GitHubApkAsset("app-armeabi-v7a-release.apk", "https://github.com/o/r/1.apk", 100),
            GitHubApkAsset("app-universal-release.apk", "https://github.com/o/r/2.apk", 100),
            GitHubApkAsset("app-arm64-v8a-release.apk", "https://github.com/o/r/3.apk", 100),
            GitHubApkAsset("app-arm64-v8a-debug.apk", "https://github.com/o/r/4.apk", 100),
        )
        val picked = GitHubReleaseMatcher.pickBestApkAsset(assets, listOf("arm64-v8a", "armeabi-v7a"))
        assertEquals("app-arm64-v8a-release.apk", picked?.name)
    }

    @Test
    fun pickBestApkAssetRespectsTokenBoundariesAndX86Suffix() {
        // x86_64 must not match an x86-only device.
        val x86Assets = listOf(
            GitHubApkAsset("app-x86_64-release.apk", "https://github.com/o/r/x64.apk", 100),
            GitHubApkAsset("app-universal-release.apk", "https://github.com/o/r/uni.apk", 100),
        )
        assertEquals("app-universal-release.apk", GitHubReleaseMatcher.pickBestApkAsset(x86Assets, listOf("x86"))?.name)

        // Substrings like "all" inside "wallet" and "debug" inside "debugger" must not misfire.
        val boundaryAssets = listOf(
            GitHubApkAsset("debugger-arm64-v8a.apk", "https://github.com/o/r/dbg.apk", 100),
            GitHubApkAsset("debugger-arm64-v8a-debug.apk", "https://github.com/o/r/dbg2.apk", 100),
        )
        assertEquals("debugger-arm64-v8a.apk", GitHubReleaseMatcher.pickBestApkAsset(boundaryAssets, listOf("arm64-v8a"))?.name)

        val armv7Assets = listOf(
            GitHubApkAsset("app-x86_64.apk", "https://github.com/o/r/x64.apk", 100),
            GitHubApkAsset("app-armv7a.apk", "https://github.com/o/r/v7.apk", 100),
        )
        assertEquals("app-armv7a.apk", GitHubReleaseMatcher.pickBestApkAsset(armv7Assets, listOf("armeabi-v7a"))?.name)

        val walletAssets = listOf(
            GitHubApkAsset("mywallet-x86_64.apk", "https://github.com/o/r/wx64.apk", 100),
            GitHubApkAsset("mywallet-release.apk", "https://github.com/o/r/w.apk", 100),
        )
        assertEquals("mywallet-release.apk", GitHubReleaseMatcher.pickBestApkAsset(walletAssets, listOf("arm64-v8a"))?.name)
    }

    @Test
    fun isNewerReleaseHandlesSemverAndLooseVersions() {
        assertTrue(GitHubReleaseMatcher.isNewerRelease("1.2.3", sampleRelease("v1.2.4")))
        assertFalse(GitHubReleaseMatcher.isNewerRelease("1.2.4", sampleRelease("v1.2.4")))
        assertTrue(GitHubReleaseMatcher.isNewerRelease("1.2.4-beta.1", sampleRelease("v1.2.4")))
        assertFalse(GitHubReleaseMatcher.isNewerRelease("1.2.4", sampleRelease("v1.2.4-beta.1", prerelease = true)))

        assertTrue(GitHubReleaseMatcher.isNewerRelease("26.11.caccb78", sampleRelease("v26.12.0")))
        assertFalse(GitHubReleaseMatcher.isNewerRelease("26.11.caccb78", sampleRelease("26.11.caccb78")))
        assertTrue(GitHubReleaseMatcher.isNewerRelease("1.4.2", sampleRelease("v1.4.2.1")))
    }

    @Test
    fun ignoreRulesMatchSingleVersionAndPermanentCorrectly() {
        val singleCoolapk = IgnoredAppUpdate(
            packageName = "com.example",
            permanent = false,
            ignoredVersionCode = 200L,
        )
        assertTrue(singleCoolapk.matchesCoolapk(200L))
        assertTrue(singleCoolapk.matchesCoolapk(199L))
        assertFalse(singleCoolapk.matchesCoolapk(201L))

        val permanent = IgnoredAppUpdate(packageName = "com.example", permanent = true)
        assertTrue(permanent.matchesCoolapk(999L))
        assertTrue(permanent.matchesGitHub(sampleRelease("v99.0.0")))

        val singleGh = IgnoredAppUpdate(
            packageName = "com.rosan.installer.x.revived",
            permanent = false,
            ignoredVersionTag = "v1.2.0",
        )
        assertTrue(singleGh.matchesGitHub(sampleRelease("v1.2.0")))
        assertFalse(singleGh.matchesGitHub(sampleRelease("v1.2.1")))
    }

    @Test
    fun manualJsonRoundTripsIgnoredUpdatesAndGitHubSources() {
        val ignored = listOf(
            IgnoredAppUpdate(
                packageName = "com.baidu.homework",
                appName = "作业帮",
                permanent = false,
                ignoredVersionCode = 2890L,
                ignoredVersionTag = "",
                ignoredDisplayVersion = "14.57.0 (2890)",
                updatedAt = 123456789L,
            ),
            IgnoredAppUpdate(
                packageName = "com.larus.nova",
                appName = "豆包",
                permanent = true,
                updatedAt = 987654321L,
            ),
        )
        val decodedIgnored = IgnoredAppUpdate.decodeList(IgnoredAppUpdate.encodeList(ignored))
        assertEquals(ignored, decodedIgnored)

        val sources = listOf(
            GitHubUpdateSource(
                packageName = "com.rosan.installer.x.revived",
                repo = "wxxsfxyzm/InstallerX-Revived",
                includePrerelease = true,
                updatedAt = 555666777L,
            ),
        )
        val decodedSources = GitHubUpdateSource.decodeList(GitHubUpdateSource.encodeList(sources))
        assertEquals(sources, decodedSources)
    }

    @Test
    fun parseReleaseListPageFiltersPrereleasesAndDetectsHasMore() {
        val json = """
            [
              {
                "draft": false,
                "prerelease": true,
                "tag_name": "v2.0.0-rc1",
                "html_url": "https://github.com/o/r/releases/tag/v2.0.0-rc1",
                "assets": []
              },
              {
                "draft": false,
                "prerelease": false,
                "tag_name": "v1.9.0",
                "html_url": "https://github.com/o/r/releases/tag/v1.9.0",
                "assets": []
              }
            ]
        """.trimIndent()
        val (stableOnly, hasMoreStable) = GitHubReleaseMatcher.parseReleaseListPage("o/r", json, includePrerelease = false, perPage = 2)
        assertEquals(listOf("v1.9.0"), stableOnly.map { it.tagName })
        assertTrue(hasMoreStable)

        val (allItems, hasMoreAll) = GitHubReleaseMatcher.parseReleaseListPage("o/r", json, includePrerelease = true, perPage = 5)
        assertEquals(listOf("v2.0.0-rc1", "v1.9.0"), allItems.map { it.tagName })
        assertFalse(hasMoreAll)
    }

    @Test
    fun isSameVersionMatchesNormalizedTagNames() {
        assertTrue(GitHubReleaseMatcher.isSameVersion("1.2.3", sampleRelease("v1.2.3")))
        assertTrue(GitHubReleaseMatcher.isSameVersion("V1.2.3", sampleRelease("release-1", releaseName = "1.2.3")))
        assertFalse(GitHubReleaseMatcher.isSameVersion("1.2.4", sampleRelease("v1.2.3")))
    }
}
