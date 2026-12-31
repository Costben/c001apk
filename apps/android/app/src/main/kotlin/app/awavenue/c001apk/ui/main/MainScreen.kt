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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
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
import app.awavenue.c001apk.data.HistoryType
import app.awavenue.c001apk.data.resolveStartupHomeTabIndex
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.app.AppFilterBall
import app.awavenue.c001apk.ui.app.AppFilterSearchPanel
import app.awavenue.c001apk.ui.app.AppFilterState
import app.awavenue.c001apk.ui.app.AppUpdateScreen
import app.awavenue.c001apk.ui.app.DownloadManagerScreen
import app.awavenue.c001apk.ui.app.InstalledAppUpdateState
import app.awavenue.c001apk.ui.app.LocalAppFilter
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.feed.reply.ReplyComposerSheet
import app.awavenue.c001apk.ui.feed.reply.ReplyTarget
import app.awavenue.c001apk.ui.drafts.DraftsScreen
import app.awavenue.c001apk.ui.ffflist.FFFListScreen
import app.awavenue.c001apk.ui.home.HomeScreen
import app.awavenue.c001apk.ui.home.HomeTab
import app.awavenue.c001apk.ui.history.HistoryScreen
import app.awavenue.c001apk.ui.follow.FollowScreen
import app.awavenue.c001apk.ui.layout.LocalDualPaneBottomBarHost
import app.awavenue.c001apk.ui.layout.LocalScreenConfig
import app.awavenue.c001apk.ui.message.MessageScreen
import app.awavenue.c001apk.ui.nav.FFFListType
import app.awavenue.c001apk.ui.nav.LocalAppBarBounds
import app.awavenue.c001apk.ui.nav.LocalMainPager
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.NotificationType
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.nav.RouteScrollToTop
import app.awavenue.c001apk.ui.notification.NotificationScreen
import app.awavenue.c001apk.ui.settings.AutomaticUpdateCheck
import app.awavenue.c001apk.ui.settings.SettingsScreen
import app.awavenue.c001apk.ui.theme.rememberChromeDensity
import io.github.suqi8.coui.kmp.basic.BottomFloatingAccessoryNavigationBar
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarDefaults
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarItem
import io.github.suqi8.coui.kmp.basic.BottomFloatingRedDot
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.LocalPlatformBottomBarMaterialEnabled
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.ScrollToTopPage
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Update
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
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

/** What the trailing melt ball displays at the current page state. */
private sealed interface EndAccessoryMode {
    data object Compose : EndAccessoryMode
    data object Update : EndAccessoryMode
    data class Single(val entry: BottomBarEntry) : EndAccessoryMode
    data object More : EndAccessoryMode
}

/** How long the floating bar takes to leave the window under an open search page. */
private const val SearchBarSlideMillis = 180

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
    // The bottom tab outlives a switch, so adding an account from 我的 / 设置 comes back to it.
    var activeEntryName by rememberSaveable { mutableStateOf(BottomBarEntry.Home.name) }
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
                initialEntryName = activeEntryName,
                onEntryChange = { activeEntryName = it },
                coveredByOverlay = coveredByOverlay,
            )
        }
    }
}

@Composable
private fun MainContent(
    initialEntryName: String,
    onEntryChange: (String) -> Unit,
    coveredByOverlay: Boolean,
) {
    val app = LocalApp.current
    val context = LocalContext.current
    val session = app.session
    val settings = app.settings
    val bottomEntries = settings.resolvedBottomBarEntries()
    val homeIndex = bottomEntries.indexOf(BottomBarEntry.Home).coerceAtLeast(0)
    var currentEntryName by remember { mutableStateOf(initialEntryName) }
    // A pager without swipe keeps every tab composed, so lists hold their position and data.
    val pagerState = rememberPagerState(
        initialPage = bottomEntries.indexOfFirst { it.name == initialEntryName }
            .takeIf { it >= 0 } ?: homeIndex,
    ) { bottomEntries.size }
    LaunchedEffect(pagerState, bottomEntries) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            bottomEntries.getOrNull(page)?.name?.let { name ->
                currentEntryName = name
                onEntryChange(name)
            }
        }
    }
    // The bar height changes as the home row collapses; the current tab's is the one a return uses.
    val appBarBounds = LocalAppBarBounds.current
    LaunchedEffect(pagerState.currentPage) { appBarBounds.currentTab = pagerState.currentPage }
    val scope = rememberCoroutineScope()
    // The pager itself keeps every tab composed; only its layer fades, so lists keep their state.
    val fade = remember { Animatable(1f) }
    val switchJob = remember { mutableStateOf<Job?>(null) }
    val navigator = LocalNavigator.current
    val wide = LocalScreenConfig.current.isWide
    val switchTo: (Int) -> Unit = { index ->
        if (pagerState.currentPage != index) {
            if (wide && navigator.hasOverlay) navigator.popToMain()
            bottomEntries.getOrNull(index)?.let { navigator.activeBottomBarEntry = it }
            switchJob.value?.cancel()
            switchJob.value = scope.launch {
                fade.animateTo(0f, tween(TabFadeOutMillis, easing = LinearEasing))
                pagerState.scrollToPage(index)
                fade.animateTo(1f, tween(TabFadeInMillis, easing = LinearEasing))
            }
        }
    }
    val backdrop = rememberGlassBackdrop()
    val returnTops = remember { BottomBarEntry.entries.associateWith { ReturnTopController() } }
    // A search runs over the whole page, the floating bar included: the panel reaches the bottom
    // edge, so the bar drops out of the window instead of floating above the results. Each page
    // reports its own search, since every tab stays composed.
    var homeSearchOpen by remember { mutableStateOf(false) }
    var followSearchOpen by remember { mutableStateOf(false) }
    // Shared with the 应用 tab: the ball that edits this sits in the bar, the list one page deeper.
    val appFilter = remember { AppFilterState() }
    val searchOpen = homeSearchOpen || followSearchOpen || appFilter.searchOpen
    var barHeightPx by remember { mutableIntStateOf(0) }
    val activeEntry = bottomEntries.getOrNull(pagerState.currentPage) ?: BottomBarEntry.Home
    val onHome = activeEntry == BottomBarEntry.Home
    SideEffect {
        navigator.activeBottomBarEntry = activeEntry
    }

    // Keep the currently visible entry after reordering, or fall back to Home if removed.
    LaunchedEffect(bottomEntries) {
        if (BottomBarEntry.Follow !in bottomEntries) followSearchOpen = false
        val target = bottomEntries.indexOfFirst { it.name == currentEntryName }
            .takeIf { it >= 0 } ?: homeIndex
        if (pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
    }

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
    val homeTabs = settings.orderedHomeTabs()
    val homePagerState = rememberPagerState(
        initialPage = resolveStartupHomeTabIndex(homeTabs, homeTab),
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

    // Back returns to Home. On it there is nothing left for the main screen to do, so the
    // host lets the system take the gesture and the window animates out to the launcher.
    SideEffect { navigator.mainBackAvailable = !onHome }
    DisposableEffect(navigator, onHome, homeIndex, pagerState) {
        navigator.onMainBack = {
            if (onHome) {
                false
            } else {
                switchTo(homeIndex)
                true
            }
        }
        onDispose {
            navigator.onMainBack = null
            navigator.mainBackAvailable = false
        }
    }

    val dualPaneBottomBarHost = LocalDualPaneBottomBarHost.current
    val barSlide by animateFloatAsState(
        targetValue = if (searchOpen) 1f else 0f,
        animationSpec = tween(SearchBarSlideMillis),
        label = "search-bar-slide",
    )
    val floatingBottomBarSlot: @Composable () -> Unit = {
        // The floating capsule paints its own glass; the Scaffold only reserves its height.
        // It is measured in the system-app density so 显示大小 leaves the bar the size 相册's
        // is, while every page inside keeps following that setting.
        val barDensity = rememberChromeDensity()
        // The bar leaves by placement alone: the Scaffold keeps reporting its height, so the
        // pages below never relayout as the search page covers the bottom edge.
        // LocalBackdrop is supplied by the enclosing host so lifted dual-pane bars sample
        // the combined backdrop when centered across both panes.
        CompositionLocalProvider(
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
                    .padding(bottom = maxOf(BottomFloatingNavigationBarDefaults.navigationBarPadding(), 14.dp))
                    .onGloballyPositioned {
                        barOrigin = it.positionInRoot()
                        if (dualPaneBottomBarHost == null && !searchOpen) {
                            appBarBounds.reportBottomBar(it.positionInRoot().y, it.size.height.toFloat())
                        } else {
                            appBarBounds.clearBottomBar()
                        }
                    }
                    .onSizeChanged {
                        barHeightPx = it.height
                        if (dualPaneBottomBarHost != null && it.height > 0) {
                            dualPaneBottomBarHost.barHeightPx = it.height
                        }
                    }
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
                    val slots = remember(bottomEntries) { splitBottomBarSlots(bottomEntries) }
                    val middleEntries = slots.middle
                    val leftBallEntry = slots.leftBall
                    val overflowEntries = slots.overflow
                    val singleOverflow = overflowEntries.singleOrNull()
                    val hasOverflowEnd = overflowEntries.isNotEmpty()
                    var leftCoveredMenuOpen by remember { mutableStateOf(false) }
                    var overflowMenuOpen by remember { mutableStateOf(false) }

                    val onFeed = onHome && currentHomeTab == HomeTab.Feed
                    val onApp = onAppTab
                    val composeBall = onFeed && session.isLogin
                    val updateBall = onApp && settings.checkUpdate
                    val hasContextualEnd = composeBall || updateBall
                    val hasAppUpdates = updateBall && InstalledAppUpdateState.availableCount > 0
                    val showUpdateBadge = hasAppUpdates && settings.appUpdateBadge
                    val showCountBadge = showUpdateBadge && settings.appUpdateBadgeCount
                    val endMode: EndAccessoryMode = when {
                        updateBall -> EndAccessoryMode.Update
                        composeBall -> EndAccessoryMode.Compose
                        singleOverflow != null -> EndAccessoryMode.Single(singleOverflow)
                        else -> EndAccessoryMode.More
                    }
                    val accessoryTransitionSpec = remember {
                        {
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
                        }
                    }

                    val triggerEntry: (BottomBarEntry) -> Unit = { entry ->
                        val targetIndex = bottomEntries.indexOf(entry)
                        if (activeEntry == entry) {
                            returnTops[entry]?.requestReturn()
                        } else if (targetIndex >= 0) {
                            switchTo(targetIndex)
                        }
                    }

                    BottomFloatingAccessoryNavigationBar(
                        startAccessoryVisible = onApp || leftBallEntry != null,
                        startAccessory = {
                            val leftLongClick = if (leftBallEntry != null) {
                                rememberHapticClick { leftCoveredMenuOpen = true }
                            } else {
                                null
                            }
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                AnimatedContent(
                                    targetState = onApp,
                                    transitionSpec = { accessoryTransitionSpec() },
                                    label = "start-accessory-mark",
                                ) { showingFilter ->
                                    if (showingFilter) {
                                        AppFilterBall(
                                            filter = appFilter,
                                            onLongClick = leftLongClick,
                                        )
                                    } else if (leftBallEntry != null) {
                                        val leftSelected = activeEntry == leftBallEntry
                                        val leftUnread = leftBallEntry == BottomBarEntry.Notifications && app.unread.total > 0
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .combinedClickable(
                                                    interactionSource = null,
                                                    indication = null,
                                                    role = Role.Button,
                                                    onClick = rememberHapticClick { triggerEntry(leftBallEntry) },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (leftSelected) leftBallEntry.selectedIcon else leftBallEntry.icon,
                                                    contentDescription = leftBallEntry.label,
                                                    tint = if (leftSelected) {
                                                        COUITheme.colorScheme.primary
                                                    } else {
                                                        COUITheme.colorScheme.onSurface
                                                    },
                                                )
                                                if (leftUnread) {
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
                                }
                                if (leftBallEntry != null) {
                                    BottomBarEntriesMenu(
                                        show = leftCoveredMenuOpen,
                                        alignment = PopupPositionProvider.Align.BottomStart,
                                        entries = listOf(leftBallEntry),
                                        activeEntry = activeEntry,
                                        unreadTotal = app.unread.total,
                                        onSelectEntry = {
                                            leftCoveredMenuOpen = false
                                            triggerEntry(it)
                                        },
                                        onEditBottomBar = {
                                            leftCoveredMenuOpen = false
                                            if (wide && navigator.hasOverlay) navigator.popToMain()
                                            navigator.push(Route.SettingsBottomBar)
                                        },
                                        onDismiss = { leftCoveredMenuOpen = false },
                                    )
                                }
                            }
                        },
                        endAccessoryVisible = hasContextualEnd || hasOverflowEnd,
                        endAccessory = {
                            val onEndClick = rememberHapticClick {
                                when (val mode = endMode) {
                                    EndAccessoryMode.Update -> navigator.push(Route.AppUpdate)
                                    EndAccessoryMode.Compose -> compose = true
                                    is EndAccessoryMode.Single -> triggerEntry(mode.entry)
                                    EndAccessoryMode.More -> if (hasOverflowEnd) overflowMenuOpen = true
                                }
                            }
                            val onEndLongClick = if (hasOverflowEnd) {
                                rememberHapticClick { overflowMenuOpen = true }
                            } else {
                                null
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onGloballyPositioned { updateBallPos = it.positionInRoot() to it.size }
                                    .combinedClickable(
                                        interactionSource = null,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = onEndClick,
                                        onLongClick = onEndLongClick,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                AnimatedContent(
                                    targetState = endMode,
                                    transitionSpec = { accessoryTransitionSpec() },
                                    label = "end-accessory-mark",
                                ) { mode ->
                                    val overflowActive = activeEntry in overflowEntries
                                    val overflowUnread = BottomBarEntry.Notifications in overflowEntries && app.unread.total > 0
                                    val iconVector = when (mode) {
                                        EndAccessoryMode.Update -> COUIIcons.Update
                                        EndAccessoryMode.Compose -> COUIIcons.Add
                                        is EndAccessoryMode.Single -> if (activeEntry == mode.entry) {
                                            mode.entry.selectedIcon
                                        } else {
                                            mode.entry.icon
                                        }
                                        EndAccessoryMode.More -> COUIIcons.More
                                    }
                                    val contentDesc = when (mode) {
                                        EndAccessoryMode.Update -> "更新"
                                        EndAccessoryMode.Compose -> "发布动态"
                                        is EndAccessoryMode.Single -> mode.entry.label
                                        EndAccessoryMode.More -> "更多功能"
                                    }
                                    val iconTint = when (mode) {
                                        EndAccessoryMode.Update -> if (hasAppUpdates) {
                                            COUITheme.colorScheme.primary
                                        } else {
                                            COUITheme.colorScheme.onSurface
                                        }
                                        EndAccessoryMode.Compose -> COUITheme.colorScheme.onSurface
                                        is EndAccessoryMode.Single -> if (activeEntry == mode.entry) {
                                            COUITheme.colorScheme.primary
                                        } else {
                                            COUITheme.colorScheme.onSurface
                                        }
                                        EndAccessoryMode.More -> if (overflowActive) {
                                            COUITheme.colorScheme.primary
                                        } else {
                                            COUITheme.colorScheme.onSurface
                                        }
                                    }
                                    val showEndDot = when (mode) {
                                        EndAccessoryMode.Update -> showUpdateBadge && !settings.appUpdateBadgeCount
                                        EndAccessoryMode.Compose -> false
                                        is EndAccessoryMode.Single -> mode.entry == BottomBarEntry.Notifications && app.unread.total > 0
                                        EndAccessoryMode.More -> overflowUnread
                                    }
                                    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = iconVector,
                                            contentDescription = contentDesc,
                                            tint = iconTint,
                                        )
                                        if (showEndDot) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(7.dp)
                                                    .background(COUITheme.colorScheme.primary, CircleShape),
                                            )
                                        }
                                    }
                                }
                                if (hasOverflowEnd) {
                                    BottomBarEntriesMenu(
                                        show = overflowMenuOpen,
                                        alignment = PopupPositionProvider.Align.BottomEnd,
                                        entries = overflowEntries,
                                        activeEntry = activeEntry,
                                        unreadTotal = app.unread.total,
                                        onSelectEntry = {
                                            overflowMenuOpen = false
                                            triggerEntry(it)
                                        },
                                        onEditBottomBar = {
                                            overflowMenuOpen = false
                                            if (wide && navigator.hasOverlay) navigator.popToMain()
                                            navigator.push(Route.SettingsBottomBar)
                                        },
                                        onDismiss = { overflowMenuOpen = false },
                                    )
                                }
                            }
                        },
                    ) {
                        middleEntries.forEach { entry ->
                            key(entry.name) {
                                val targetIndex = bottomEntries.indexOf(entry)
                                val selected = pagerState.currentPage == targetIndex
                                val redDot = if (entry == BottomBarEntry.Notifications && app.unread.total > 0) {
                                    BottomFloatingRedDot.Count(app.unread.total)
                                } else {
                                    null
                                }
                                BottomFloatingNavigationBarItem(
                                    selected = selected,
                                    onClick = { triggerEntry(entry) },
                                    icon = entry.icon,
                                    selectedIcon = entry.selectedIcon,
                                    label = entry.label,
                                    redDot = redDot,
                                )
                            }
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
    }
    SideEffect {
        if (dualPaneBottomBarHost != null) {
            dualPaneBottomBarHost.content = floatingBottomBarSlot
            dualPaneBottomBarHost.leftPaneBackdrop = backdrop
            if (barHeightPx > 0 && dualPaneBottomBarHost.barHeightPx == 0) {
                dualPaneBottomBarHost.barHeightPx = barHeightPx
            }
        }
    }
    DisposableEffect(dualPaneBottomBarHost, searchOpen) {
        if (dualPaneBottomBarHost != null || searchOpen) {
            appBarBounds.clearBottomBar()
        }
        onDispose {
            if (dualPaneBottomBarHost == null) {
                appBarBounds.clearBottomBar()
            }
            if (dualPaneBottomBarHost != null) {
                dualPaneBottomBarHost.content = null
                dualPaneBottomBarHost.leftPaneBackdrop = null
                dualPaneBottomBarHost.barHeightPx = 0
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (dualPaneBottomBarHost != null) {
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .height(with(LocalDensity.current) { dualPaneBottomBarHost.barHeightPx.toDp() }),
                )
            } else {
                CompositionLocalProvider(LocalBackdrop provides backdrop) {
                    floatingBottomBarSlot()
                }
            }
        },
    ) { padding ->
        RouteScrollToTop(active = !coveredByOverlay) {
            CompositionLocalProvider(LocalAppFilter provides appFilter, LocalMainPager provides pagerState) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            drawContent()
                            appBarBounds.returningCard?.invoke(this)
                        },
                ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        // Each active tab records its own scrolling content into `backdrop`, so the
                        // bottom bar samples the page directly without re-recording the tab's top bar
                        // and nested backdrop a second time on every frame.
                        .graphicsLayer { alpha = fade.value },
                    userScrollEnabled = false,
                    beyondViewportPageCount = bottomEntries.size.coerceAtMost(4),
                    key = { page -> bottomEntries.getOrNull(page)?.name ?: "tail-$page" },
                ) { page ->
                    val entry = bottomEntries.getOrNull(page) ?: BottomBarEntry.Home
                    val tabBackdrop = if (page == pagerState.currentPage) backdrop else null
                    val entryReturnTop = returnTops.getValue(entry)
                    ScrollToTopPage(active = page == pagerState.settledPage) {
                        when (entry) {
                            BottomBarEntry.Home -> HomeScreen(
                                outerPadding = padding,
                                pagerState = homePagerState,
                                returnTop = entryReturnTop,
                                barSlot = page,
                                onSearchExpandedChange = { homeSearchOpen = it },
                                contentBackdrop = tabBackdrop,
                            )
                            BottomBarEntry.Follow -> FollowScreen(
                                outerPadding = padding,
                                returnTop = entryReturnTop,
                                barSlot = page,
                                onSearchExpandedChange = { followSearchOpen = it },
                                contentBackdrop = tabBackdrop,
                            )
                            BottomBarEntry.Mine -> MessageScreen(
                                outerPadding = padding,
                                barSlot = page,
                                contentBackdrop = tabBackdrop,
                            )
                            BottomBarEntry.Notifications -> NotificationScreen(
                                type = NotificationType.System,
                                title = "通知",
                                showShortcuts = true,
                                outerPadding = padding,
                                contentBackdrop = tabBackdrop,
                                showBackButton = false,
                                returnTop = entryReturnTop,
                                barSlot = page,
                            )
                            BottomBarEntry.LocalFav -> HistoryScreen(
                                type = HistoryType.Fav,
                                outerPadding = padding,
                                contentBackdrop = tabBackdrop,
                                showBackButton = false,
                                returnTop = entryReturnTop,
                                barSlot = page,
                            )
                            BottomBarEntry.CloudFav -> FFFListScreen(
                                type = FFFListType.Collection,
                                uid = null,
                                id = null,
                                title = null,
                                outerPadding = padding,
                                contentBackdrop = tabBackdrop,
                                showBackButton = false,
                                returnTop = entryReturnTop,
                                barSlot = page,
                            )
                            BottomBarEntry.History -> HistoryScreen(
                                type = HistoryType.History,
                                outerPadding = padding,
                                contentBackdrop = tabBackdrop,
                                showBackButton = false,
                                returnTop = entryReturnTop,
                                barSlot = page,
                            )
                            BottomBarEntry.Drafts -> DraftsScreen(
                                outerPadding = padding,
                                contentBackdrop = tabBackdrop,
                                showBackButton = false,
                                returnTop = entryReturnTop,
                                barSlot = page,
                            )
                            BottomBarEntry.Downloads -> DownloadManagerScreen(
                                outerPadding = padding,
                                contentBackdrop = tabBackdrop,
                                showBackButton = false,
                                returnTop = entryReturnTop,
                                barSlot = page,
                            )
                            BottomBarEntry.AppUpdate -> AppUpdateScreen(
                                outerPadding = padding,
                                contentBackdrop = tabBackdrop,
                                showBackButton = false,
                                returnTop = entryReturnTop,
                                barSlot = page,
                            )
                            BottomBarEntry.Settings -> SettingsScreen(
                                outerPadding = padding,
                                contentBackdrop = tabBackdrop,
                                showBackButton = false,
                                returnTop = entryReturnTop,
                                barSlot = page,
                            )
                        }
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

@Composable
private fun BottomBarEntriesMenu(
    show: Boolean,
    alignment: PopupPositionProvider.Align,
    entries: List<BottomBarEntry>,
    activeEntry: BottomBarEntry,
    unreadTotal: Int,
    onSelectEntry: (BottomBarEntry) -> Unit,
    onEditBottomBar: () -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayListPopup(
        show = show,
        alignment = alignment,
        onDismissRequest = onDismiss,
    ) {
        ListPopupColumn {
            val totalOptions = entries.size + 1
            entries.forEachIndexed { index, entry ->
                val isSelected = activeEntry == entry
                val itemLabel = if (entry == BottomBarEntry.Notifications && unreadTotal > 0) {
                    "${entry.label}（$unreadTotal）"
                } else {
                    entry.label
                }
                DropdownImpl(
                    item = DropdownItem(
                        text = itemLabel,
                        icon = { iconModifier ->
                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isSelected) entry.selectedIcon else entry.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = if (isSelected) {
                                        COUITheme.colorScheme.primary
                                    } else {
                                        COUITheme.colorScheme.onSurface
                                    },
                                )
                            }
                        },
                    ),
                    optionSize = totalOptions,
                    isSelected = isSelected,
                    index = index,
                    groupKey = "bottom-bar-entries",
                    role = Role.Button,
                    onSelectedIndexChange = { onSelectEntry(entry) },
                )
            }
            DropdownImpl(
                item = DropdownItem(
                    text = "底栏编辑",
                    icon = { iconModifier ->
                        Box(iconModifier, contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = COUIIcons.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = COUITheme.colorScheme.onSurface,
                            )
                        }
                    },
                ),
                optionSize = totalOptions,
                isSelected = false,
                index = entries.size,
                groupKey = "bottom-bar-edit",
                role = Role.Button,
                onSelectedIndexChange = { onEditBottomBar() },
            )
        }
    }
}
