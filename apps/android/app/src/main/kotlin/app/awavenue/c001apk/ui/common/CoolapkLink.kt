package app.awavenue.c001apk.ui.common

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.awavenue.c001apk.C001apkApp
import app.awavenue.c001apk.platform.MessageNotifier
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.nav.FFFListType
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Navigator
import app.awavenue.c001apk.ui.nav.NotificationType
import app.awavenue.c001apk.ui.nav.Route
import java.net.URI
import java.net.URLDecoder

private const val COOLMARKET_SCHEME = "coolmarket://"
private val ExternalAppSchemePrefix = Regex("^([A-Za-z][A-Za-z0-9+.-]*)://")
private val BlockedExternalSchemes = setOf("http", "https", "coolmarket", "file", "content")

/**
 * Sends a Coolapk link to the screen that serves it, the way the Flutter client's
 * `Utils.onOpenLink` does. Returns false when nothing matched so the caller can fall back.
 */
fun openCoolapkLink(
    context: Context,
    navigator: Navigator,
    url: String,
    title: String = "",
    openInBrowser: Boolean = false,
): Boolean {
    if (url.isEmpty()) return false
    if (url.startsWith(MessageNotifier.LINK_PREFIX)) {
        val name = url.removePrefix(MessageNotifier.LINK_PREFIX).substringBefore('?')
        val type = NotificationType.entries.firstOrNull { it.name == name } ?: return false
        navigator.push(Route.Notification(type))
        return true
    }
    val path = coolapkPath(url)
    return when {
        path.startsWith("/feed/") -> {
            navigator.push(
                Route.Feed(
                    path.removePrefix("/feed/").substringBefore('?').replace('?', '&'),
                    replyId = queryValue(path, "rid").orEmpty(),
                ),
            )
            true
        }

        path.startsWith("/event/") -> {
            navigator.push(Route.Event(segment(path, "/event/").substringBefore('/')))
            true
        }

        path.startsWith("/u/") -> {
            navigator.push(Route.User(segment(path, "/u/")))
            true
        }

        path.startsWith("/apk/") -> {
            navigator.push(Route.Apk(segment(path, "/apk/")))
            true
        }

        path.startsWith("/game/") -> {
            navigator.push(Route.Apk(segment(path, "/game/")))
            true
        }

        path.startsWith("/t/") -> {
            val tag = segment(path, "/t/").replace(Regex("\\?type=[A-Za-z0-9]+"), "")
            // type=8 is the picture topic, which has its own screen rather than the tag page.
            if (path.contains("type=8")) navigator.push(Route.CoolPic(tag)) else navigator.push(Route.Topic(tag))
            true
        }

        path.startsWith("/product/") -> {
            navigator.push(Route.Product(segment(path, "/product/")))
            true
        }

        path.startsWith("/page?url=") -> {
            navigator.push(Route.Carousel(url = path.removePrefix("/page?url="), title = title, isInit = true))
            true
        }

        path.startsWith("#/") -> {
            navigator.push(Route.Carousel(url = path.removePrefix("#"), title = title, isInit = true))
            true
        }

        path.startsWith("/user/") -> {
            navigator.push(Route.FFFList(FFFListType.UserFollow))
            true
        }

        path.startsWith("/dyh/") -> {
            navigator.push(Route.Dyh(id = segment(path, "/dyh/"), title = title))
            true
        }

        // The search screen is addressable both on the website and through the app's own scheme:
        // `coolmarket://com.coolapk.market/search?searchValue=...` or `/search?q=...`.
        // Matched before the generic http branch, which would otherwise send it to the web view.
        path.startsWith("/com.coolapk.market/search") || path.startsWith("/search") -> {
            val keyword = queryValue(path, "searchValue", "q", "keyword")
            if (keyword == null) {
                navigator.push(Route.Search(title = ""))
            } else {
                (context.applicationContext as C001apkApp).searchHistory.add(keyword)
                navigator.push(Route.SearchResult(keyword = keyword, title = keyword))
            }
            true
        }

        url.startsWith(COOLMARKET_SCHEME, ignoreCase = true) && (path.isEmpty() || path == "/") -> true

        externalWebUrl(url) != null -> {
            val webUrl = externalWebUrl(url)!!
            if (openInBrowser) context.openBrowser(webUrl) else navigator.push(Route.Web(webUrl))
            true
        }

        isExternalAppScheme(url) -> {
            context.openBrowser(url.trim())
            true
        }

        else -> {
            context.toast("暂不支持此链接")
            false
        }
    }
}

/** The same dispatcher bound to the current screen, for tap handlers to hold on to. */
@Composable
fun rememberLinkOpener(): (String, String) -> Boolean {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val openInBrowser = LocalApp.current.settings.openInBrowser
    return remember(navigator, context, openInBrowser) {
        { url, title -> openCoolapkLink(context, navigator, url, title, openInBrowser) }
    }
}

/** The in-app path behind a link, whether it is a bare path, a `coolmarket://` URI or a website URL. */
internal fun coolapkPath(url: String): String {
    if (url.startsWith(COOLMARKET_SCHEME, ignoreCase = true)) {
        val body = url.substring(COOLMARKET_SCHEME.length)
        val host = body.substringBefore('/').substringBefore('?').substringBefore('#')
        return if (isCoolapkHost(host)) {
            val rest = body.substring(host.length)
            when {
                rest.isEmpty() -> "/"
                rest.startsWith('/') -> rest
                else -> "/$rest"
            }
        } else {
            "/$body"
        }
    }
    val uri = runCatching { URI(url) }.getOrNull() ?: return url
    val host = uri.host ?: return url
    if (!isCoolapkHost(host)) return url
    val query = uri.rawQuery
    val path = uri.path.orEmpty()
    return if (query.isNullOrEmpty()) path else "$path?$query"
}

internal fun externalWebUrl(raw: String): String? {
    val url = raw.trim()
    return when {
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> url
        url.startsWith("//") -> url.substring(2).takeIf { it.isNotEmpty() }?.let { "https://$it" }
        else -> null
    }
}

internal fun isExternalAppScheme(raw: String): Boolean {
    val url = raw.trim()
    if (url.startsWith("mailto:", ignoreCase = true) || url.startsWith("tel:", ignoreCase = true)) {
        return true
    }
    val scheme = ExternalAppSchemePrefix.find(url)?.groupValues?.get(1)?.lowercase() ?: return false
    return scheme !in BlockedExternalSchemes
}

private fun isCoolapkHost(host: String): Boolean {
    val lower = host.lowercase()
    return lower == "com.coolapk.market" ||
        lower == "coolapk.com" ||
        lower.endsWith(".coolapk.com") ||
        lower == "coolapk1s.com" ||
        lower.endsWith(".coolapk1s.com")
}

private fun segment(path: String, prefix: String): String {
    val raw = path.removePrefix(prefix).substringBefore('?')
    // Paths arrive percent-encoded; a literal '+' is a plus, not a space, in a path segment.
    return runCatching { URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8") }.getOrDefault(raw)
}

/**
 * The first non-empty value among [names] in the query of [path], form-decoded so a `+` is a space
 * as it is in a query string. Returns null when the query carries none of them.
 */
private fun queryValue(path: String, vararg names: String): String? {
    val query = path.substringAfter('?', "")
    if (query.isEmpty()) return null
    for (name in names) {
        val raw = query.split('&')
            .firstOrNull { it.substringBefore('=') == name }
            ?.substringAfter('=', "")
            ?: continue
        val value = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw).trim()
        if (value.isNotEmpty()) return value
    }
    return null
}
