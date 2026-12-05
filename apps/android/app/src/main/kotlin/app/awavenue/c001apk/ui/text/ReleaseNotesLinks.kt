package app.awavenue.c001apk.ui.text

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink

private val GitHubCommitUrl =
    Regex("""https?://(?:www\.)?github\.com/[^/\s]+/[^/\s]+/commit/([0-9a-fA-F]{7,40})(?:[/?#]\S*)?""")
private val GitHubPullUrl =
    Regex("""https?://(?:www\.)?github\.com/[^/\s]+/[^/\s]+/pull/(\d+)(?:[/?#]\S*)?""")
private val GitHubIssueUrl =
    Regex("""https?://(?:www\.)?github\.com/[^/\s]+/[^/\s]+/issues/(\d+)(?:[/?#]\S*)?""")
private val GitHubCompareUrl =
    Regex("""https?://(?:www\.)?github\.com/[^/\s]+/[^/\s]+/compare/([^\s?#]+)(?:[?#]\S*)?""")

/**
 * The label GitHub itself renders for a link: a seven-character commit hash, `#123` for a pull
 * request or issue, and the bare tag range for a compare link.
 */
internal fun shortGitHubLinkLabel(url: String): String? {
    val link = url.trim()
    GitHubCommitUrl.matchEntire(link)?.let { return it.groupValues[1].take(7) }
    GitHubPullUrl.matchEntire(link)?.let { return "#${it.groupValues[1]}" }
    GitHubIssueUrl.matchEntire(link)?.let { return "#${it.groupValues[1]}" }
    GitHubCompareUrl.matchEntire(link)?.let { return it.groupValues[1] }
    return null
}

/**
 * Display text for a Markdown link. Custom labels stay; a label that is itself the URL collapses
 * to the short label so GitHub's auto-generated notes do not print the whole commit URL.
 */
internal fun releaseLinkLabel(label: String, url: String): String {
    val text = label.trim()
    val looksLikeUrl = text.startsWith("http://", ignoreCase = true) ||
        text.startsWith("https://", ignoreCase = true)
    if (text.isEmpty() || looksLikeUrl || text == url) {
        return shortGitHubLinkLabel(url) ?: text.ifEmpty { url }
    }
    return text
}

internal fun isHttpUrlAt(text: String, index: Int): Boolean =
    text.startsWith("http://", index, ignoreCase = true) ||
        text.startsWith("https://", index, ignoreCase = true)

/** End (exclusive) of the URL starting at [start], without trailing sentence punctuation. */
internal fun scanUrlEnd(text: String, start: Int): Int {
    var end = start
    while (end < text.length) {
        val c = text[end]
        if (c.isWhitespace() || c in "<>\"`" || c.code > 0x2E7F) break
        end++
    }
    while (end > start && text[end - 1] in ".,;:!?)]}") end--
    return end
}

internal fun releaseLinkStyles(color: Color): TextLinkStyles = TextLinkStyles(
    style = SpanStyle(color = color),
    pressedStyle = SpanStyle(color = color.copy(alpha = color.alpha * 0.3f)),
)

/**
 * Renders release notes for a single [androidx.compose.foundation.text.BasicText]-style preview:
 * Markdown links keep their label and bare URLs become links, with GitHub commit, pull request,
 * issue and compare URLs shown in the short form GitHub uses.
 */
fun buildLinkedReleaseText(source: String, linkColor: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < source.length) {
        if (source[i] == '[') {
            val close = source.indexOf("](", i + 1)
            val end = if (close < 0) -1 else source.indexOf(')', close + 2)
            if (end > 0) {
                val label = source.substring(i + 1, close)
                val url = source.substring(close + 2, end).trim()
                if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                    withLink(LinkAnnotation.Url(url, releaseLinkStyles(linkColor))) {
                        append(releaseLinkLabel(label, url))
                    }
                } else {
                    append(label)
                }
                i = end + 1
                continue
            }
        }
        if (isHttpUrlAt(source, i) && (i == 0 || !source[i - 1].isLetterOrDigit())) {
            val end = scanUrlEnd(source, i)
            val url = source.substring(i, end)
            withLink(LinkAnnotation.Url(url, releaseLinkStyles(linkColor))) {
                append(shortGitHubLinkLabel(url) ?: url)
            }
            i = end
            continue
        }
        append(source[i])
        i++
    }
}
