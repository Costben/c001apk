package app.awavenue.c001apk.ui.follow

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awavenue.c001apk.ui.common.rememberCapsuleShape
import kotlin.math.abs
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.NotificationBell
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.feed.FeedColumnTarget
import app.awavenue.c001apk.ui.feed.FeedList
import app.awavenue.c001apk.ui.feed.FeedListViewModel
import app.awavenue.c001apk.ui.feed.ListStatus
import app.awavenue.c001apk.ui.feed.PageLoader
import app.awavenue.c001apk.ui.nav.LocalAppBarBounds
import app.awavenue.c001apk.ui.nav.LocalMainPager
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.search.InPlaceSearchBar
import app.awavenue.c001apk.ui.search.InPlaceSearchPanel
import app.awavenue.c001apk.ui.search.SearchResultTabs
import app.awavenue.c001apk.ui.search.rememberInPlaceSearchState
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlay
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.BindTopAppBarScrollReset
import io.github.suqi8.coui.kmp.basic.COUIScrollBehavior
import io.github.suqi8.coui.kmp.basic.ChipTabData
import io.github.suqi8.coui.kmp.basic.ChipTabDefaults
import io.github.suqi8.coui.kmp.basic.ChipTabGroup
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.ScrollBehavior
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarState
import io.github.suqi8.coui.kmp.basic.scrollToTopOnTap
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.basic.ArrowRight
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.launch

/** The 关注 page's contents, with 全部关注 first as the default stream. */
enum class FollowSelection(val value: Int, val label: String) {
    All(0, "全部关注"),
    Users(1, "用户关注"),
    Topics(2, "话题关注"),
    Products(3, "数码关注"),
    Apps(4, "应用关注"),
    Local(5, "悄悄关注"),
    ;

    companion object {
        fun of(value: Int) = entries.firstOrNull { it.value == value } ?: All
    }
}

private const val FOLLOW_BASE = "/page?url=V9_HOME_TAB_FOLLOW"

private fun followUrl(selection: FollowSelection) = when (selection) {
    FollowSelection.Users -> "$FOLLOW_BASE&type=circle"
    FollowSelection.Topics -> "$FOLLOW_BASE&type=topic"
    FollowSelection.Products -> "$FOLLOW_BASE&type=product"
    FollowSelection.Apps -> "$FOLLOW_BASE&type=apk"
    else -> FOLLOW_BASE
}

/** 悄悄关注 for a signed-in account, 本地关注 for a guest: the same list either way. */
@Composable
internal fun localFollowLabel(): String = if (LocalApp.current.session.isLogin) "悄悄关注" else "本地关注"

/**
 * The main 关注 tab. Account follows and local follows stay apart: a signed-in account picks one of
 * its follow streams or its local list from the title menu; a guest only has the local list.
 */
@Composable
fun FollowScreen(
    outerPadding: PaddingValues,
    returnTop: ReturnTopController,
    barSlot: Int,
    onSearchExpandedChange: (Boolean) -> Unit,
    contentBackdrop: LayerBackdrop? = null,
) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val isLogin = app.session.isLogin
    val selection = FollowSelection.of(app.settings.followSelection)
    var menu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // The bar stays put, so the lists must not hand it any scroll.
    val scrollBehavior = COUIScrollBehavior(state = rememberTopAppBarState(initialHeightOffsetLimit = 0f))
    val ownBackdrop = rememberGlassBackdrop()
    val backdrop = contentBackdrop ?: ownBackdrop
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val density = LocalDensity.current
    val appBarBounds = LocalAppBarBounds.current
    // Search runs in place, the way 首页's does: the 搜索 key stretches into the field, the history
    // drops in under it and a keyword lists its results there instead of pushing a page.
    val search = rememberInPlaceSearchState()
    // An open search covers the whole page, so the floating bar steps out of the way beneath it.
    LaunchedEffect(search.expanded) { onSearchExpandedChange(search.expanded) }
    // 关注 is one of the main tabs and all of them stay composed, so this page has to know when it is
    // the one on screen: a search left open behind another tab would still answer its back presses.
    val mainPager = LocalMainPager.current
    val onScreen by remember(mainPager) {
        derivedStateOf { mainPager == null || mainPager.currentPage == barSlot }
    }
    val materialScrollFraction = remember(search, scrollBehavior, density) {
        {
            // While the panel is open it is the surface behind the bar, so the material steps aside
            // instead of drawing an edge across it.
            AppBarBlurOverlayDefaults.scrollAlpha(
                abs(scrollBehavior.state.contentOffset),
                density,
            ) * (1f - search.searchFade.value)
        }
    }
    val searchActive = search.expanded && !navigator.hasOverlay && onScreen
    LaunchedEffect(onScreen) { if (!onScreen) search.close() }
    BindTopAppBarScrollReset(scrollBehavior, enabled = !search.expanded)
    // Back from the history closes the search. The results and a pushed page are handled after the
    // bar's own handler, which the bar registers later.
    BackHandler(enabled = searchActive) { search.close() }

    Scaffold(
        edgeToEdge = true,
        topBar = {
            AppBarBlurOverlay(
                modifier = Modifier
                    .fillMaxWidth()
                    .scrollToTopOnTap(enabled = !search.expanded)
                    .onGloballyPositioned {
                        appBarBounds.report(barSlot, it.positionInRoot().y + it.size.height.toFloat())
                    },
                containerColor = COUITheme.colorScheme.surface,
                backdrop = backdrop,
                // The ColorOS gradient shape fades to nothing across the whole bar, which leaves the row
                // below the search field sharp and untinted. COUI's own material keeps the bar's body
                // blurred and tints the band under it instead.
                platformRenderer = false,
                scrollFraction = materialScrollFraction,
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(statusBar))
                    Box(Modifier.fillMaxWidth().height(BarHeight)) {
                        InPlaceSearchBar(
                            state = search,
                            backdrop = backdrop,
                            modifier = Modifier.align(Alignment.Center),
                            extraActions = { NotificationBell() },
                        )
                        // The title has no slot to sit in: COUI's bar draws its title from a string
                        // on Android 14+ and drops titleContent, so the menu button is laid over the
                        // row's leading edge. It fades out with the field the way that title does,
                        // and its key stops taking taps once the field is over it.
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 8.dp, end = 16.dp)
                                .graphicsLayer { alpha = 1f - search.searchFade.value },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f)) {
                                if (isLogin) {
                                    val interaction = remember { MutableInteractionSource() }
                                    val pressed by interaction.collectIsPressedAsState()
                                    val pressAlpha by animateFloatAsState(
                                        targetValue = if (pressed) 1f else 0f,
                                        animationSpec = tween(160),
                                        label = "followTitlePress",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable(
                                                interactionSource = interaction,
                                                indication = null,
                                                enabled = !search.expanded,
                                                onClick = { menu = true },
                                            ),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .clip(rememberCapsuleShape())
                                                .background(
                                                    COUITheme.colorScheme.onSurface.copy(
                                                        alpha = 0.08f * pressAlpha,
                                                    ),
                                                )
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                selection.label,
                                                style = COUITheme.textStyles.title3,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            // ColorOS's own chevron (coui_btn_next_normal) turned to
                                            // point down; the extended ExpandMore glyph is a
                                            // fullscreen bracket, not a dropdown arrow.
                                            Icon(
                                                COUIIcons.Basic.ArrowRight,
                                                contentDescription = "切换关注内容",
                                                modifier = Modifier
                                                    .padding(start = 6.dp)
                                                    .size(width = 12.dp, height = 24.dp)
                                                    .rotate(90f),
                                            )
                                        }
                                        // The popup composes in the root Scaffold's overlay, so the
                                        // backdrop has to be published here for its glass and material
                                        // edge. It is anchored to the button, so the menu drops from
                                        // the title rather than from the row above it.
                                        CompositionLocalProvider(LocalBackdrop provides backdrop) {
                                            SelectionMenu(
                                                show = menu,
                                                selected = selection,
                                                onSelect = {
                                                    menu = false
                                                    app.settings.updateFollowSelection(it.value)
                                                },
                                                onDismiss = { menu = false },
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        "本地关注",
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        style = COUITheme.textStyles.title3,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            // The bar has no second row here, so the content types ride on the panel itself: the
            // results start below them and scroll out from under their band.
            val barBottom = innerPadding.calculateTopPadding()
            val contentPadding = PaddingValues(
                top = barBottom,
                bottom = outerPadding.calculateBottomPadding() + 12.dp,
            )
            Box(Modifier.fillMaxSize().glassSource(backdrop)) {
                FollowStreamContent(
                    isLogin = isLogin,
                    selection = selection,
                    returnTop = returnTop,
                    scrollBehavior = scrollBehavior,
                    contentPadding = contentPadding,
                    keyPrefix = "follow",
                    localKeyPrefix = "local-follow",
                )
                InPlaceSearchPanel(
                    state = search,
                    historyTop = barBottom,
                    resultContentPadding = PaddingValues(
                        top = barBottom + CHIP_ROW_GAP + CHIP_ROW_HEIGHT + 12.dp,
                        bottom = outerPadding.calculateBottomPadding() + 12.dp,
                    ),
                    bottomPadding = outerPadding.calculateBottomPadding(),
                    topChromeHeight = CHIP_ROW_GAP + CHIP_ROW_HEIGHT,
                    // The chips have no band of their own: they sit just under the bar and the
                    // results scroll up behind them.
                    topChrome = { rowBackdrop ->
                        SearchResultTabs(
                            modifier = Modifier.padding(top = CHIP_ROW_GAP),
                            tabs = search.tabs,
                            selectedIndex = search.pagerState.currentPage,
                            onSelectedChange = {
                                scope.launch { search.pagerState.animateScrollToPage(it) }
                            },
                            searchType = search.searchType,
                            onSearchType = { search.searchType = it },
                            sortType = search.sortType,
                            onSortType = { search.sortType = it },
                            // The panel records the results into a layer of their own: the row is
                            // drawn above it, so a chip frosts what scrolls behind its row.
                            backdrop = rowBackdrop,
                        )
                    },
                )
            }
        }
    }
}

/**
 * 首页标签栏里的「关注」页面：复用 [app.settings.followSelection] 与未登录本地关注逻辑，
 * 并在已登录时提供顶部分类切换条。
 */
@Composable
fun HomeFollowPage(
    returnTop: ReturnTopController?,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
) {
    val app = LocalApp.current
    val isLogin = app.session.isLogin
    val selection = FollowSelection.of(app.settings.followSelection)
    val selectionBar: (@Composable () -> Unit)? = if (isLogin) {
        {
            FollowSelectionChips(
                selected = selection,
                onSelect = { app.settings.updateFollowSelection(it.value) },
            )
        }
    } else {
        null
    }

    FollowStreamContent(
        isLogin = isLogin,
        selection = selection,
        returnTop = returnTop,
        scrollBehavior = scrollBehavior,
        contentPadding = contentPadding,
        keyPrefix = "home-follow",
        localKeyPrefix = "home-local-follow",
        header = selectionBar,
    )
}

@Composable
private fun FollowStreamContent(
    isLogin: Boolean,
    selection: FollowSelection,
    returnTop: ReturnTopController?,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    keyPrefix: String,
    localKeyPrefix: String,
    header: (@Composable () -> Unit)? = null,
) {
    val app = LocalApp.current
    val showLocal = !isLogin || selection == FollowSelection.Local
    if (showLocal) {
        LocalFollowFeed(
            returnTop = returnTop,
            scrollBehavior = scrollBehavior,
            contentPadding = contentPadding,
            viewModelKeyPrefix = localKeyPrefix,
            header = header,
        )
    } else {
        // Each stream is filtered server-side and personalised, so its cached pages belong to
        // one category of one account; switching starts again from the first page.
        val viewModel = viewModel(key = "$keyPrefix-${selection.name}-${app.session.uid}") {
            FeedListViewModel(
                PageLoader { page, first, last ->
                    app.repository.dataList(followUrl(selection), selection.label, page, first, last)
                },
                app::contentGate,
            )
        }
        Box(Modifier.fillMaxSize()) {
            FeedList(
                viewModel = viewModel,
                scrollBehavior = scrollBehavior,
                returnTop = returnTop,
                contentPadding = contentPadding,
                header = header,
                // A refresh on this page brings the newest follows to the top; return there
                // so they are seen, as the 微博 and B 站 timelines do.
                returnTopOnRefresh = true,
                columnTarget = FeedColumnTarget.Follow,
            )
            // Keep the category chips reachable if the active follow category is empty or errors.
            if (header != null && (viewModel.status == ListStatus.Empty || viewModel.status is ListStatus.Error)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = contentPadding.calculateTopPadding()),
                ) {
                    header()
                }
            }
        }
    }
}

@Composable
private fun FollowSelectionChips(
    selected: FollowSelection,
    onSelect: (FollowSelection) -> Unit,
) {
    val chipTabs = remember { FollowSelection.entries.map { ChipTabData(label = it.label) } }
    val selectedIndex = FollowSelection.entries.indexOf(selected).coerceAtLeast(0)
    ChipTabGroup(
        tabs = chipTabs,
        selectedIndex = selectedIndex,
        onSelectedChange = { index ->
            FollowSelection.entries.getOrNull(index)?.let(onSelect)
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    )
}

@Composable
private fun SelectionMenu(
    show: Boolean,
    selected: FollowSelection,
    onSelect: (FollowSelection) -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayListPopup(
        show = show,
        alignment = PopupPositionProvider.Align.BottomStart,
        onDismissRequest = onDismiss,
    ) {
        ListPopupColumn {
            val entries = FollowSelection.entries
            entries.forEachIndexed { index, item ->
                val group = when (item) {
                    // The aggregate sits above the categories, the way 所有项目 does in Photos.
                    FollowSelection.All -> "all"
                    // Local follows are not server-side follows; keep them in their own group.
                    FollowSelection.Local -> "local"
                    else -> "categories"
                }
                DropdownImpl(
                    item = DropdownItem(text = item.label),
                    optionSize = entries.size,
                    isSelected = item == selected,
                    index = index,
                    groupKey = group,
                    onSelectedIndexChange = { onSelect(item) },
                )
            }
        }
    }
}

private val BarHeight = 56.dp

/** How far under the bar's own row the chips sit: close enough to read as part of it. */
private val CHIP_ROW_GAP = 8.dp

/** The chips' own height. The results start under it, not under a painted band. */
private val CHIP_ROW_HEIGHT = ChipTabDefaults.Height
