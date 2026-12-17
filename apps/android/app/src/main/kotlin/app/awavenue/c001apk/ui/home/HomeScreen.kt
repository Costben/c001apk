package app.awavenue.c001apk.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import app.awavenue.c001apk.ui.common.longPressAnywhere
import app.awavenue.c001apk.ui.search.InPlaceSearchBar
import app.awavenue.c001apk.ui.search.InPlaceSearchPanel
import app.awavenue.c001apk.ui.search.SearchResultTabs
import app.awavenue.c001apk.ui.search.rememberInPlaceSearchState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awavenue.c001apk.data.CoolapkRepository
import app.awavenue.c001apk.data.resolveStartupHomeTabIndex
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.app.AppListPage
import app.awavenue.c001apk.ui.follow.HomeFollowPage
import app.awavenue.c001apk.ui.common.BindTopRowScrollReset
import app.awavenue.c001apk.ui.common.NetworkImage
import app.awavenue.c001apk.ui.common.NotificationBell
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.rememberTopRowScrollBehavior
import app.awavenue.c001apk.ui.common.resetTopRowScroll
import app.awavenue.c001apk.ui.feed.FeedList
import app.awavenue.c001apk.ui.feed.FeedListViewModel
import app.awavenue.c001apk.ui.feed.PageLoader
import app.awavenue.c001apk.ui.nav.LocalAppBarBounds
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.theme.CappedChromeFontDensity
import app.awavenue.c001apk.ui.theme.ChromeDensity
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlay
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.LocalToolbarBackdropBlurFraction
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.ScrollToTopPage
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBar
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.rememberAppBarVeiledBackdrop
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarState
import io.github.suqi8.coui.kmp.basic.scrollToTopOnTap
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.isBlurEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** The home tabs; 关注 is also available on its own bottom bar tab. */
enum class HomeTab(val label: String) {
    Follow("关注"),
    App("应用"),
    Feed("动态"),
    Hot("热门"),
    Topic("话题"),
    Product("数码"),
    CoolPic("酷图"),
    ;

    /**
     * The tabs whose body is a plain feed. 关注, 应用, 话题 and 数码 own their own layout, so
     * they have no loader here.
     */
    fun loader(repository: CoolapkRepository): PageLoader? = when (this) {
        Feed -> PageLoader { page, first, last -> repository.homeFeed(page, first, last) }
        Hot -> PageLoader { page, first, last ->
            repository.dataList("/page?url=V9_HOME_TAB_RANKING", "热榜", page, first, last)
        }

        CoolPic -> PageLoader { page, first, last ->
            repository.dataList("/page?url=V11_FIND_COOLPIC", "酷图", page, first, last)
        }

        Follow, App, Topic, Product -> null
    }
}

private val TAB_ROW_VERTICAL_PADDING = 6.dp
private val TOP_BAR_ROW_HEIGHT = 52.dp
/** How far a top-row key's halo reaches past the row; the row's clip leaves this much room. */
private val TOP_ROW_HALO = 16.dp

/**
 * The header cards the 首页内容 switches own: the banner, the channel shortcuts, and the rows of
 * recommended topics and 数码 entries. Everything else in the stream always shows.
 */
private fun homeHeaderVisible(item: Entity, carousel: Boolean, channels: Boolean, topics: Boolean): Boolean =
    when (item.entityTemplate) {
        "imageCarouselCard_1" -> carousel
        "iconLinkGridCard" -> channels
        "iconMiniScrollCard", "iconMiniGridCard" -> topics
        else -> true
    }

/**
 * The bar material's alpha when the top row is fully expanded. The material stays on at rest so the
 * bar reads as a translucent surface rather than as icons sitting directly on the list.
 */
private const val MATERIAL_MIN_ALPHA = 0.55f

/**
 * Reports a mostly-vertical drag before the page's list sees it, so the pager can stand down for
 * that gesture. It only observes — nothing is consumed, so the list still scrolls. A diagonal drag
 * counts as vertical once its vertical component is within a quarter of the horizontal one, which
 * is what makes "I swiped up" mean up instead of the pager taking the gesture sideways.
 */
private fun Modifier.verticalDragWins(onVerticalDrag: (Boolean) -> Unit): Modifier = pointerInput(onVerticalDrag) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var vertical: Boolean? = null
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            if (vertical == null) {
                val dx = abs(change.position.x - down.position.x)
                val dy = abs(change.position.y - down.position.y)
                if (dx > viewConfiguration.touchSlop || dy > viewConfiguration.touchSlop) {
                    vertical = dy * 1.25f >= dx
                    if (vertical == true) onVerticalDrag(true)
                }
            }
        }
        if (vertical == true) onVerticalDrag(false)
    }
}

@Composable
fun HomeScreen(
    outerPadding: PaddingValues,
    pagerState: PagerState,
    returnTop: ReturnTopController,
    barSlot: Int,
    onSearchExpandedChange: (Boolean) -> Unit,
    contentBackdrop: LayerBackdrop? = null,
) {
    val app = LocalApp.current
    val settings = app.settings
    val navigator = LocalNavigator.current
    // Visible tabs in user-configured order; falls back to all ordered tabs if all hidden.
    val tabs = settings.orderedHomeTabs()
    // Flipping a 首页内容 switch redraws the stream at once: the fetched page keeps its cards, only
    // the draw filter changes, so turning one back on needs no refresh. Only 动态 has these headers.
    val homeHeaderFilter: (Entity) -> Boolean = remember(
        settings.showHomeCarousel,
        settings.showHomeChannels,
        settings.showHomeTopics,
    ) {
        val carousel = settings.showHomeCarousel
        val channels = settings.showHomeChannels
        val topics = settings.showHomeTopics
        { item: Entity -> homeHeaderVisible(item, carousel, channels, topics) }
    }
    val selectedTabIndex = pagerState.currentPage.coerceIn(0, tabs.lastIndex)
    var showTabEditor by remember { mutableStateOf(false) }
    val openTabEditor = rememberHapticClick { showTabEditor = true }
    // The top bar mirrors the official home header: own avatar, search, notifications.
    val openProfile = rememberHapticClick {
        if (app.session.isLogin) {
            navigator.push(Route.User(app.session.uid))
        } else {
            navigator.push(Route.Login)
        }
    }
    // Search runs in place: the bar's round search key stretches into the field, the history fades
    // in under it, and a submitted keyword lists its results right there instead of pushing a page.
    val search = rememberInPlaceSearchState()
    // An open search covers the whole page, so the floating bar steps out of the way beneath it.
    LaunchedEffect(search.expanded) { onSearchExpandedChange(search.expanded) }
    val searchExpanded = search.expanded
    val searchFade = search.searchFade
    val resultsFade = search.resultsFade
    val resultScrollState = search.scrollState
    // True while the search is open and no pushed page covers it. The bar itself stays expanded
    // under a page, so that only decides which back steps may run.
    val searchActive = searchExpanded && !navigator.hasOverlay
    // Back from the history closes the search. Back from the results is handled after the bar.
    BackHandler(enabled = searchActive) { search.close() }
    // Switching to 关注 / 我的 leaves the search behind instead of reopening it on the way back.
    val onOtherMainTab = navigator.mainBackAvailable
    LaunchedEffect(onOtherMainTab) { if (onOtherMainTab) search.close() }
    val scope = rememberCoroutineScope()
    // Only the top row collapses. The limit is exactly its height, so the tab row stays pinned
    // under the status bar once the header has scrolled away.
    val singleRowTopBar = settings.singleRowHomeTopBar
    val topRowHeightPx = with(LocalDensity.current) { TOP_BAR_ROW_HEIGHT.toPx() }
    // How far the list has actually moved below its top. The top row's own collapse is not part of
    // it: pulling the row back down moves nothing in the list, so the material must not fade there.
    val scrolledPx = remember { mutableFloatStateOf(0f) }
    val scrollBehavior = rememberTopRowScrollBehavior(
        rememberTopAppBarState(initialHeightOffsetLimit = if (singleRowTopBar) 0f else -topRowHeightPx),
        scrolledPx,
    )
    SideEffect {
        // The saved state keeps the limit it was created with, so a density or layout-mode change
        // has to reapply it; single-row mode pins the bar instead of collapsing its only row.
        scrollBehavior.state.heightOffsetLimit = if (singleRowTopBar) 0f else -topRowHeightPx
        if (singleRowTopBar && scrollBehavior.state.heightOffset != 0f) {
            scrollBehavior.state.heightOffset = 0f
        }
    }
    BindTopRowScrollReset(scrollBehavior, scrolledPx, enabled = !searchExpanded)
    LaunchedEffect(returnTop, scrollBehavior, scrolledPx) {
        returnTop.events.collect {
            resetTopRowScroll(scrollBehavior, scrolledPx)
        }
    }
    // Collapse state is read from [collapseFraction] inside layout, draw and the material, never
    // during composition: a scroll frame must move the row without recomposing the pager.
    val collapseFraction: () -> Float = remember(scrollBehavior, topRowHeightPx, singleRowTopBar) {
        {
            if (!singleRowTopBar && topRowHeightPx > 0f) {
                (-scrollBehavior.state.heightOffset).coerceIn(0f, topRowHeightPx) / topRowHeightPx
            } else {
                0f
            }
        }
    }
    // A mostly-vertical drag belongs to the list, even when it starts diagonally; see
    // [verticalDragWins]. The pager is switched off for the rest of such a gesture.
    var pagerScrollEnabled by remember { mutableStateOf(true) }

    // Keep track of the currently viewed tab so reordering keeps the reader on the same tab
    // instead of overwriting settings.homeTab (which now stores the chosen startup home tab).
    var activeTab by remember { mutableStateOf(tabs.getOrNull(pagerState.currentPage)) }
    var pendingJumpToHomeTab by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState, tabs) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val tab = tabs.getOrNull(page)
            // A page the filtered list no longer has: bounce back to the last visible tab.
            if (tab == null) {
                pagerState.scrollToPage(tabs.lastIndex)
            } else {
                activeTab = tab
            }
        }
    }

    LaunchedEffect(tabs, settings.homeTab) {
        val target = if (pendingJumpToHomeTab) {
            pendingJumpToHomeTab = false
            resolveStartupHomeTabIndex(tabs, settings.homeTab)
        } else {
            activeTab?.let { cur -> tabs.indexOf(cur).takeIf { it >= 0 } }
                ?: resolveStartupHomeTabIndex(tabs, settings.homeTab)
        }
        if (pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
        activeTab = tabs.getOrNull(target)
    }

    val ownBackdrop = rememberGlassBackdrop()
    val backdrop = contentBackdrop ?: ownBackdrop
    val density = LocalDensity.current
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // Same profile as the Settings homepage's scroll-driven overlay: the blur is at full strength
    // at the bar's top edge and fades to clear over the bar plus the native extra band below it.
    val barHeightDp = statusBar + TOP_BAR_ROW_HEIGHT +
        TabRowDefaults.TabRowWithContourHeight + TAB_ROW_VERTICAL_PADDING * 2
    val materialExtra = AppBarBlurOverlayDefaults.ExtraHeight
    // Where the bar ends, so a return can scroll the list enough to bring the row below it.
    val appBarBounds = LocalAppBarBounds.current
    // The material never goes fully dark: at rest the bar keeps a translucent floor so the top row
    // and the tab capsule still sit on a blurred layer instead of directly on the list. Strength
    // follows the distance the list has scrolled, not the row's collapse: pulling the row back down
    // changes no content position, and tying the material to it would visibly thin the blur exactly
    // when the row reappears. The draw-phase read keeps the shader composed across the gesture.
    // The segments only fade once the field has fully taken over.
    val segmentsGone by remember(searchFade) { derivedStateOf { searchFade.value >= 1f } }
    val resultsShown = search.resultsShown
    val materialScrollFraction = remember(scrolledPx, density, searchFade, resultsFade, resultScrollState) {
        {
            val ramp = AppBarBlurOverlayDefaults.scrollAlpha(scrolledPx.floatValue, density)
            val resultRamp = AppBarBlurOverlayDefaults.scrollAlpha(abs(resultScrollState.contentOffset), density)
            // The history panel shares the bar's surface colour, so the material clears while it
            // is open: no bar edge is left drawn across the panel. The results scroll under the
            // bar like the stream does, so the material returns with them.
            (MATERIAL_MIN_ALPHA + (1f - MATERIAL_MIN_ALPHA) * ramp) * (1f - searchFade.value) +
                (MATERIAL_MIN_ALPHA + (1f - MATERIAL_MIN_ALPHA) * resultRamp) * resultsFade.value
        }
    }

    Scaffold(
        edgeToEdge = true,
        topBar = {
            val barContainerColor = COUITheme.colorScheme.surface
            val barMaterialBackdrop = rememberAppBarVeiledBackdrop(
                scrollFraction = materialScrollFraction,
                containerColor = barContainerColor,
                backdrop = backdrop,
            )
            val blurEnabled = isBlurEnabled()
            val activeExtra = if (resultsShown) {
                TwoRowTopAppBarDefaults.ExtraHeight
            } else {
                materialExtra
            }
            val activeExtraPx = if (blurEnabled) with(density) { activeExtra.roundToPx() } else 0
            val activeFraction = remember(blurEnabled, materialScrollFraction) {
                if (blurEnabled) materialScrollFraction else { { 0f } }
            }
            // The veil decorator paints the bar's translucent surface ramp inside each sibling
            // control's own blur pass, avoiding a full-width offscreen material layer and double blur.
            Layout(
                modifier = Modifier
                    .fillMaxWidth()
                    // Keep the second-row slot transparent to taps while search history sits under it;
                    // leaving scrollToTopOnTap active consumes taps before they reach the clear button.
                    .scrollToTopOnTap(enabled = !searchExpanded || resultsShown)
                    .onGloballyPositioned {
                        appBarBounds.report(barSlot, it.positionInRoot().y + it.size.height)
                    },
                content = {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (resultsShown) {
                            TwoRowTopAppBar(
                                modifier = Modifier.fillMaxWidth(),
                                secondRow = { Spacer(Modifier.fillMaxWidth().height(35.dp)) },
                                firstRowHeight = TOP_BAR_ROW_HEIGHT,
                                secondRowHeight = 35.dp,
                                containerColor = barContainerColor,
                                backdrop = backdrop,
                                scrollFraction = materialScrollFraction,
                            ) {
                                Spacer(Modifier.fillMaxWidth().height(TOP_BAR_ROW_HEIGHT))
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (blurEnabled) Modifier.padding(bottom = materialExtra) else Modifier),
                            ) {
                                AppBarBlurOverlay(
                                    modifier = Modifier.fillMaxSize(),
                                    containerColor = barContainerColor,
                                    backdrop = backdrop,
                                    extraHeight = materialExtra,
                                    scrollFraction = materialScrollFraction,
                                ) {
                                    Spacer(Modifier.fillMaxSize())
                                }
                            }
                        }
                    }
                    CompositionLocalProvider(LocalToolbarBackdropBlurFraction provides activeFraction) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Spacer(modifier = Modifier.height(statusBar))
                            // The row keeps its full height and slides out of a box that shrinks with the
                            // scroll, so the tab row rises into its place instead of leaving a gap behind.
                            // The height is resolved in the measure phase and the clip in the draw phase,
                            // both from [collapseFraction], so scrolling never recomposes the bar.
                            // A circular button's halo reaches 15.5dp past its 40dp circle, while the row only
                            // leaves 6dp above and below. The clip therefore keeps a halo-wide margin on every
                            // side: at rest it cuts nothing, and while the row slides out the glow under the
                            // buttons stays drawn instead of switching off at the first pixel of collapse.
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .layout { measurable, constraints ->
                                        val full = TOP_BAR_ROW_HEIGHT.roundToPx()
                                        val placeable = measurable.measure(
                                            constraints.copy(minHeight = full, maxHeight = full),
                                        )
                                        val visible = (full * (1f - collapseFraction())).roundToInt()
                                            .coerceIn(0, full)
                                        layout(placeable.width, visible) { placeable.placeRelative(0, 0) }
                                    }
                                    .drawWithContent {
                                        if (collapseFraction() < 1f || searchFade.value > 0f) {
                                            val halo = TOP_ROW_HALO.toPx()
                                            clipRect(-halo, -halo, size.width + halo, size.height + halo) {
                                                this@drawWithContent.drawContent()
                                            }
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(TOP_BAR_ROW_HEIGHT)
                                        .graphicsLayer {
                                            translationY = -topRowHeightPx * collapseFraction()
                                            alpha = 1f - collapseFraction()
                                            // The avatar and buttons barely overlap, so the fade is applied
                                            // to each draw instead of an offscreen copy of the whole row.
                                            compositingStrategy = CompositingStrategy.ModulateAlpha
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(Modifier.fillMaxWidth()) {
                                        if (singleRowTopBar) {
                                            // Lock the resting width while search expands so collapsing the
                                            // right-hand action buttons never stretches the fading capsule.
                                            var restingTabsWidthPx by remember { mutableIntStateOf(0) }
                                            InPlaceSearchBar(
                                                state = search,
                                                backdrop = barMaterialBackdrop ?: backdrop,
                                                extraActions = { NotificationBell() },
                                                titleContent = {
                                                    val barDensity = LocalDensity.current
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(44.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        NetworkImage(
                                                            app.session.userAvatar,
                                                            Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShape)
                                                                .clickable(enabled = !searchExpanded, onClick = openProfile),
                                                            contentDescription = "我的",
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Box(
                                                            modifier = (
                                                                if (searchExpanded && restingTabsWidthPx > 0) {
                                                                    Modifier
                                                                        .widthIn(max = with(barDensity) { restingTabsWidthPx.toDp() })
                                                                        .fillMaxWidth()
                                                                } else {
                                                                    Modifier
                                                                        .weight(1f)
                                                                        .onSizeChanged { restingTabsWidthPx = it.width }
                                                                }
                                                                ).then(
                                                                if (!searchExpanded) Modifier.longPressAnywhere(openTabEditor) else Modifier,
                                                            ),
                                                            contentAlignment = Alignment.CenterStart,
                                                        ) {
                                                            if (!segmentsGone) {
                                                                HomeTabSegmentBar(
                                                                    tabs = tabs,
                                                                    selectedTabIndex = selectedTabIndex,
                                                                    onTabSelected = {
                                                                        if (it == selectedTabIndex) returnTop.requestReturn()
                                                                        scope.launch { pagerState.animateScrollToPage(it) }
                                                                    },
                                                                    backdrop = barMaterialBackdrop ?: backdrop,
                                                                )
                                                            }
                                                        }
                                                        Spacer(Modifier.width(6.dp))
                                                    }
                                                },
                                            )
                                        } else {
                                            // COUI's toolbar search: the round key stretches left into the field
                                            // and splits off the 取消 capsule, all inside this row. Transparent
                                            // gradient = embedded, so it rides on the material drawn above.
                                            InPlaceSearchBar(
                                                state = search,
                                                backdrop = barMaterialBackdrop ?: backdrop,
                                                extraActions = { NotificationBell() },
                                            )
                                            // The library's Android 14+ bar draws its title from a string and
                                            // drops titleContent, so the avatar is laid over the empty title slot
                                            // instead — and leaves with the field the way that title does.
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = !searchExpanded,
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .padding(start = 16.dp),
                                                enter = fadeIn(tween(120)),
                                                exit = fadeOut(tween(120)),
                                            ) {
                                                ChromeDensity {
                                                    NetworkImage(
                                                        app.session.userAvatar,
                                                        Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape)
                                                            .clickable(onClick = openProfile),
                                                        contentDescription = "我的",
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (!singleRowTopBar || resultsShown) {
                            // The segments only fade while the search is open; their slot keeps its height,
                            // so the bar and the pages under it stay exactly where they were. Once faded
                            // they leave composition, and taps in the slot reach the history underneath.
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(TabRowDefaults.TabRowWithContourHeight + TAB_ROW_VERTICAL_PADDING * 2),
                            ) {
                            if (!singleRowTopBar && !segmentsGone) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { alpha = 1f - searchFade.value }
                                    // The capsule shares the top row's 16dp margins, so its edges line up
                                    // with the avatar's left edge and the bell's right edge.
                                    .padding(horizontal = 16.dp)
                                    // Long-press anywhere on the bar, including the tabs themselves,
                                    // opens the editor; taps and drags still reach the tab row below.
                                    .longPressAnywhere(openTabEditor),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // ColorOS 17's segment control (COUISegmentButtonLayout) paints an opaque
                                // capsule: the container hides the cards behind it instead of letting the
                                // app bar material show through, with no glass or rim on top.
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = TAB_ROW_VERTICAL_PADDING)
                                        .height(TabRowDefaults.TabRowWithContourHeight),
                                ) {
                                    HomeTabSegmentBar(
                                        tabs = tabs,
                                        selectedTabIndex = selectedTabIndex,
                                        onTabSelected = {
                                            if (it == selectedTabIndex) returnTop.requestReturn()
                                            scope.launch { pagerState.animateScrollToPage(it) }
                                        },
                                        backdrop = barMaterialBackdrop ?: backdrop,
                                    )
                                }
                            }
                            }
                            // While results show, the slot carries their content types instead: COUI's
                            // chip tabs, led by the round grid chip that opens the type / filter menu.
                            if (resultsShown) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = resultsFade.value },
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    SearchResultTabs(
                                        tabs = search.tabs,
                                        selectedIndex = search.pagerState.currentPage,
                                        onSelectedChange = {
                                            scope.launch { search.pagerState.animateScrollToPage(it) }
                                        },
                                        searchType = search.searchType,
                                        onSearchType = { search.searchType = it },
                                        sortType = search.sortType,
                                        onSortType = { search.sortType = it },
                                        backdrop = barMaterialBackdrop ?: backdrop,
                                    )
                                }
                            }
                            }
                            }
                        }
                    }
                },
            ) { measurables, constraints ->
                val rows = measurables[1].measure(constraints.copy(minHeight = 0))
                val material = measurables[0].measure(
                    Constraints.fixed(
                        width = rows.width,
                        height = rows.height + activeExtraPx,
                    ),
                )
                layout(rows.width, rows.height) {
                    material.placeRelative(0, 0)
                    rows.placeRelative(0, 0)
                }
            }
        },
    ) { innerPadding ->
        // Scaffold writes the bar's height into [innerPadding] while it measures, so the pages must
        // read it in their own measure to land in the same frame as the bar. Reading the top
        // padding here, in composition, would hand them last frame's height and recompose every
        // page on each scroll frame, so the object delegates and is read lazily.
        val pageContentPadding = remember(innerPadding, outerPadding) {
            object : PaddingValues {
                override fun calculateLeftPadding(layoutDirection: LayoutDirection) = 0.dp
                override fun calculateTopPadding() = innerPadding.calculateTopPadding()
                override fun calculateRightPadding(layoutDirection: LayoutDirection) = 0.dp
                override fun calculateBottomPadding() = outerPadding.calculateBottomPadding() + 12.dp
            }
        }
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            // The search panel sits in the same glass layer as the pages, so the bar blurs whichever
            // of them is showing.
            Box(Modifier.fillMaxSize().glassSource(backdrop)) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalDragWins { vertical -> pagerScrollEnabled = !vertical },
                userScrollEnabled = pagerScrollEnabled,
                beyondViewportPageCount = 1,
                key = { page -> tabs.getOrNull(page)?.name ?: "tail-$page" },
            ) { page ->
                // MainScreen's pager keeps the full tab count; pages past the filtered end show the
                // last visible tab until the settle effect bounces them back.
                val tab = tabs.getOrNull(page) ?: tabs.last()
                val returnTopHere = returnTop.takeIf { page == pagerState.currentPage }
                ScrollToTopPage(active = page == pagerState.settledPage) {
                    when (tab) {
                        HomeTab.Follow -> HomeFollowPage(
                            returnTop = returnTopHere,
                            scrollBehavior = scrollBehavior,
                            contentPadding = pageContentPadding,
                        )
                        HomeTab.App -> AppListPage(
                            returnTop = returnTopHere,
                            contentPadding = pageContentPadding,
                            scrollBehavior = scrollBehavior,
                        )
                        HomeTab.Topic -> HomeTopicPage(
                            HomeTopicTab.Topic,
                            scrollBehavior,
                            pageContentPadding,
                            returnTop = returnTopHere,
                        )
                        HomeTab.Product -> HomeTopicPage(
                            HomeTopicTab.Product,
                            scrollBehavior,
                            pageContentPadding,
                            returnTop = returnTopHere,
                        )
                        else -> {
                            // Every stream is personalised, so its cached page is only valid for one account.
                            val key = "home-${tab.name}-${app.session.uid}"
                            val loader = tab.loader(app.repository)
                            val viewModel = viewModel(key = key) { FeedListViewModel(loader!!, app::contentGate) }
                            FeedList(
                                viewModel = viewModel,
                                scrollBehavior = scrollBehavior,
                                returnTop = returnTopHere,
                                contentPadding = pageContentPadding,
                                itemFilter = if (tab == HomeTab.Feed) homeHeaderFilter else null,
                            )
                        }
                    }
                }
            }
            // The history drops in under the expanded field and covers the stream, the way the search
            // page used to; picking a keyword opens its results on top.
            InPlaceSearchPanel(
                state = search,
                // Straight under the search field: the segment slot above is empty while searching,
                // and the bar's material is cleared.
                historyTop = statusBar + TOP_BAR_ROW_HEIGHT,
                resultContentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = outerPadding.calculateBottomPadding() + 12.dp,
                ),
                bottomPadding = outerPadding.calculateBottomPadding(),
            )
            }
        }
    }

    if (showTabEditor) {
        HomeTabEditorDialog(
            order = settings.homeTabOrder,
            hidden = settings.hiddenHomeTabs,
            defaultHomeTab = settings.homeTab,
            onConfirm = { newOrder, newHidden, newDefault ->
                if (newDefault != settings.homeTab) pendingJumpToHomeTab = true
                settings.updateHomeTabOrder(newOrder)
                settings.updateHiddenHomeTabs(newHidden)
                settings.updateHomeTab(newDefault)
                showTabEditor = false
            },
            onDismiss = { showTabEditor = false },
        )
    }
}

@Composable
private fun HomeTabSegmentBar(
    tabs: List<HomeTab>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    backdrop: Backdrop?,
) {
    // Keep minWidth/padding compact so multi-tab labels fit or scroll cleanly inside the capsule.
    CappedChromeFontDensity {
        TabRowWithContour(
            tabs = tabs.map { it.label },
            selectedTabIndex = selectedTabIndex,
            onTabSelected = onTabSelected,
            modifier = Modifier.fillMaxWidth(),
            minWidth = 44.dp,
            segmentPadding = 8.dp,
            backdrop = backdrop,
        )
    }
}
