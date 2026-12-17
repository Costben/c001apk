package app.awavenue.c001apk.ui.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/** The shared side of every screen that talks to the system: hints, clipboard, share, browser. */

fun Context.toast(message: String) {
    if (message.isEmpty()) return
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

fun Context.copyText(text: String, hint: String = "已复制") {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("c001apk", text))
    toast(hint)
}

private val SchemePrefix = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")
private val SchemeAuthorityPrefix = Regex("^([A-Za-z][A-Za-z0-9+.-]*)://")
private val WebHostPattern = Regex("^[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+$")
private val NonWebFallbackSchemes = setOf("http", "https", "intent", "file", "content", "market", "coolmarket")
private val XianyuHosts = setOf("2.taobao.com", "goofish.com", "market.m.taobao.com")

internal fun resolveBrowserUrl(raw: String): String? {
    val url = raw.trim()
    if (url.isEmpty()) return null
    return when {
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> url
        url.startsWith("//") -> url.substring(2).takeIf { it.isNotEmpty() }?.let { "https://$it" }
        SchemePrefix.containsMatchIn(url) -> url
        url.startsWith("/") -> "https://www.coolapk.com$url"
        else -> "https://www.coolapk.com/$url"
    }
}

/**
 * Turns an app deep-link whose authority is a web hostname (e.g. `fleamarket://2.taobao.com/...`)
 * into an HTTPS fallback URL when the target app is not installed. Non-web authorities such as
 * `bilibili://video/123` return null instead of opening an invalid host in the browser.
 */
internal fun fallbackHttpsUrl(target: String): String? {
    val match = SchemeAuthorityPrefix.find(target) ?: return null
    val scheme = match.groupValues[1].lowercase()
    if (scheme in NonWebFallbackSchemes) return null
    val rest = target.substring(match.range.last + 1)
    val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#')
    val host = authority.substringAfterLast('@').substringBefore(':')
    if (!WebHostPattern.matches(host)) return null
    return "https://$rest"
}

/**
 * Rewrites known Xianyu web hosts to the `fleamarket://` app scheme. Short redirectors such as
 * `m.tb.cn` return null so they open through the browser instead of landing on an unhandled route
 * inside the Xianyu app.
 */
internal fun xianyuAppSchemeUrl(raw: String): String? {
    val url = raw.trim()
    if (url.isEmpty()) return null
    if (url.startsWith("fleamarket://", ignoreCase = true)) return url
    val match = SchemeAuthorityPrefix.find(url) ?: return null
    val scheme = match.groupValues[1].lowercase()
    if (scheme != "http" && scheme != "https") return null
    val rest = url.substring(match.range.last + 1)
    val host = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        .substringAfterLast('@').substringBefore(':').lowercase()
    val supported = XianyuHosts.any { host == it || host.endsWith(".$it") }
    return if (supported) "fleamarket://$rest" else null
}

fun Context.openBrowser(url: String) {
    val target = resolveBrowserUrl(url) ?: return
    val opened = runCatching {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
    }.isSuccess
    if (opened) return
    val fallback = fallbackHttpsUrl(target)
    if (fallback != null) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallback))) }
            .onFailure { toast("没有可用的浏览器或应用") }
    } else if (target.startsWith("http://", ignoreCase = true) || target.startsWith("https://", ignoreCase = true)) {
        toast("没有可用的浏览器")
    } else {
        toast("没有可用的应用")
    }
}

fun Context.openXianyuLink(url: String) {
    val target = url.trim()
    if (target.isEmpty()) return
    val scheme = xianyuAppSchemeUrl(target)
    if (scheme != null) {
        val opened = runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(scheme)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (opened) return
    }
    openBrowser(target)
}

fun Context.shareText(text: String, subject: String? = null) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
    }
    runCatching { startActivity(Intent.createChooser(intent, null)) }
}

/** Shares a locally written file; the caller supplies a cache path it can write to. */
fun Context.shareFile(file: File, mimeType: String, subject: String? = null) {
    if (!file.exists()) return
    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { startActivity(Intent.createChooser(intent, null)) }
}

