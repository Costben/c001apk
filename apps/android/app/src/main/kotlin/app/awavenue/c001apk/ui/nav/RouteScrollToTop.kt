package app.awavenue.c001apk.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import io.github.suqi8.coui.kmp.basic.LocalScrollToTopController
import io.github.suqi8.coui.kmp.basic.RegisterScrollToTop
import io.github.suqi8.coui.kmp.basic.rememberScrollToTopController

/**
 * A route keeps its controller for its entire lifetime, including while covered or exiting.
 * Swapping COUI's static composition local here would recompose every retained tab and list
 * on the first frame of push/pop. Only the active route forwards status-bar taps from the root.
 * App-bar taps, header resets and modal blockers stay local to the same route.
 */
@Composable
internal fun RouteScrollToTop(active: Boolean, content: @Composable () -> Unit) {
    val controller = rememberScrollToTopController()
    RegisterScrollToTop(enabled = active) { controller.triggerScrollToTop() }
    CompositionLocalProvider(LocalScrollToTopController provides controller, content = content)
}
