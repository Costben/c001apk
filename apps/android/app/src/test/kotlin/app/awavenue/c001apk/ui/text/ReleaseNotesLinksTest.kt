package app.awavenue.c001apk.ui.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseNotesLinksTest {
    @Test
    fun shortensGithubCommitToSevenCharacters() {
        assertEquals(
            "abc1234",
            shortGitHubLinkLabel("https://github.com/owner/repo/commit/abc1234def5678901234567890abcdef12345678"),
        )
        assertEquals(
            "abc1234",
            shortGitHubLinkLabel("https://github.com/owner/repo/commit/abc1234?diff=split"),
        )
        assertEquals(
            "abc1234",
            shortGitHubLinkLabel("https://github.com/owner/repo/commit/abc1234#diff-123"),
        )
    }

    @Test
    fun shortensPullRequestsAndIssuesToNumbers() {
        assertEquals("#123", shortGitHubLinkLabel("https://github.com/owner/repo/pull/123"))
        assertEquals("#123", shortGitHubLinkLabel("https://github.com/owner/repo/pull/123/files"))
        assertEquals("#45", shortGitHubLinkLabel("https://github.com/owner/repo/issues/45"))
        assertEquals("#45", shortGitHubLinkLabel("https://github.com/owner/repo/issues/45#issuecomment-1"))
    }

    @Test
    fun shortensCompareToTagRange() {
        assertEquals(
            "v1.0.0...v1.1.0",
            shortGitHubLinkLabel("https://github.com/owner/repo/compare/v1.0.0...v1.1.0"),
        )
    }

    @Test
    fun leavesOtherLinksUntouched() {
        assertNull(shortGitHubLinkLabel("https://github.com/owner/repo/releases/tag/v1.2.3"))
        assertNull(shortGitHubLinkLabel("https://example.com/owner/repo/commit/abc1234"))
        assertNull(shortGitHubLinkLabel("https://github.com/owner/repo/pull/not-a-number"))
    }

    @Test
    fun linkLabelKeepsCustomTextButReplacesTheUrlItself() {
        val commitUrl = "https://github.com/owner/repo/commit/abc1234def5678"
        assertEquals("abc1234", releaseLinkLabel(commitUrl, commitUrl))
        assertEquals("abc1234", releaseLinkLabel("https://github.com/owner/repo/commit/abc1234def5678", commitUrl))
        assertEquals("fix crash", releaseLinkLabel("fix crash", commitUrl))
        assertEquals("https://example.com/readme", releaseLinkLabel("", "https://example.com/readme"))
    }

    @Test
    fun scanUrlEndStopsAtWhitespaceAndTrailingPunctuation() {
        val text = "see https://github.com/o/r/pull/1, then more"
        val start = text.indexOf("https://")
        val end = scanUrlEnd(text, start)
        assertEquals("https://github.com/o/r/pull/1", text.substring(start, end))

        val chinese = "链接 https://github.com/o/r/pull/2。"
        val chineseStart = chinese.indexOf("https://")
        assertEquals("https://github.com/o/r/pull/2", chinese.substring(chineseStart, scanUrlEnd(chinese, chineseStart)))
    }
}
