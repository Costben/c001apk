package app.awavenue.c001apk.ui.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.common.TopBarIconButton
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.layout.LocalDualPaneBottomBarClearance
import app.awavenue.c001apk.ui.nav.LocalAppBarBounds
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.rememberPageListState
import app.awavenue.c001apk.ui.nav.rememberPageScrollBehavior
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.COUISemanticIconTint
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import java.util.Locale

/** Grouped preference card using COUI 17 group corner radius and weight. */
@Composable
internal fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 6.dp),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(0.dp),
        weight = CardDefaults.GroupWeight,
        content = content,
    )
}

/** The start icon every preference row on the settings pages shares. */
@Composable
internal fun PreferenceStartIcon(
    icon: ImageVector,
    tint: Color = COUITheme.colorScheme.onBackground,
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = tint,
    )
}

/** Dual-tone hub icon tinted with ColorOS 17 semantic day/night colors. */
@Composable
internal fun SettingsSemanticIcon(
    icon: ImageVector,
    semanticTint: COUISemanticIconTint,
) {
    val isDark = COUITheme.colorScheme.background.luminance() < 0.5f
    PreferenceStartIcon(icon = icon, tint = semanticTint.resolve(isDark))
}

/** True when a settings category screen is embedded inside the wide-screen right detail pane. */
internal val LocalSettingsEmbeddedPane = staticCompositionLocalOf { false }

/** Bottom inset propagated from the outer scaffold (e.g. floating bottom bar) to embedded panes. */
internal val LocalSettingsEmbeddedBottomPadding = staticCompositionLocalOf { 0.dp }

/**
 * A settings page with the shared pinned top bar and remembered scroll position.
 *
 * Each page passes its own [scrollKey] so leaving and reopening it restores that page's scroll
 * offset instead of resetting to the top.
 */
@Composable
internal fun SettingsSubPage(
    title: String,
    scrollKey: String,
    outerPadding: PaddingValues = PaddingValues(0.dp),
    contentBackdrop: LayerBackdrop? = null,
    showBackButton: Boolean = true,
    returnTop: ReturnTopController? = null,
    barSlot: Int? = null,
    userScrollEnabled: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val embedded = LocalSettingsEmbeddedPane.current
    val effectiveShowBack = showBackButton && !embedded
    val navigator = LocalNavigator.current
    val scrollBehavior = rememberPageScrollBehavior(scrollKey)
    val ownBackdrop = rememberGlassBackdrop()
    val backdrop = contentBackdrop ?: ownBackdrop
    val appBarBounds = LocalAppBarBounds.current

    Scaffold(
        edgeToEdge = true,
        bottomBar = {
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                bottomBar()
            }
        },
        topBar = {
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                SmallTopAppBar(
                    title = title,
                    modifier = if (barSlot != null) {
                        Modifier.onGloballyPositioned {
                            appBarBounds.report(barSlot, it.positionInRoot().y + it.size.height.toFloat())
                        }
                    } else {
                        Modifier
                    },
                    gradientGlass = true,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = if (effectiveShowBack) {
                        {
                            TopBarIconButton(onClick = rememberHapticClick { navigator.pop() }) {
                                Icon(COUIIcons.ChevronBackward, contentDescription = "返回")
                            }
                        }
                    } else {
                        {}
                    },
                    actions = actions,
                )
            }
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            val listState = rememberPageListState(scrollKey)
            BindScrollToTop(listState)
            if (returnTop != null) {
                LaunchedEffect(listState, returnTop) {
                    returnTop.events.collect {
                        if (listState.firstVisibleItemIndex > 20) listState.scrollToItem(20)
                        listState.animateScrollToItem(0)
                    }
                }
            }
            val bottomPadding = maxOf(
                innerPadding.calculateBottomPadding(),
                outerPadding.calculateBottomPadding(),
                LocalSettingsEmbeddedBottomPadding.current,
                LocalDualPaneBottomBarClearance.current,
            )
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .glassSource(backdrop)
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                userScrollEnabled = userScrollEnabled,
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = bottomPadding + 12.dp,
                ),
                content = content,
            )
        }
    }
}

/** Byte size the way the Flutter client prints it. */
internal fun formatSize(value: Long): String {
    val units = listOf("B", "K", "M", "G")
    var size = value.toDouble()
    var index = 0
    while (size > 1024 && index < units.size - 1) {
        index++
        size /= 1024
    }
    return String.format(Locale.US, "%.2f%s", size, units[index])
}
