package app.awavenue.c001apk.ui.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.app.AppFilterBall
import app.awavenue.c001apk.ui.app.AppFilterSearchPanel
import app.awavenue.c001apk.ui.app.AppFilterState
import app.awavenue.c001apk.ui.app.InstalledAppUpdateState
import app.awavenue.c001apk.ui.app.LocalAppFilter
import app.awavenue.c001apk.ui.common.AppIcons
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.feed.reply.ReplyComposerSheet
import app.awavenue.c001apk.ui.feed.reply.ReplyTarget
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.home.HomeScreen
import app.awavenue.c001apk.ui.home.HomeTab
import app.awavenue.c001apk.ui.follow.FollowScreen
import app.awavenue.c001apk.ui.message.MessageScreen
import app.awavenue.c001apk.ui.nav.LocalAppBarBounds
import app.awavenue.c001apk.ui.nav.LocalMainPager
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.settings.AutomaticUpdateCheck
import app.awavenue.c001apk.ui.theme.rememberChromeDensity
import io.github.suqi8.coui.kmp.basic.BottomFloatingAccessoryNavigationBar
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarDefaults
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarItem
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.LocalPlatformBottomBarMaterialEnabled
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.ScrollToTopBlocker
import io.github.suqi8.coui.kmp.basic.ScrollToTopPage
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Update
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Tapping a bottom tab fades the page out, jumps, and fades the new page in. */
private const val TabFadeOutMillis = 60
private const val TabFadeInMillis = 100

/** The accessory ball swaps its mark by shrinking the old one, then growing the new one. */
private const val AccessoryShrinkMillis = 90
private const val AccessoryGrowMillis = 170
private const val AccessoryFadeMillis = 70

/** How long the floating bar takes to leave the window under an open search page. */
private const val SearchBarSlideMillis = 180

private enum class MainTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Home("主页", AppIcons.HomeOutlined, AppIcons.HomeFilled),
    Follow("关注", AppIcons.FollowOutlined, AppIcons.FollowFilled),
    Mine("我的", AppIcons.PersonOutlined, AppIcons.PersonFilled),
}

/**
 * The main screen. Switching account rebuilds it from scratch, the way the Flutter client unmounts
 * its pages: routes opened under the previous account close, and every list on the tabs is read
 * again for the new one.
 */
@Composable
fun MainScreen(coveredByOverlay: Boolean = false) {
    val navigator = LocalNavigator.current
    val session = LocalApp.current.session
    var shown by remember { mutableIntStateOf(session.generation) }
    // The bottom tab outlives a switch, so adding an account from 我的 comes back to 我的.
    var tab by rememberSaveable { mutableIntStateOf(MainTab.Home.ordinal) }
    if (shown != session.generation) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { InfiniteProgressIndicator() }
        LaunchedEffect(session.generation) {
            // One frame without the old pages, so they are gone before the next account's are built.
            withFrameNanos { }
            navigator.popToMain()
            shown = session.generation
        }
        return
    }
    key(shown) {
        // The tabs' ViewModels belong to one account: each generation gets its own store, and the
        // previous one is cleared once its pages have left.
        val owner = remember {
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        }
        DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            MainContent(
                initialTab = tab,
                onTabChange = { tab = it },
                coveredByOverlay = coveredByOverlay,
            )
        }
    }
}

@Composable
private fun MainContent(
    initialTab: Int,
    onTabChange: (Int) -> Unit,
    coveredByOverlay: Boolean,
) {
    // A pager without swipe keeps every tab composed, so lists hold their position and data.
    val pagerState = rememberPagerState(initialPage = initialTab) { MainTab.entries.size }
    LaunchedEffect(pagerState.currentPage) { onTabChange(pagerState.currentPage) }
    // The bar height changes as the home row collapses; the current tab's is the one a return uses.
    val appBarBounds = LocalAppBarBounds.current
    LaunchedEffect(pagerState.currentPage) { appBarBounds.currentTab = pagerState.currentPage }
    val scope = rememberCoroutineScope()
    // The pager itself keeps every tab composed; only its layer fades, so lists keep their state.
    val fade = remember { Animatable(1f) }
    val switchJob = remember { mutableStateOf<Job?>(null) }
    val navigator = LocalNavigator.current
    // A wide window shows the detail beside the list, so leaving the list's section closes it:
    // the feed on the right would otherwise belong to a section the user has already left.
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val switchTo: (Int) -> Unit = { index ->
        if (pagerState.currentPage != index) {
            if (wide && navigator.hasOverlay) navigator.popToMain()
            switchJob.value?.cancel()
            switchJob.value = scope.launch {
                fade.animateTo(0f, tween(TabFadeOutMillis, easing = LinearEasing))
                pagerState.scrollToPage(index)
                fade.animateTo(1f, tween(TabFadeInMillis, easing = LinearEasing))
            }
        }
    }
    val backdrop = rememberGlassBackdrop()
    val returnTop = remember { ReturnTopController() }
    val followReturnTop = remember { ReturnTopController() }
    // A search runs over the whole page, the floating bar included: the panel reaches the bottom
    // edge, so the bar drops out of the window instead of floating above the results. Each page
    // reports its own search, since every tab stays composed.
    var homeSearchOpen by remember { mutableStateOf(false) }
    var followSearchOpen by remember { mutableStateOf(false) }
    // Shared with the 应用 tab: the ball that edits this sits in the bar, the list one page deeper.
    val appFilter = remember { AppFilterState() }
    val searchOpen = homeSearchOpen || followSearchOpen || appFilter.searchOpen
    var barHeightPx by remember { mutableIntStateOf(0) }
    val onHome = pagerState.currentPage == MainTab.Home.ordinal
    val app = LocalApp.current
    val context = LocalContext.current
    val session = app.session
    val settings = app.settings

    // The bell badge keeps itself current: a periodic read while signed in, plus one whenever a
    // page stacked over the main screen closes (that is when a notification list was just read).
    LaunchedEffect(session.isLogin, session.generation) {
        if (!session.isLogin) {
            app.unread.clear()
            return@LaunchedEffect
        }
        while (true) {
            app.unread.refresh()
            delay(30_000)
        }
    }
    LaunchedEffect(navigator.stack.size) {
        if (session.isLogin && navigator.stack.size == 1) app.unread.refresh()
    }
    val homeTab = settings.homeTab
    // The same visible-tab list HomeScreen builds: the pager, the ball checks and the tab bodies
    // must agree on what page N means.
    val homeTabs = HomeTab.entries.filterNot { it.name in settings.hiddenHomeTabs }.ifEmpty { HomeTab.entries }
    val homePagerState = rememberPagerState(
        initialPage = homeTabs.indexOfFirst { it.name == homeTab }
            .takeIf { it >= 0 } ?: homeTabs.indexOf(HomeTab.Feed).coerceAtLeast(0),
    ) { homeTabs.size }
    // Hiding tabs can leave the current page past the new end; pageCount follows the state, but the
    // position still has to be pulled back into range.
    LaunchedEffect(homeTabs) {
        if (homePagerState.currentPage > homeTabs.lastIndex) {
            homePagerState.scrollToPage(homeTabs.lastIndex)
        }
    }
    var compose by remember { mutableStateOf(false) }
    // The menu and the field belong to the 应用 page, so leaving it must not leave them armed.
    val currentHomeTab = homeTabs.getOrNull(homePagerState.currentPage)
    val onAppTab = onHome && currentHomeTab == HomeTab.App
    LaunchedEffect(onAppTab) {
        if (!onAppTab) {
            appFilter.menuOpen = false
            appFilter.searchOpen = false
        }
    }
    LaunchedEffect(onAppTab, settings.checkUpdate, navigator.stack.size) {
        if (!settings.checkUpdate) {
            InstalledAppUpdateState.clear()
        } else if (onAppTab && navigator.stack.size == 1) {
            InstalledAppUpdateState.refreshIfNeeded(context, app.repository)
        }
    }

    // Back returns to the first tab. On it there is nothing left for the main screen to do, so the
    // host lets the system take the gesture and the window animates out to the launcher.
    SideEffect { navigator.mainBackAvailable = !onHome }
    DisposableEffect(navigator, onHome, pagerState) {
        navigator.onMainBack = {
            if (onHome) {
                false
            } else {
                switchTo(MainTab.Home.ordinal)
                true
            }
        }
        onDispose {
            navigator.onMainBack = null
            navigator.mainBackAvailable = false
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            // The floating capsule paints its own glass; the Scaffold only reserves its height.
            // It is measured in the system-app density so 显示大小 leaves the bar the size 相册's
            // is, while every page inside keeps following that setting.
            val barDensity = rememberChromeDensity()
            // The bar leaves by placement alone: the Scaffold keeps reporting its height, so the
            // pages below never relayout as the search page covers the bottom edge.
            val barSlide by animateFloatAsState(
                targetValue = if (searchOpen) 1f else 0f,
                animationSpec = tween(SearchBarSlideMillis),
                label = "search-bar-slide",
            )
            CompositionLocalProvider(
                LocalBackdrop provides backdrop,
                LocalDensity provides barDensity,
                // Window-level material flashes on popup dismiss; use COUI's Compose glass engine against `backdrop`.
                LocalPlatformBottomBarMaterialEnabled provides false,
            ) {
                var barOrigin by remember { mutableStateOf(Offset.Zero) }
                var updateBallPos by remember { mutableStateOf<Pair<Offset, IntSize>?>(null) }
                var badgeSize by remember { mutableStateOf(IntSize.Zero) }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = BottomFloatingNavigationBarDefaults.navigationBarPadding())
                        .onGloballyPositioned { barOrigin = it.positionInRoot() }
                        .onSizeChanged { barHeightPx = it.height }
                        // Sunk out of the window, so it paints nothing over the results and takes
                        // no taps meant for them; an invisible bar left in place would still answer.
                        .offset { IntOffset(0, (barSlide * (barHeightPx + 1)).roundToInt()) }
                        // Once it is out of the window the glass has nothing to show, so the whole
                        // bar stops drawing instead of sampling a backdrop nobody sees. Read at
                        // draw time: the slide itself recomposes nothing.
                        .drawWithContent { if (barSlide < 1f) drawContent() },
                ) {
                    // Both side slots stay configured, so the capsule keeps its width and stays in
                    // the middle whether a ball is out or not; a ball only melts out of the capsule
                    // into its slot, the way 相册's five-slot bar behaves. 筛选 takes the slot before
                    // the capsule on 应用, 发布动态 / 更新 the one after it.
                    val onFeed = onHome && currentHomeTab == HomeTab.Feed
                    val onApp = onAppTab
                    val composeBall = onFeed && session.isLogin
                    val updateBall = onApp && settings.checkUpdate
                    val hasAppUpdates = updateBall && InstalledAppUpdateState.availableCount > 0
                    val showUpdateBadge = hasAppUpdates && settings.appUpdateBadge
                    val showCountBadge = showUpdateBadge && settings.appUpdateBadgeCount
                    BottomFloatingAccessoryNavigationBar(
                        startAccessoryVisible = onApp,
                        startAccessory = { AppFilterBall(filter = appFilter) },
                        endAccessoryVisible = composeBall || updateBall,
                        endAccessory = {
                            // The bar already gives the ball its round press feedback; a ripple here
                            // would paint a square over it.
                            val action: () -> Unit = if (updateBall) {
                                { navigator.push(Route.AppUpdate) }
                            } else {
                                { compose = true }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onGloballyPositioned { updateBallPos = it.positionInRoot() to it.size }
                                    .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = action),
                                contentAlignment = Alignment.Center,
                            ) {
                                // The ball keeps its place between pages, so ColorOS swaps the mark
                                // inside it: the old one shrinks to nothing, then the new one grows
                                // out of the same spot instead of cutting over.
                                AnimatedContent(
                                    targetState = updateBall,
                                    transitionSpec = {
                                        (
                                            scaleIn(
                                                tween(
                                                    AccessoryGrowMillis,
                                                    delayMillis = AccessoryShrinkMillis,
                                                ),
                                            ) + fadeIn(
                                                tween(
                                                    AccessoryFadeMillis,
                                                    delayMillis = AccessoryShrinkMillis,
                                                ),
                                            )
                                            ).togetherWith(
                                            scaleOut(tween(AccessoryShrinkMillis)) +
                                                fadeOut(tween(AccessoryFadeMillis)),
                                        )
                                    },
                                    label = "accessory-mark",
                                ) { update ->
                                    val iconTint = if (update && hasAppUpdates) {
                                        COUITheme.colorScheme.primary
                                    } else {
                                        COUITheme.colorScheme.onSurface
                                    }
                                    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (update) COUIIcons.Update else COUIIcons.Add,
                                            contentDescription = if (update) "更新" else "发布动态",
                                            tint = iconTint,
                                        )
                                        if (update && showUpdateBadge && !settings.appUpdateBadgeCount) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(7.dp)
                                                    .background(COUITheme.colorScheme.primary, CircleShape),
                                            )
                                        }
                                    }
                                }
                            }
                        },
                    ) {
                        MainTab.entries.forEachIndexed { index, tab ->
                            BottomFloatingNavigationBarItem(
                                selected = pagerState.currentPage == index,
                                onClick = {
                                    // Tapping the tab already shown scrolls its list to the top.
                                    if (pagerState.currentPage == index) {
                                        when (tab) {
                                            MainTab.Home -> returnTop.requestReturn()
                                            MainTab.Follow -> followReturnTop.requestReturn()
                                            MainTab.Mine -> Unit
                                        }
                                    } else {
                                        switchTo(index)
                                    }
                                },
                                icon = tab.icon,
                                selectedIcon = tab.selectedIcon,
                                label = tab.label,
                            )
                        }
                    }

                    val ballAnchor = updateBallPos
                    if (showCountBadge && ballAnchor != null && ballAnchor.second.width > 0) {
                        val (ballPos, ballSize) = ballAnchor
                        val density = LocalDensity.current
                        val strokeWidth = 2.dp
                        val innerOverhang = 3.dp
                        val outerOverhangPx = with(density) { (innerOverhang + strokeWidth).roundToPx() }
                        val xPx = (ballPos.x - barOrigin.x + ballSize.width + outerOverhangPx - badgeSize.width).roundToInt()
                        val yPx = (ballPos.y - barOrigin.y - outerOverhangPx).roundToInt()
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(xPx, yPx) }
                                .onSizeChanged { badgeSize = it },
                        ) {
                            UpdateBallCountBadge(
                                count = InstalledAppUpdateState.availableCount,
                                strokeWidth = strokeWidth,
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        ScrollToTopBlocker(active = coveredByOverlay)
        CompositionLocalProvider(LocalAppFilter provides appFilter, LocalMainPager provides pagerState) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    // Each active tab records its own scrolling content into `backdrop`, so the
                    // bottom bar samples the page directly without re-recording the tab's top bar
                    // and nested backdrop a second time on every frame.
                    .graphicsLayer { alpha = fade.value },
                userScrollEnabled = false,
                beyondViewportPageCount = MainTab.entries.size,
            ) { page ->
                val tabBackdrop = if (page == pagerState.currentPage) backdrop else null
                ScrollToTopPage(active = page == pagerState.settledPage) {
                    when (MainTab.entries[page]) {
                        MainTab.Home -> HomeScreen(
                            outerPadding = padding,
                            pagerState = homePagerState,
                            returnTop = returnTop,
                            barSlot = page,
                            onSearchExpandedChange = { homeSearchOpen = it },
                            contentBackdrop = tabBackdrop,
                        )
                        MainTab.Follow -> FollowScreen(
                            outerPadding = padding,
                            returnTop = followReturnTop,
                            barSlot = page,
                            onSearchExpandedChange = { followSearchOpen = it },
                            contentBackdrop = tabBackdrop,
                        )
                        MainTab.Mine -> MessageScreen(
                            outerPadding = padding,
                            barSlot = page,
                            contentBackdrop = tabBackdrop,
                        )
                    }
                }
            }

            AppFilterSearchPanel(
                filter = appFilter,
                backdrop = backdrop,
                modifier = Modifier.fillMaxSize(),
            )

            // Inside the Scaffold: COUI overlays only draw in a Scaffold that encloses them.
            AutomaticUpdateCheck()
            if (compose) {
                ReplyComposerSheet(
                    target = ReplyTarget(),
                    onDismiss = { compose = false },
                    onPosted = { compose = false },
                )
            }
        }
    }
}

/**
 * Count pill anchored over the upper-right rim of the `56dp` floating update ball,
 * proportioned (`20dp` inner pill, `12dp` bold numerals, `2dp` background ring) to sit
 * half-in / half-out of the circular edge without colliding with the centered `Update` icon.
 */
@Composable
private fun UpdateBallCountBadge(
    count: Int,
    strokeWidth: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val fontSize = with(density) { 12.dp.toSp() }
    val baseStyle = COUITheme.textStyles.main
    val countStyle = remember(fontSize, baseStyle) {
        baseStyle.copy(
            fontSize = fontSize,
            lineHeight = fontSize,
            fontFeatureSettings = "tnum",
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
        )
    }
    val label = if (count > 99) "99+" else count.toString()
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(COUITheme.colorScheme.background)
            .padding(strokeWidth),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(20.dp)
                .defaultMinSize(minWidth = 20.dp)
                .clip(CircleShape)
                .background(COUITheme.colorScheme.primary)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                style = countStyle,
            )
        }
    }
}
