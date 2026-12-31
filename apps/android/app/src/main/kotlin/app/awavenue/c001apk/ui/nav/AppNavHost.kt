package app.awavenue.c001apk.ui.nav

import android.app.Activity
import android.os.SystemClock
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.util.lerp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.account.AccountsScreen
import app.awavenue.c001apk.ui.app.ApkHistoryScreen
import app.awavenue.c001apk.ui.app.ApkScreen
import app.awavenue.c001apk.ui.app.AppUpdateScreen
import app.awavenue.c001apk.ui.app.DownloadManagerScreen
import app.awavenue.c001apk.ui.blacklist.BlacklistScreen
import app.awavenue.c001apk.ui.carousel.CarouselScreen
import app.awavenue.c001apk.ui.chat.ChatScreen
import app.awavenue.c001apk.ui.common.CopyScreen
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.openCoolapkLink
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.coolpic.CoolPicScreen
import app.awavenue.c001apk.ui.dyh.DyhScreen
import app.awavenue.c001apk.ui.event.EventScreen
import app.awavenue.c001apk.ui.feed.detail.FeedDetailScreen
import app.awavenue.c001apk.ui.feed.detail.Reply2ReplyScreen
import app.awavenue.c001apk.ui.feed.detail.WebScreen
import app.awavenue.c001apk.ui.ffflist.FFFListScreen
import app.awavenue.c001apk.ui.drafts.DraftsScreen
import app.awavenue.c001apk.ui.drafts.TemplateImportScreen
import app.awavenue.c001apk.ui.follow.LocalFollowListScreen
import app.awavenue.c001apk.ui.history.HistoryScreen
import app.awavenue.c001apk.ui.image.ImageDismissOverlay
import app.awavenue.c001apk.ui.image.ImageOrigins
import app.awavenue.c001apk.ui.image.ImageViewScreen
import app.awavenue.c001apk.ui.image.LocalImageOrigins
import app.awavenue.c001apk.ui.layout.DualPaneBottomBarHost
import app.awavenue.c001apk.ui.layout.DualPaneBottomBarPlacement
import app.awavenue.c001apk.ui.layout.LocalActiveDivisionGap
import app.awavenue.c001apk.ui.layout.LocalDualPaneBottomBarClearance
import app.awavenue.c001apk.ui.layout.LocalDualPaneBottomBarHost
import app.awavenue.c001apk.ui.layout.LocalInDetailPane
import app.awavenue.c001apk.ui.layout.LocalScreenConfig
import app.awavenue.c001apk.ui.layout.ScreenConfig
import app.awavenue.c001apk.ui.layout.WideLayoutMinWidthDp
import app.awavenue.c001apk.ui.layout.isFullscreenOnlyRoute
import app.awavenue.c001apk.ui.layout.resolveDualPane
import app.awavenue.c001apk.ui.layout.resolveDualPaneBottomBarPlacement
import app.awavenue.c001apk.ui.layout.resolveEffectiveWide
import app.awavenue.c001apk.ui.layout.shouldAutoCenterNarrowDualPaneBottomBar
import app.awavenue.c001apk.ui.login.LoginScreen
import app.awavenue.c001apk.ui.main.BottomBarEntry
import app.awavenue.c001apk.ui.main.MainScreen
import app.awavenue.c001apk.ui.notification.NotificationScreen
import app.awavenue.c001apk.ui.search.SearchResultScreen
import app.awavenue.c001apk.ui.search.SearchScreen
import app.awavenue.c001apk.ui.settings.AboutScreen
import app.awavenue.c001apk.ui.settings.ContentFilterScreen
import app.awavenue.c001apk.ui.settings.ParamsScreen
import app.awavenue.c001apk.ui.settings.SettingsAppearanceScreen
import app.awavenue.c001apk.ui.settings.SettingsBackupScreen
import app.awavenue.c001apk.ui.settings.SettingsBottomBarScreen
import app.awavenue.c001apk.ui.settings.SettingsBrowseScreen
import app.awavenue.c001apk.ui.settings.SettingsChangelogScreen
import app.awavenue.c001apk.ui.settings.SettingsContentScreen
import app.awavenue.c001apk.ui.settings.McpSettingsScreen
import app.awavenue.c001apk.ui.settings.SettingsDeviceScreen
import app.awavenue.c001apk.ui.settings.SettingsFeedbackScreen
import app.awavenue.c001apk.ui.settings.SettingsInteractionScreen
import app.awavenue.c001apk.ui.settings.SettingsLabsScreen
import app.awavenue.c001apk.ui.settings.SettingsScreen
import app.awavenue.c001apk.ui.settings.SettingsUpdateScreen
import app.awavenue.c001apk.ui.settings.SettingsWideScreen
import app.awavenue.c001apk.ui.settings.TwilightRulesScreen
import app.awavenue.c001apk.ui.topic.ProductScreen
import app.awavenue.c001apk.ui.topic.RelatedTopicsScreen
import app.awavenue.c001apk.ui.topic.TopicScreen
import app.awavenue.c001apk.ui.user.UserScreen
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.ListDetailViewDefaults
import io.github.suqi8.coui.kmp.basic.LocalPlatformBottomBarMaterialEnabled
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.ScrollToTopBlocker
import io.github.suqi8.coui.kmp.basic.ScrollToTopPage
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.CardExpandTransitionDefaults
import io.github.suqi8.coui.kmp.utils.cardExpandBackdrop
import io.github.suqi8.coui.kmp.utils.predictiveBackBackgroundScrim
import app.awavenue.c001apk.data.BackRevealEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Hosts the back stack. The main screen stays composed underneath so its tabs keep their lists;
 * a route pushed with an [ExpandOrigin] grows out of that element — a post row does this, and the
 * image viewer draws its own growth from the tapped thumbnail — while every other route slides in
 * over the page as a whole opaque card and back slides it out the same way.
 *
 * The back gesture is predictive: while it runs, the top page follows the finger and the page under
 * it is revealed; releasing early puts the page back where it was.
 */
@Composable
fun AppNavHost(
    deepLinks: Flow<String> = emptyFlow(),
    navigator: Navigator = rememberNavigator(),
) {
    val context = LocalContext.current
    val openInBrowser = LocalApp.current.settings.openInBrowser
    val predictiveBack = LocalApp.current.settings.predictiveBack
    val predictiveBackCardFling = LocalApp.current.settings.predictiveBackCardFling
    val predictiveBackImageFling = LocalApp.current.settings.predictiveBackImageFling
    val backRevealEffect = LocalApp.current.settings.backRevealEffect
    val scope = rememberCoroutineScope()
    val imageOrigins = remember { ImageOrigins() }
    // The current tab's bar line; a card returning into a main-tab list is scrolled clear of it.
    // The material reaches a little past the layout box, so aim past that fade as well.
    val appBarBounds = remember { AppBarBounds() }
    val density = LocalDensity.current
    val appBarFadePx = with(density) { AppBarBlurOverlayDefaults.ExtraHeight.toPx() }
    fun barClearBottom(route: Route): Float {
        val bottom = appBarBounds.bottomFor(route)
        return if (bottom > 0f) bottom + appBarFadePx else 0f
    }
    // Sliding pages wear the display's own corner radius: rounded while they travel, and exactly
    // the display's cut once they land, so the clip never shows at rest. The cut is the display's
    // silhouette, not a circular arc: ColorOS rounds with an Lp superellipse, which sits about 7% of
    // the radius further out than a circle at the diagonal, so a circular clip cut the corners short
    // and left a crescent of the colour behind the page in all four of them.
    val screenCornerRadius = rememberScreenCornerRadius()
    val squircle = isSquircleEnabled()
    val slideShape = remember(screenCornerRadius, squircle) {
        SquircleShape(screenCornerRadius, squircleEnabled = squircle)
    }
    val gpuSlideCornerMask = remember(squircle) {
        if (squircle && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            ExpandCornerMask()
        } else {
            null
        }
    }
    var warmupSlideCorners by remember { mutableStateOf(false) }
    LaunchedEffect(gpuSlideCornerMask, screenCornerRadius) {
        if (gpuSlideCornerMask != null && screenCornerRadius > 0.dp) {
            delay(350L)
            warmupSlideCorners = true
            withFrameNanos { }
            warmupSlideCorners = false
        }
    }

    // How far the back gesture has pulled the top page: 1 at rest, 0 once it is fully away. It is
    // read in layer blocks, so a running gesture never recomposes the page.
    var gestureProgress by remember { mutableFloatStateOf(1f) }
    var gestureOffset by remember { mutableStateOf(Offset.Zero) }
    var gestureEntry by remember { mutableStateOf<BackStackEntry?>(null) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    // Bumped by every back callback, so the ease-back started by one callback can tell that a later
    // one has taken the gesture over and stand down instead of fighting it.
    var gestureRun by remember { mutableStateOf(0) }
    var rootHost by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val leavingEntries = remember { mutableStateListOf<BackStackEntry>() }
    var lastCardOverlay by remember { mutableStateOf<BackStackEntry?>(null) }

    fun resetGesture() {
        gestureEntry = null
        gestureProgress = 1f
        gestureOffset = Offset.Zero
    }

    fun fastForwardOngoingAnimations(includeEntering: Boolean) {
        imageOrigins.finishDismissFlight()
        if (settleJob?.isActive == true) {
            settleJob?.cancel()
            settleJob = null
            resetGesture()
        }
        leavingEntries.forEach { it.fastForwarded = true }
        lastCardOverlay?.takeIf { it.popped && !navigator.stack.contains(it) }?.let {
            it.fastForwarded = true
        }
        if (includeEntering) {
            navigator.stack.lastOrNull()?.let { it.enterFastForward = true }
        }
    }

    SideEffect {
        imageOrigins.flightScope = scope
        navigator.onBeforeNavigate = { fastForwardOngoingAnimations(includeEntering = true) }
    }
    val gesture: () -> Float = remember { { gestureProgress } }
    val gestureOffsetReader: () -> Offset = remember { { gestureOffset } }
    // The page under the top one is only worth drawing while a gesture actually has the top page
    // pulled away. Derived so a running gesture does not recompose the host on every event.
    val revealing by remember { derivedStateOf { gestureProgress < 1f } }
    val densityPx = with(density) { 1.dp.toPx() }
    val settings = LocalApp.current.settings
    val mainPaneNav = remember(navigator) { navigator.mainPaneHost() }
    val readingSidebar = remember { ReadingSidebar() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val windowWidth = maxWidth
    val windowHeight = maxHeight
    val isLargeDisplay = minOf(windowWidth, windowHeight) >= WideLayoutMinWidthDp.dp
    val wide = resolveEffectiveWide(
        windowWidthDp = windowWidth.value,
        allowLandscape = settings.allowLandscape,
        foldableMode = settings.foldableMode,
        isLargeDisplay = isLargeDisplay,
    )
    val isLandscape = windowWidth > windowHeight
    val screenConfig = remember(windowWidth, windowHeight, isLandscape, wide, isLargeDisplay) {
        ScreenConfig(
            screenWidth = windowWidth,
            screenHeight = windowHeight,
            isLandscape = isLandscape,
            isWide = wide,
            isLargeDisplay = isLargeDisplay,
        )
    }
    val activeEntry = navigator.activeBottomBarEntry
    val isFeedTab = activeEntry == BottomBarEntry.Home || activeEntry == BottomBarEntry.Follow
    val isSelfSplitTab = activeEntry == BottomBarEntry.Settings
    val dualPane = resolveDualPane(
        isWide = wide,
        mode = settings.wideFeedLayoutMode,
        isFeedTab = isFeedTab,
        isSelfSplitTab = isSelfSplitTab,
    )
    val currentDualPane by rememberUpdatedState(dualPane)
    SideEffect {
        if (navigator.wide != dualPane) navigator.wide = dualPane
    }
    val layers = resolveSplitNavLayers(navigator.stack, dualPane)
    val imageOverlay = layers.imageOverlay
    val paneEntries = layers.paneEntries
    val paneEntry = layers.paneEntries.lastOrNull()
    val pageOverlay = layers.pageOverlay
    val currentPageOverlay by rememberUpdatedState(pageOverlay)
    LaunchedEffect(paneEntry == null) {
        if (paneEntry == null && readingSidebar.hidden) readingSidebar.show()
    }
    val paneOpen = paneEntry != null && !readingSidebar.hidden
    val listPaneWidth = ((windowWidth - 1.dp) * (ListPaneWeight / (ListPaneWeight + DetailPaneWeight)))
        .coerceAtLeast(0.dp)
    val wideBottomBarAlwaysCentered = settings.wideBottomBarAlwaysCentered
    val autoCenterNarrowDualPaneBottomBar =
        shouldAutoCenterNarrowDualPaneBottomBar(listPaneWidth.value)
    val liftBottomBar = dualPane && paneOpen && (
        wideBottomBarAlwaysCentered || autoCenterNarrowDualPaneBottomBar
        )
    val bottomBarPlacement = resolveDualPaneBottomBarPlacement(
        dualPaneLayout = dualPane && paneOpen,
        topRightPaneRoute = paneEntry?.route,
        alwaysCentered = wideBottomBarAlwaysCentered,
        leftPaneWidthDp = listPaneWidth.value,
    )
    val dualPaneBackdrop = if (liftBottomBar) rememberGlassBackdrop() else null
    val dualPaneBottomBarHost = remember { DualPaneBottomBarHost() }
    val rightPaneBottomBarClearance = if (
        liftBottomBar && bottomBarPlacement == DualPaneBottomBarPlacement.WindowCenter
    ) {
        if (dualPaneBottomBarHost.barHeightPx > 0) {
            with(density) { dualPaneBottomBarHost.barHeightPx.toDp() }
        } else {
            80.dp
        }
    } else {
        0.dp
    }
    val rootHasWork = navigator.stack.size > 1 || navigator.mainBackAvailable
    val usePredictiveOverlay = predictiveBack && (pageOverlay != null || imageOverlay != null || paneEntry == null)
    val currentPaneEntry by rememberUpdatedState(paneEntry)
    val currentPaneEntries by rememberUpdatedState(paneEntries)
    val expandOriginVisibility = remember(navigator, leavingEntries) {
        ExpandOriginVisibility(
            stack = navigator.stack,
            leavingEntries = leavingEntries,
            paneEntry = { currentPaneEntry },
            isPaneEntry = { entry -> currentPaneEntries.contains(entry) },
        )
    }

    suspend fun handlePredictiveBack(progress: Flow<BackEventCompat>) {
        // 新返回手势到来时立刻快进之前的收尾/退场，但不提前锁死当前页的进场进度，保留预测性返回缩回。
        fastForwardOngoingAnimations(includeEntering = false)

        if (navigator.stack.size <= 1) {
            resetGesture()
            // Nothing to preview: back returns the main screen to its first tab, and that does
            // not happen until the gesture is released. The 主页 tab is not this branch — the
            // handler is off there, so the system owns the gesture.
            try {
                progress.collect { }
            } catch (_: CancellationException) {
                return
            }
            val justPopped = System.currentTimeMillis() - navigator.lastPopTime < 350L
            if (!justPopped) {
                // The tab switch is the expected path. moveTaskToBack only covers a stale
                // registration — the tab changed under a gesture that was already running.
                if (navigator.onMainBack?.invoke() != true) (context as? Activity)?.moveTaskToBack(true)
            }
            return
        }
        val run = ++gestureRun
        val top = navigator.stack.last()
        val trackFinger = when {
            top.route is Route.ImageView -> predictiveBackImageFling
            top.shrinksToOrigin() -> predictiveBackCardFling
            else -> false
        }
        val dragTracker = if (trackFinger) PredictiveDragTracker() else null
        gestureEntry = top
        gestureOffset = Offset.Zero
        var committed = false
        try {
            // 手势结束时系统会补一个进度为 1 的终止事件；直接跟随会在一帧内把画面压到终点，
            // 收尾时已没有可动画的剩余距离，看起来就是「点了返回、画面直接消失」。
            // 因此终止事件不跟随，保留最后一次真实进度，把剩下的距离交给收场动画补完。
            progress.collect { event ->
                val value = (1f - event.progress).coerceIn(0f, 1f)
                if (value > 0.02f) {
                    gestureProgress = value
                }
                if (dragTracker != null) {
                    gestureOffset = dragTracker.record(event) * DragFollowFactor
                }
            }
            committed = true
            // 松手确认返回后立即出栈：通过 exitStartProgress 从当前手势位置平滑接力退场，同时
            // LeavingPage 立即启用 OutOfReach，底层页面当下即可滚动、点击或再次触发返回。
            val remaining = gestureProgress.coerceIn(0f, 1f)
            val commitOffset = if (trackFinger) gestureOffset else Offset.Zero
            val commitVelocity = if (dragTracker != null) {
                dragTracker.velocityPxPerSec(MaxPredictiveFlingSpeedDp * densityPx) * DragFollowFactor
            } else {
                Offset.Zero
            }
            val below = navigator.stack.getOrNull(navigator.stack.lastIndex - 1)
            if (below?.route == Route.Main && !top.returnScrolled && appBarBounds.bottom > 0f) {
                top.returnScrolled = true
                scope.launch {
                    alignCardBelowBar(top.origin) { barClearBottom(Route.Main) }
                }
            }
            val handedOffImageFlight = (remaining > 0.01f || commitOffset != Offset.Zero) &&
                top.route is Route.ImageView &&
                imageOrigins.onCommitBack?.invoke(remaining, commitOffset, commitVelocity) {
                    top.exitStartProgress = remaining
                    top.previewed = true
                    resetGesture()
                    if (navigator.stack.lastOrNull() === top) {
                        navigator.pop()
                    }
                } == true
            if (!handedOffImageFlight) {
                top.exitStartProgress = remaining
                top.exitStartOffset = if (trackFinger) commitOffset else Offset.Zero
                top.exitStartVelocity = if (trackFinger) commitVelocity else Offset.Zero
                top.previewed = remaining <= 0.01f && commitOffset == Offset.Zero
                resetGesture()
                if (navigator.stack.lastOrNull() === top) {
                    navigator.pop()
                }
            }
        } catch (e: CancellationException) {
            if (!committed) {
                // Released early: the page eases back under the finger — unless a later callback
                // has already taken the gesture over, in which case easing back would fight it.
                val startProgress = gestureProgress
                val startOffset = gestureOffset
                settleJob = scope.launch {
                    withFrameNanos { }
                    if (run != gestureRun) return@launch
                    animate(0f, 1f, animationSpec = tween(GestureSettleMillis)) { t, _ ->
                        gestureProgress = lerp(startProgress, 1f, t)
                        gestureOffset = Offset(lerp(startOffset.x, 0f, t), lerp(startOffset.y, 0f, t))
                    }
                    if (gestureEntry === top) {
                        resetGesture()
                    }
                }
                return
            }
        } finally {
            if (gestureEntry === top) {
                resetGesture()
            }
        }
    }

    fun handleImmediateBack() {
        val top = navigator.stack.lastOrNull()
        val handled = top != null &&
            top.route is Route.ImageView &&
            imageOrigins.onCommitBack?.invoke(1f, Offset.Zero, Offset.Zero) { navigator.popImmediate() } == true
        if (handled) return
        if (paneEntry != null || navigator.stack.size > 1) {
            navigator.pop()
        } else if (navigator.onMainBack?.invoke() != true) {
            (context as? Activity)?.moveTaskToBack(true)
        }
    }

    val currentPredictiveEnabled by rememberUpdatedState(usePredictiveOverlay)
    val currentPredictiveBack by rememberUpdatedState(::handlePredictiveBack)
    val currentImmediateBack by rememberUpdatedState(::handleImmediateBack)
    val overlayBackHandler = remember {
        OverlayBackHandler(
            predictiveEnabled = { currentPredictiveEnabled },
            onPredictiveBack = { progress -> currentPredictiveBack(progress) },
            onImmediateBack = { currentImmediateBack() },
        )
    }

    CompositionLocalProvider(
        LocalNavigator provides navigator,
        LocalScreenConfig provides screenConfig,
        LocalActiveDivisionGap provides null,
        LocalImageOrigins provides imageOrigins,
        LocalExpandOriginVisibility provides expandOriginVisibility,
        LocalAppBarBounds provides appBarBounds,
        LocalOverlayBackHandler provides overlayBackHandler,
    ) {
        // One collector for the host's lifetime: a link is opened against whichever page is on top
        // when it arrives, and recomposition does not restart the collection and replay it.
        LaunchedEffect(deepLinks, navigator, context, openInBrowser) {
            deepLinks.collect { url -> openCoolapkLink(context, navigator, url, "", openInBrowser) }
        }

        // Pane entries pop directly with no full-screen swipe overlay; fullscreen overlays keep
        // predictive back active so they still follow the finger and reveal the split underneath.
        BackHandler(enabled = (paneEntry != null && pageOverlay == null && imageOverlay == null) || (!predictiveBack && rootHasWork)) {
            handleImmediateBack()
        }

        PredictiveBackHandler(enabled = usePredictiveOverlay && rootHasWork) { progress ->
            handlePredictiveBack(progress)
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(COUITheme.colorScheme.surface)
                .onPlaced {
                    rootHost = it
                    expandOriginVisibility.hostWidthPx = it.size.width.toFloat()
                }
                // 非消费式全局输入监听：任意新点击或按下时立刻快进旧动画，不影响滑动穿透与正常点击事件。
                .pointerInput(expandOriginVisibility) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (settleJob?.isActive == true) {
                            settleJob?.cancel()
                            settleJob = null
                            resetGesture()
                        }
                        var isTap = true
                        val pointer = down.id
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == pointer } ?: event.changes.firstOrNull()
                            if (change == null) break
                            if (!change.pressed) {
                                if (isTap) {
                                    fastForwardOngoingAnimations(includeEntering = true)
                                }
                                break
                            }
                            if (isTap && (change.position - down.position).getDistance() > touchSlop) {
                                isTap = false
                            }
                            if (!isTap) {
                                settleLeavingCardExpands(leavingEntries, lastCardOverlay, navigator.stack)
                            }
                        }
                    }
                },
        ) {
            fun activeOverlayEntry(): BackStackEntry? =
                resolveSplitNavLayers(navigator.stack, currentDualPane).pageOverlay
            fun activeLeavingSlide(): BackStackEntry? =
                leavingEntries.lastOrNull { it.popped && !it.shrinksToOrigin() && !it.previewed && !it.fastForwarded }
            fun activeLeavingCardExpand(): BackStackEntry? =
                leavingEntries.lastOrNull { it.popped && it.isCardExpandRoute() && !it.previewed && !it.fastForwarded }

            // 卡片展开/缩回过渡的独立背景子弹簧通道（模糊 + 冷灰蓝 ColorMix 遮罩 + 0.90x 向内缩放）。
            val activeCardOverlay = pageOverlay?.takeIf { it.isCardExpandRoute() }
            val pendingPoppedCard = lastCardOverlay?.takeIf {
                it.popped && !it.previewed && !it.fastForwarded && !navigator.stack.contains(it)
            }
            fun currentLeavingCardExpand(): BackStackEntry? =
                activeLeavingCardExpand() ?: pendingPoppedCard
            val leavingCardExpand = currentLeavingCardExpand()
            SideEffect { lastCardOverlay = activeCardOverlay }
            val cardBackdropAnim = remember { Animatable(0f) }
            var cardBackdropTailEntry by remember { mutableStateOf<BackStackEntry?>(null) }
            var backdropCommitSnapped by remember(leavingCardExpand) { mutableStateOf(false) }

            LaunchedEffect(activeCardOverlay, leavingCardExpand, wide) {
                when {
                    leavingCardExpand != null -> {
                        cardBackdropTailEntry = navigator.stack.lastOrNull()
                        val start = minOf(cardBackdropAnim.value, leavingCardExpand.exitStartProgress)
                        cardBackdropAnim.snapTo(start)
                        backdropCommitSnapped = true
                        cardBackdropAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = CardExpandTransitionDefaults.backdropCloseSpringSpec(largeScreen = wide),
                        )
                        cardBackdropTailEntry = null
                    }
                    activeCardOverlay != null -> {
                        val wasOpened = activeCardOverlay.cardBackdropOpened
                        activeCardOverlay.cardBackdropOpened = true
                        cardBackdropTailEntry = null
                        backdropCommitSnapped = false
                        if (wasOpened || activeCardOverlay.enterFastForward) {
                            cardBackdropAnim.snapTo(1f)
                        } else {
                            cardBackdropAnim.snapTo(0f)
                            cardBackdropAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = CardExpandTransitionDefaults.backdropOpenSpringSpec(largeScreen = wide),
                            )
                        }
                    }
                    else -> {
                        cardBackdropTailEntry = null
                        backdropCommitSnapped = false
                        cardBackdropAnim.snapTo(0f)
                    }
                }
            }
            LaunchedEffect(activeCardOverlay, activeCardOverlay?.enterFastForward) {
                if (activeCardOverlay != null && activeCardOverlay.enterFastForward && leavingCardExpand == null) {
                    cardBackdropAnim.snapTo(1f)
                }
            }

            fun BackStackEntry.cardExpandParent(): BackStackEntry? {
                val index = navigator.stack.indexOf(this)
                return if (index > 0) navigator.stack[index - 1] else origin?.page
            }

            fun cardExpandBackdropProgress(): Float {
                val currentLeaving = currentLeavingCardExpand()
                val animValue = when {
                    currentLeaving != null && !backdropCommitSnapped ->
                        minOf(cardBackdropAnim.value, currentLeaving.exitStartProgress)
                    else -> cardBackdropAnim.value
                }
                val currentGesture = gestureEntry?.takeIf { revealing && it.isCardExpandRoute() }
                return if (currentGesture != null) minOf(animValue, gestureProgress) else animValue
            }

            fun isCardExpandBackdropActiveFor(hostEntry: BackStackEntry?): Boolean {
                if (hostEntry == null || currentPaneEntry != null) return false
                if (hostEntry === navigator.stack.firstOrNull() &&
                    appBarBounds.returningCard != null &&
                    cardExpandBackdropProgress() <= 0.02f
                ) {
                    return false
                }
                val currentGesture = gestureEntry?.takeIf { revealing && it.isCardExpandRoute() }
                if (currentGesture != null) {
                    return currentGesture.cardExpandParent() === hostEntry
                }
                val currentLeaving = currentLeavingCardExpand()
                if (currentLeaving != null) {
                    return navigator.stack.lastOrNull() === hostEntry
                }
                val currentOverlay = activeOverlayEntry()?.takeIf { it.isCardExpandRoute() }
                if (currentOverlay != null && currentOverlay.cardExpandParent() === hostEntry) {
                    return (currentOverlay.cardEnterProgress?.invoke() ?: 1f) < 1f
                }
                return cardBackdropTailEntry === hostEntry &&
                    cardBackdropAnim.value > CardExpandTransitionDefaults.BACKDROP_SCRIM_THRESHOLD_ALPHA
            }
            fun isMainOccluded(): Boolean {
                val mainEntry = navigator.stack.firstOrNull()
                val tailOnMain = cardBackdropTailEntry === mainEntry &&
                    cardBackdropAnim.value > CardExpandTransitionDefaults.BACKDROP_SCRIM_THRESHOLD_ALPHA
                val leavingCardOnMain = currentLeavingCardExpand()?.let {
                    it.cardExpandParent() === mainEntry
                } == true
                return isMainScreenOccluded(
                    paneEntry = currentPaneEntry,
                    activePage = activeOverlayEntry(),
                    stackSize = navigator.stack.size,
                    gestureEntry = gestureEntry,
                    revealing = revealing,
                    hasLeavingSlide = activeLeavingSlide() != null,
                    hasLeavingCardExpand = leavingCardOnMain,
                    cardBackdropTailOnMain = tailOnMain,
                )
            }
            fun isSplitCoveredByFullscreen(): Boolean {
                val activeOverlay = activeOverlayEntry() ?: return false
                if (!activeOverlay.shown) return false
                if (gestureEntry === activeOverlay && revealing) return false
                if (activeLeavingSlide() != null || currentLeavingCardExpand() != null) return false
                if (!activeOverlay.shrinksToOrigin()) {
                    val slideProgress = activeOverlay.slideEnterProgress?.invoke() ?: return false
                    if (slideProgress < 1f) return false
                }
                if (activeOverlay.isCardExpandRoute()) {
                    val cardProgress = activeOverlay.cardEnterProgress?.invoke() ?: return false
                    if (cardProgress < 1f) return false
                }
                return true
            }
            val fullscreenCoversBelow by remember(navigator, dualPane) {
                derivedStateOf { isSplitCoveredByFullscreen() }
            }
            val recordDualPaneBackdrop = liftBottomBar &&
                bottomBarPlacement == DualPaneBottomBarPlacement.WindowCenter &&
                !fullscreenCoversBelow
            Row(Modifier.fillMaxSize().glassSource(if (recordDualPaneBackdrop) dualPaneBackdrop else null)) {
                // The list keeps its composition even when the reader hides it, so its scroll
                // position and tabs are still there when it comes back; at zero width it also
                // stops taking touches.
                Box(
                    Modifier
                        .then(
                            when {
                                paneEntry == null -> Modifier.fillMaxWidth()
                                !paneOpen -> Modifier.width(0.dp)
                                else -> Modifier.weight(ListPaneWeight)
                            },
                        )
                        .fillMaxHeight()
                        .backRevealScrim(
                            effect = backRevealEffect,
                            active = {
                                val activeOverlay = activeOverlayEntry()
                                val gesturedSlide = gestureEntry?.takeIf { revealing && !it.shrinksToOrigin() }
                                val leavingSlide = activeLeavingSlide()
                                when {
                                    gesturedSlide != null -> navigator.stack.size == 2
                                    activeOverlay == null -> leavingSlide != null
                                    else -> navigator.stack.size == 2 && !activeOverlay.shrinksToOrigin() &&
                                        (activeOverlay.slideEnterProgress?.invoke() ?: 1f) < 1f
                                }
                            },
                            backProgress = {
                                val activeOverlay = activeOverlayEntry()
                                val gesturedSlide = gestureEntry?.takeIf { revealing && !it.shrinksToOrigin() }
                                val leavingSlide = activeLeavingSlide()
                                when {
                                    gesturedSlide != null -> 1f - gestureProgress
                                    activeOverlay == null -> leavingSlide?.slideExitBackProgress?.invoke() ?: 1f
                                    else -> 1f - (activeOverlay.slideEnterProgress?.invoke() ?: 1f)
                                }
                            },
                        )
                        .backRevealCardBackdrop(
                            effect = backRevealEffect,
                            active = { isCardExpandBackdropActiveFor(navigator.stack.firstOrNull()) },
                            progress = { cardExpandBackdropProgress() },
                        )
                        .drawWithContent {
                            if (!isMainOccluded()) drawContent()
                        },
                ) {
                    CompositionLocalProvider(
                        LocalCurrentBackStackEntry provides navigator.stack.firstOrNull(),
                        LocalNavigator provides mainPaneNav,
                        LocalDualPaneBottomBarHost provides if (liftBottomBar) dualPaneBottomBarHost else null,
                    ) {
                        MainScreen(coveredByOverlay = pageOverlay != null || imageOverlay != null)
                    }
                }
                if (paneOpen) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(COUITheme.colorScheme.dividerLine),
                    )
                    Box(Modifier.weight(DetailPaneWeight).fillMaxHeight()) {
                        AnimatedContent(
                            targetState = paneEntry,
                            contentKey = { it },
                            transitionSpec = {
                                fadeIn(tween(PaneSwapFadeMillis, easing = LinearEasing)) togetherWith
                                    fadeOut(tween(PaneSwapFadeMillis, easing = LinearEasing))
                            },
                            label = "detailPane",
                            modifier = Modifier.fillMaxSize(),
                        ) { activePane ->
                            if (activePane != null) {
                                CompositionLocalProvider(
                                    LocalReadingSidebar provides readingSidebar,
                                    LocalInDetailPane provides true,
                                    LocalDualPaneBottomBarClearance provides rightPaneBottomBarClearance,
                                    LocalNavigator provides navigator,
                                    LocalCurrentBackStackEntry provides activePane,
                                ) {
                                    PaneRoute(activePane)
                                }
                            }
                        }
                    }
                }
            }

            if (liftBottomBar) {
                DualPaneBottomBarOverlay(
                    host = dualPaneBottomBarHost,
                    placement = bottomBarPlacement,
                    windowWidth = windowWidth,
                    listPaneWidth = listPaneWidth,
                    backdrop = dualPaneBackdrop,
                    hiddenByFullscreen = { fullscreenCoversBelow },
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }

            // The page under the top one is drawn while a gesture is pulling the top non-image page away;
            // when the main screen is underneath it is already composed above, and an image viewer sits
            // above the live page directly without cloning it.
            val below = if (gestureEntry != null && revealing && gestureEntry?.route !is Route.ImageView) {
                navigator.stack.getOrNull(navigator.stack.lastIndex - 1)
            } else {
                null
            }
            if (below != null && below !== navigator.stack.firstOrNull()) {
                RevealedRoute(
                    entry = below,
                    modifier = Modifier
                        .backRevealScrim(
                            effect = backRevealEffect,
                            active = { gestureEntry != null && revealing && gestureEntry?.shrinksToOrigin() == false },
                            backProgress = { 1f - gestureProgress },
                        )
                        .backRevealCardBackdrop(
                            effect = backRevealEffect,
                            active = { isCardExpandBackdropActiveFor(below) },
                            progress = { cardExpandBackdropProgress() },
                        ),
                )
            }

            // A page in the pane is already on screen beside the list; sliding it in as well would
            // cover the very list it is meant to sit next to.
            AnimatedContent(
                targetState = pageOverlay,
                transitionSpec = {
                    val popped = initialState?.takeIf { it.popped }
                    // A row that sat under the bar is brought out from under it before the shrink
                    // settles, so the returned card shows its header instead of staying hidden.
                    if (popped?.shrinksToOrigin() == true && !popped.returnScrolled) {
                        val covered = navigator.stack.lastOrNull()
                        val origin = popped.origin
                        val barBottom = covered?.let { barClearBottom(it.route) } ?: 0f
                        if (covered != null && origin != null && barBottom > 0f) {
                            popped.returnScrolled = true
                            if (covered.route == Route.Main) {
                                // The main tabs stay composed under the pop, so their list is
                                // right there to be moved.
                                scope.launch {
                                    alignCardBelowBar(origin) { barClearBottom(Route.Main) }
                                }
                            } else {
                                // A page with its own bar is rebuilt for this return. Its list
                                // restores the position it had when the row was tapped, so work
                                // out where that list must start to clear the bar and hand the
                                // row a jump target instead of scrolling after it is on screen.
                                origin.rowKey?.let { rowKey ->
                                    val cardTop = origin.lastBounds?.top ?: 0f
                                    val target = origin.listState?.let { list ->
                                        appBarBounds.listScrollTarget(list, cardTop, barBottom)
                                    }
                                    appBarBounds.requestReturn(rowKey, target) {
                                        barClearBottom(covered.route)
                                    }
                                }
                            }
                        }
                    }
                    val pushed = targetState?.takeIf { popped == null }
                    // A row opened from under the bar is moved clear while the opening page still
                    // covers the list. The page that owns the row leaves composition when the open
                    // animation ends, so waiting for the return would mean scrolling a list the
                    // user can already see.
                    if (pushed?.growsFromOrigin() == true && !pushed.alignScheduled) {
                        pushed.alignScheduled = true
                        val covered = navigator.stack.getOrNull(navigator.stack.lastIndex - 1)
                        val origin = pushed.origin
                        if (covered != null && origin != null) {
                            scope.launch {
                                delay(OpenCoverMillis)
                                alignCardBelowBar(origin) { barClearBottom(covered.route) }
                            }
                        }
                    }
                    val transform = when {
                        // A gesture already carried this page away; animating it again would double it.
                        popped?.previewed == true ->
                            EnterTransition.None togetherWith ExitTransition.None
                        // The page draws its own growth; the page under it keeps drawing until the
                        // growth ends, so its row can still be moved while the open page covers it.
                        pushed?.growsFromOrigin() == true ->
                            EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
                        // The popped page draws its own shrink; the list under it is already in
                        // place, so nothing has to stay composed for it.
                        popped?.shrinksToOrigin() == true ->
                            EnterTransition.None togetherWith ExitTransition.None
                        // Predictive back committed on slide route: underlying page is already shown
                        // cleanly by RevealedRoute/state, slide only the leaving card the rest of the way.
                        popped != null && popped.exitStartProgress < 1f -> {
                            val duration = (RouteSlideMillis * popped.exitStartProgress).roundToInt().coerceAtLeast(1)
                            EnterTransition.None togetherWith
                                slideOutHorizontally(tween(duration, easing = LinearEasing)) { 0 }
                        }
                        popped == null ->
                            // The whole page slides in from the right edge, fully opaque; the page
                            // under it trails a quarter of the width, as the system's card stack
                            // does. No fade: one card simply slides over another.
                            slideInHorizontally(tween(RouteSlideMillis, easing = ExpandEasing)) { it } togetherWith
                                slideOutHorizontally(tween(RouteSlideMillis, easing = ExpandEasing)) {
                                    -it / RouteParallaxDivisor
                                }
                        else ->
                            slideInHorizontally(tween(RouteSlideMillis, easing = ExpandEasing)) {
                                -it / RouteParallaxDivisor
                            } togetherWith
                                slideOutHorizontally(tween(RouteSlideMillis, easing = ExpandEasing)) { it }
                    }
                    // Every page fills the screen, so the default size animation only ever grew the
                    // first page out of a zero-sized box at the top-left corner.
                    transform.using(null).apply { targetContentZIndex = targetState?.zIndex ?: 0f }
                },
                label = "route",
            ) { entry ->
                // Keyed by the entry so a page keeps the same saveable-state keys whichever
                // composition renders it — the top slot here, or the reveal below.
                if (entry != null) key(entry) {
                    DisposableEffect(entry) {
                        entry.attach()
                        onDispose { entry.detach() }
                    }
                    val grows = remember(entry) { entry.growsFromOrigin() }
                    val isCardExpand = remember(entry) { entry.isCardExpandRoute() }
                    val slidesIn = remember(entry) { !entry.shown && !entry.shrinksToOrigin() }
                    // A page that grows out of a row draws its own frame shape; every other page
                    // slides as a rounded card.
                    val slides = !grows
                    SideEffect { entry.shown = true }
                    fun target(state: EnterExitState): Float =
                        when (state) {
                            EnterExitState.PreEnter -> if (grows) 0f else 1f
                            EnterExitState.Visible -> 1f
                            EnterExitState.PostExit -> if (entry.popped && entry.shrinksToOrigin()) 0f else 1f
                        }
                    val progress = transition.animateFloat(
                        transitionSpec = {
                            when {
                                targetState == EnterExitState.PostExit && (entry.previewed || entry.fastForwarded) -> snap()
                                targetState == EnterExitState.Visible && (entry.shown || entry.enterFastForward) -> snap()
                                isCardExpand && targetState == EnterExitState.Visible && grows ->
                                    CardExpandTransitionDefaults.openSpringSpec(largeScreen = wide)
                                isCardExpand && targetState == EnterExitState.PostExit ->
                                    ExpandReturnSpringSpec
                                targetState == EnterExitState.PostExit ->
                                    tween(exitExpandDuration(entry), easing = ExpandEasing)
                                else -> tween(ExpandDurationMillis, easing = ExpandEasing)
                            }
                        },
                        label = "expand",
                    ) { target(it) }
                    val fade = transition.animateFloat(
                        transitionSpec = {
                            val duration = when {
                                targetState == EnterExitState.PostExit && (entry.previewed || entry.fastForwarded) -> 0
                                targetState == EnterExitState.PostExit -> exitExpandDuration(entry)
                                else -> ExpandDurationMillis
                            }
                            tween(duration, easing = LinearEasing)
                        },
                        label = "expand-fade",
                    ) { target(it) }
                    val slideCommit = transition.animateFloat(
                        transitionSpec = {
                            val duration = when {
                                targetState == EnterExitState.PostExit && (entry.previewed || entry.fastForwarded) -> 0
                                targetState == EnterExitState.PostExit && !entry.shrinksToOrigin() ->
                                    (RouteSlideMillis * entry.exitStartProgress).roundToInt().coerceAtLeast(1)
                                else -> 0
                            }
                            tween(duration, easing = ExpandEasing)
                        },
                        label = "slide-commit",
                    ) { state ->
                        if (state == EnterExitState.PostExit && entry.popped && !entry.shrinksToOrigin()) 0f else 1f
                    }
                    val slideEnterScrim = transition.animateFloat(
                        transitionSpec = {
                            val duration = if (targetState == EnterExitState.Visible && slidesIn && !entry.enterFastForward) {
                                RouteSlideMillis
                            } else {
                                0
                            }
                            tween(duration, easing = ExpandEasing)
                        },
                        label = "slide-enter-scrim",
                    ) { state ->
                        if (state == EnterExitState.PreEnter && slidesIn) 0f else 1f
                    }
                    val exitBackProgressReader: () -> Float = remember(entry, slideCommit) {
                        { 1f - slideCommit.value * entry.exitStartProgress }
                    }
                    val enterProgressReader: () -> Float = remember(entry, slideEnterScrim, transition, slidesIn) {
                        {
                            // PreEnter also covers the frame the push lands on, before the slide's
                            // first animated frame: the page is still entirely off-screen there, so
                            // the host must keep drawing the page underneath. Requiring
                            // transition.isRunning dropped exactly that frame — the transition had
                            // not started yet — and one blank surface frame showed after the tap.
                            if (slidesIn && !entry.enterFastForward && !entry.popped &&
                                transition.currentState == EnterExitState.PreEnter
                            ) {
                                slideEnterScrim.value
                            } else {
                                1f
                            }
                        }
                    }
                    val cardEnterProgressReader: () -> Float = remember(entry, progress, transition, grows, isCardExpand) {
                        {
                            // Same as the slide reader above: the push lands on a PreEnter frame
                            // before the transition starts running. Requiring isRunning reported 1f
                            // there, the host took the card as already covering the screen and
                            // dropped the whole list for one frame, leaving the card alone on grey.
                            if (isCardExpand && grows && !entry.enterFastForward && !entry.popped &&
                                transition.currentState == EnterExitState.PreEnter &&
                                transition.targetState == EnterExitState.Visible
                            ) {
                                progress.value
                            } else {
                                1f
                            }
                        }
                    }
                    SideEffect {
                        entry.slideExitBackProgress = exitBackProgressReader
                        entry.slideEnterProgress = enterProgressReader
                        entry.cardEnterProgress = cardEnterProgressReader
                    }
                    val previewing = gestureEntry === entry
                    val entryGesture = if (previewing) gesture else SettledGesture
                    val entryGestureOffset = if (previewing) gestureOffsetReader else SettledGestureOffset
                    val commitOffsetAnim = remember(entry) { Animatable(Offset.Zero, Offset.VectorConverter) }
                    var commitOffsetSnapped by remember(entry) { mutableStateOf(false) }
                    val poppedOriginExit = entry.popped && entry.shrinksToOrigin() && entry.route !is Route.ImageView
                    LaunchedEffect(poppedOriginExit, entry.fastForwarded) {
                        if (!poppedOriginExit) return@LaunchedEffect
                        if (entry.previewed || entry.fastForwarded) {
                            commitOffsetAnim.snapTo(Offset.Zero)
                            commitOffsetSnapped = true
                            return@LaunchedEffect
                        }
                        commitOffsetAnim.snapTo(entry.exitStartOffset)
                        commitOffsetSnapped = true
                        if (entry.exitStartOffset != Offset.Zero || entry.exitStartVelocity != Offset.Zero) {
                            commitOffsetAnim.animateTo(
                                targetValue = Offset.Zero,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 700f,
                                    visibilityThreshold = Offset(0.5f, 0.5f),
                                ),
                                initialVelocity = entry.exitStartVelocity,
                            )
                        }
                    }
                    LaunchedEffect(entry, transition.currentState, transition.isRunning) {
                        if (transition.currentState == EnterExitState.Visible && !transition.isRunning) {
                            entry.enterFastForward = false
                        }
                    }
                    val pageProgress: () -> Float = remember(progress, entryGesture, entry) {
                        {
                            // Always read progress.value so layer/draw modifiers remain subscribed
                            // across enter fast-forwards and fire every exit frame when popped.
                            val animProgress = progress.value
                            val baseProgress = if (!entry.popped && entry.enterFastForward) 1f else animProgress
                            when {
                                entry.previewed || (entry.popped && entry.fastForwarded) -> 0f
                                entry.popped && entry.shrinksToOrigin() ->
                                    minOf(animProgress * entry.exitStartProgress, entryGesture())
                                else -> minOf(baseProgress, entryGesture())
                            }
                        }
                    }
                    val pageFade: () -> Float = remember(fade, entryGesture, entry) {
                        {
                            val animFade = fade.value
                            val baseFade = if (!entry.popped && entry.enterFastForward) 1f else animFade
                            when {
                                entry.previewed || (entry.popped && entry.fastForwarded) -> 0f
                                entry.popped && entry.shrinksToOrigin() ->
                                    minOf(animFade * entry.exitStartProgress, entryGesture())
                                else -> minOf(baseFade, entryGesture())
                            }
                        }
                    }
                    val pageOffset: () -> Offset = remember(entry, entryGestureOffset, commitOffsetAnim) {
                        {
                            when {
                                entry.previewed || (entry.popped && entry.fastForwarded) -> Offset.Zero
                                entry.popped && entry.shrinksToOrigin() && entry.route !is Route.ImageView ->
                                    if (commitOffsetSnapped) commitOffsetAnim.value else entry.exitStartOffset
                                else -> entryGestureOffset()
                            }
                        }
                    }
                    val poppedCardExit = entry.popped && entry.isCardExpandRoute() &&
                        !entry.previewed && !entry.fastForwarded && !entry.exitSettled
                    LaunchedEffect(entry, poppedCardExit, expandOriginVisibility) {
                        if (!poppedCardExit) return@LaunchedEffect
                        val origin = entry.origin ?: return@LaunchedEffect
                        var sawLiveOrigin = expandOriginVisibility.resolveLive(origin) != null
                        while (true) {
                            withFrameNanos { }
                            if (entry.previewed || entry.fastForwarded || entry.exitSettled) break
                            val live = expandOriginVisibility.resolveLive(origin)
                            if (live != null) {
                                sawLiveOrigin = true
                            } else if (sawLiveOrigin) {
                                // Target card scrolled out of the viewport and recycled; hand over immediately
                                // instead of freezing a ghost card at stale lastBounds.
                                entry.exitSettled = true
                                break
                            }
                            if (transition.targetState == EnterExitState.PostExit &&
                                !transition.isRunning &&
                                pageOffset().getDistance() <= CardExitSettleOffsetPx
                            ) {
                                entry.exitSettled = true
                                break
                            }
                        }
                    }
                    val routeTransition = remember(transition, pageProgress, entryGesture, pageOffset) {
                        RouteTransition(
                            progress = pageProgress,
                            exiting = { transition.targetState == EnterExitState.PostExit || entryGesture() < 1f },
                            offset = pageOffset,
                        )
                    }
                    val saveableState = remember(entry) { SaveableStateRegistry(entry.savedState) { true } }
                    CompositionLocalProvider(
                        LocalViewModelStoreOwner provides entry,
                        LocalSaveableStateRegistry provides saveableState,
                        LocalRouteTransition provides routeTransition,
                        LocalPageMemory provides entry.memory,
                        LocalCurrentBackStackEntry provides entry,
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = when {
                                        entry.previewed || (entry.popped && entry.fastForwarded) -> 1f
                                        previewing && !entry.shrinksToOrigin() -> 1f - entryGesture()
                                        entry.popped && !entry.shrinksToOrigin() && entry.exitStartProgress < 1f ->
                                            1f - slideCommit.value * entry.exitStartProgress
                                        else -> 0f
                                    }
                                    translationX = p * size.width
                                    alpha = if (entry.popped && (entry.fastForwarded || entry.exitSettled)) 0f else 1f
                                    val isSliding = slides && (
                                        transition.currentState != transition.targetState ||
                                            transition.isRunning ||
                                            previewing ||
                                            (entry.popped && !entry.fastForwarded && !entry.exitSettled)
                                        )
                                    if (!isSliding) {
                                        shape = androidx.compose.ui.graphics.RectangleShape
                                        clip = false
                                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Auto
                                    } else if (gpuSlideCornerMask != null && screenCornerRadius > 0.dp && canUseGpuExpandMask(size)) {
                                        shape = androidx.compose.ui.graphics.RectangleShape
                                        clip = false
                                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                                    } else {
                                        shape = slideShape
                                        clip = true
                                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Auto
                                    }
                                }
                                .drawWithContent {
                                    drawContent()
                                    val isSliding = slides && (
                                        transition.currentState != transition.targetState ||
                                            transition.isRunning ||
                                            previewing ||
                                            (entry.popped && !entry.fastForwarded && !entry.exitSettled)
                                        )
                                    if (isSliding &&
                                        gpuSlideCornerMask != null &&
                                        screenCornerRadius > 0.dp &&
                                        canUseGpuExpandMask(size) &&
                                        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                                    ) {
                                        gpuSlideCornerMask.drawCorners(
                                            canvas = drawContext.canvas,
                                            width = size.width,
                                            height = size.height,
                                            rawRadiusPx = screenCornerRadius.toPx(),
                                        )
                                    }
                                }
                                .backRevealScrim(
                                    effect = backRevealEffect,
                                    active = {
                                        val activeOverlay = activeOverlayEntry()
                                        val leavingSlide = activeLeavingSlide()
                                        when {
                                            entry.popped -> false
                                            entry === activeOverlay -> leavingSlide != null
                                            activeOverlay != null && !activeOverlay.shrinksToOrigin() ->
                                                (activeOverlay.slideEnterProgress?.invoke() ?: 1f) < 1f
                                            else -> false
                                        }
                                    },
                                    backProgress = {
                                        val activeOverlay = activeOverlayEntry()
                                        val leavingSlide = activeLeavingSlide()
                                        when {
                                            entry === activeOverlay -> leavingSlide?.slideExitBackProgress?.invoke() ?: 1f
                                            activeOverlay != null -> 1f - (activeOverlay.slideEnterProgress?.invoke() ?: 1f)
                                            else -> 1f
                                        }
                                    },
                                )
                                .backRevealCardBackdrop(
                                    effect = backRevealEffect,
                                    active = { !entry.popped && isCardExpandBackdropActiveFor(entry) },
                                    progress = { cardExpandBackdropProgress() },
                                ),
                        ) {
                            ExpandFrame(
                                origin = entry.origin,
                                progress = pageProgress,
                                fade = pageFade,
                                offset = pageOffset,
                                exiting = { entry.popped || entryGesture() < 1f },
                                cropDetailCard = entry.route is Route.Feed && !wide,
                            ) {
                                // Only the active top overlay attaches to the shared ScrollToTopController;
                                // covered or exiting routes detach so they cannot hijack scroll-to-top.
                                RouteScrollToTop(active = entry === currentPageOverlay) {
                                    LeavingPage(entry, leavingEntries) {
                                        // Overlay sheets and dialogs draw in the outermost COUI Scaffold
                                        // above them. Several screens place theirs beside, not inside,
                                        // their own Scaffold, so every route gets a transparent host that
                                        // catches them.
                                        Scaffold(
                                            containerColor = Color.Transparent,
                                            contentWindowInsets = WindowInsets(0),
                                        ) {
                                            Box(Modifier.fillMaxSize()) { RouteHost(entry.route) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // After the content, so it is disposed first, while the screen's state is
                    // still registered to be saved.
                    DisposableEffect(saveableState) {
                        onDispose { entry.savedState = saveableState.performSave() }
                    }
                }
            }
            ScrollToTopBlocker(active = imageOverlay != null)
            AnimatedContent(
                targetState = imageOverlay,
                transitionSpec = {
                    val popped = initialState?.takeIf { it.popped }
                    val transform = when {
                        popped != null && !popped.previewed && !popped.fastForwarded ->
                            EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
                        else -> EnterTransition.None togetherWith ExitTransition.None
                    }
                    transform.using(null).apply { targetContentZIndex = targetState?.zIndex ?: 0f }
                },
                label = "imageOverlay",
            ) { entry ->
                if (entry != null) key(entry) {
                    DisposableEffect(entry) {
                        entry.attach()
                        onDispose { entry.detach() }
                    }
                    val leaving = !navigator.stack.contains(entry)
                    DisposableEffect(entry, leaving) {
                        if (leaving) {
                            leavingEntries.add(entry)
                            onDispose { leavingEntries.remove(entry) }
                        } else {
                            onDispose { }
                        }
                    }
                    val grows = remember(entry) { entry.growsFromOrigin() }
                    SideEffect { entry.shown = true }
                    val progress = transition.animateFloat(
                        transitionSpec = {
                            when {
                                targetState == EnterExitState.PostExit && (entry.previewed || entry.fastForwarded) -> snap()
                                targetState == EnterExitState.Visible && (entry.shown || entry.enterFastForward) -> snap()
                                targetState == EnterExitState.PostExit ->
                                    tween(exitExpandDuration(entry), easing = ExpandEasing)
                                else -> tween(ExpandDurationMillis, easing = ExpandEasing)
                            }
                        },
                        label = "image-expand",
                    ) { state ->
                        when (state) {
                            EnterExitState.PreEnter -> if (grows) 0f else 1f
                            EnterExitState.Visible -> 1f
                            EnterExitState.PostExit -> if (entry.popped) 0f else 1f
                        }
                    }
                    LaunchedEffect(entry, transition.currentState, transition.isRunning) {
                        if (transition.currentState == EnterExitState.Visible && !transition.isRunning) {
                            entry.enterFastForward = false
                        }
                    }
                    val previewing = gestureEntry === entry
                    val entryGesture = if (previewing) gesture else SettledGesture
                    val entryGestureOffset = if (previewing) gestureOffsetReader else SettledGestureOffset
                    val pageProgress: () -> Float = remember(progress, entryGesture, entry) {
                        {
                            val animProgress = progress.value
                            val baseProgress = if (!entry.popped && entry.enterFastForward) 1f else animProgress
                            when {
                                entry.previewed || (entry.popped && entry.fastForwarded) -> 0f
                                entry.popped -> minOf(animProgress * entry.exitStartProgress, entryGesture())
                                else -> minOf(baseProgress, entryGesture())
                            }
                        }
                    }
                    val commitOffsetAnim = remember(entry) { Animatable(Offset.Zero, Offset.VectorConverter) }
                    var commitOffsetSnapped by remember(entry) { mutableStateOf(false) }
                    LaunchedEffect(entry.popped, entry.fastForwarded) {
                        if (!entry.popped) return@LaunchedEffect
                        if (entry.previewed || entry.fastForwarded) {
                            commitOffsetAnim.snapTo(Offset.Zero)
                            commitOffsetSnapped = true
                            return@LaunchedEffect
                        }
                        commitOffsetAnim.snapTo(entry.exitStartOffset)
                        commitOffsetSnapped = true
                        if (entry.exitStartOffset != Offset.Zero || entry.exitStartVelocity != Offset.Zero) {
                            commitOffsetAnim.animateTo(
                                targetValue = Offset.Zero,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 700f,
                                    visibilityThreshold = Offset(0.5f, 0.5f),
                                ),
                                initialVelocity = entry.exitStartVelocity,
                            )
                        }
                    }
                    val pageOffset: () -> Offset = remember(entry, entryGestureOffset, commitOffsetAnim) {
                        {
                            when {
                                entry.previewed || (entry.popped && entry.fastForwarded) -> Offset.Zero
                                entry.popped ->
                                    if (commitOffsetSnapped) commitOffsetAnim.value else entry.exitStartOffset
                                else -> entryGestureOffset()
                            }
                        }
                    }
                    val routeTransition = remember(transition, pageProgress, entryGesture, pageOffset) {
                        RouteTransition(
                            progress = pageProgress,
                            exiting = { transition.targetState == EnterExitState.PostExit || entryGesture() < 1f },
                            offset = pageOffset,
                        )
                    }
                    val saveableState = remember(entry) { SaveableStateRegistry(entry.savedState) { true } }
                    CompositionLocalProvider(
                        LocalViewModelStoreOwner provides entry,
                        LocalSaveableStateRegistry provides saveableState,
                        LocalRouteTransition provides routeTransition,
                        LocalPageMemory provides entry.memory,
                        LocalCurrentBackStackEntry provides entry,
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = if (entry.popped && (entry.fastForwarded || entry.exitSettled)) 0f else 1f
                                },
                        ) {
                            Scaffold(
                                containerColor = Color.Transparent,
                                contentWindowInsets = WindowInsets(0),
                            ) {
                                Box(Modifier.fillMaxSize()) { RouteHost(entry.route) }
                            }
                        }
                    }
                    DisposableEffect(saveableState) {
                        onDispose { entry.savedState = saveableState.performSave() }
                    }
                }
            }
            ImageDismissOverlay(imageOrigins, rootHost)
            if (warmupSlideCorners &&
                gpuSlideCornerMask != null &&
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
            ) {
                androidx.compose.ui.layout.Layout(
                    content = {
                        Box(
                            Modifier.drawBehind {
                                drawRect(Color.White, size = Size(8f, 8f))
                                gpuSlideCornerMask.drawCorners(
                                    canvas = drawContext.canvas,
                                    width = 8f,
                                    height = 8f,
                                    rawRadiusPx = 2f,
                                )
                            },
                        )
                    },
                ) { measurables, _ ->
                    val placeable = measurables.first().measure(androidx.compose.ui.unit.Constraints.fixed(8, 8))
                    layout(0, 0) {
                        placeable.placeWithLayer(0, 0) {
                            alpha = 0.004f
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                        }
                    }
                }
            }
        }
    }
    }
}

/**
 * Predictive/immediate overlay back runner shared with descendants (like in-place search bars)
 * whose own inner back handlers sit higher in the dispatcher stack while an overlay route is open.
 */
internal class OverlayBackHandler(
    val predictiveEnabled: () -> Boolean,
    val onPredictiveBack: suspend (Flow<BackEventCompat>) -> Unit,
    val onImmediateBack: () -> Unit,
)

internal val LocalOverlayBackHandler = staticCompositionLocalOf<OverlayBackHandler?> { null }

/** The progress a page reports while no gesture is pulling it away. */
private val SettledGesture: () -> Float = { 1f }

/** The offset a page reports while no gesture is pulling it away. */
private val SettledGestureOffset: () -> Offset = { Offset.Zero }

private const val DragFollowFactor = 0.65f
private const val MaxPredictiveFlingSpeedDp = 1600f
private const val MinFlingExitDurationMillis = 260
private const val CardExitSettleThreshold = 0.003f
private const val CardExitSettleOffsetPx = 1f

private class PredictiveDragTracker {
    private data class Sample(val timeMs: Long, val pos: Offset)

    private var startTouch: Offset? = null
    private val samples = ArrayDeque<Sample>(8)

    fun record(event: BackEventCompat): Offset {
        val touch = Offset(event.touchX, event.touchY)
        // 部分设备或无触控回退首帧可能传 (0, 0)，等到首个有效坐标再锁定起点，避免首帧跳变。
        if (touch == Offset.Zero && startTouch == null) return Offset.Zero
        val start = startTouch ?: touch.also { startTouch = it }
        val timeMs = if (event.frameTimeMillis > 0L) event.frameTimeMillis else SystemClock.uptimeMillis()
        if (samples.size >= 8) samples.removeFirst()
        samples.addLast(Sample(timeMs, touch))
        return touch - start
    }

    fun velocityPxPerSec(maxSpeed: Float): Offset {
        val newest = samples.lastOrNull() ?: return Offset.Zero
        val nowMs = SystemClock.uptimeMillis()
        // 手指停顿超过 90ms 后再松手时不附带甩出惯性；先校验时钟同源再比较差值。
        if (abs(nowMs - newest.timeMs) < 5_000L && nowMs - newest.timeMs > 90L) return Offset.Zero
        val windowStart = newest.timeMs - 100L
        val oldest = samples.firstOrNull { it.timeMs >= windowStart && it !== newest } ?: samples.firstOrNull() ?: return Offset.Zero
        val dtSec = (newest.timeMs - oldest.timeMs) / 1000f
        if (dtSec <= 0.004f) return Offset.Zero
        val vel = (newest.pos - oldest.pos) / dtSec
        val speed = vel.getDistance()
        return if (speed > maxSpeed && speed > 0f) vel * (maxSpeed / speed) else vel
    }
}

/**
 * Scrolls the list that owns [origin] just enough to put the row's top below the app bar. The
 * avatar, name and device sit at the row's top, so this is the smallest move that keeps them clear
 * of the bar. Scrolling the list back down can also bring the bar's collapsible row back, which
 * moves the line down; a couple of passes settle on the line the bar actually ends at.
 */
private suspend fun alignCardBelowBar(origin: ExpandOrigin?, barBottom: () -> Float) {
    if (origin == null) return
    val scrollable: androidx.compose.foundation.gestures.ScrollableState =
        origin.listState ?: origin.staggeredGridState ?: return
    var moved = 0f
    for (pass in 0 until 4) {
        val target = barBottom()
        if (target > 0f) {
            val coordinates = origin.coordinates?.takeIf { it.isAttached }
            if (coordinates == null) {
                withFrameNanos { }
            } else {
                val delta = target - coordinates.positionInRoot().y
                if (delta > 0.5f) {
                    val consumed = -scrollable.scrollBy(-delta)
                    if (consumed > 0.5f) {
                        moved += consumed
                        withFrameNanos { }
                        withFrameNanos { }
                    } else {
                        break
                    }
                } else {
                    break
                }
            }
        }
    }
    if (moved > 0.5f) {
        origin.lastBounds = origin.lastBounds?.let {
            Rect(it.left, it.top + moved, it.right, it.bottom + moved)
        }
    }
}

/**
 * Renders the main floating bottom bar above both panes when dual-pane mode lifts it to avoid
 * squeezing into a narrow left pane or when the user enables centered wide-screen navigation.
 */
@Composable
private fun DualPaneBottomBarOverlay(
    host: DualPaneBottomBarHost,
    placement: DualPaneBottomBarPlacement,
    windowWidth: Dp,
    listPaneWidth: Dp,
    backdrop: LayerBackdrop?,
    hiddenByFullscreen: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val content = host.content ?: return
    val targetWidth = if (placement == DualPaneBottomBarPlacement.WindowCenter) {
        windowWidth
    } else {
        listPaneWidth
    }
    val animatedWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dualPaneBottomBarWidth",
    )
    val sampledBackdrop = if (placement == DualPaneBottomBarPlacement.WindowCenter) {
        backdrop
    } else {
        host.leftPaneBackdrop ?: backdrop
    }
    CompositionLocalProvider(
        LocalBackdrop provides sampledBackdrop,
        LocalPlatformBottomBarMaterialEnabled provides false,
    ) {
        Box(
            modifier
                .width(animatedWidth)
                .drawWithContent {
                    if (!hiddenByFullscreen()) drawContent()
                },
        ) {
            content()
        }
    }
}

/**
 * Hosts the page in the wide-screen detail pane. It owns its ViewModel store, saved state and page
 * memory the way any stacked page does, so the feed keeps its place while the list beside it
 * scrolls, and comes back to the same place after a full-screen page covered it.
 */
@Composable
private fun PaneRoute(entry: BackStackEntry) = key(entry) {
    DisposableEffect(entry) {
        entry.attach()
        onDispose { entry.detach() }
    }
    val saveableState = remember(entry) { SaveableStateRegistry(entry.savedState) { true } }
    val settled = remember { RouteTransition(progress = SettledGesture, exiting = { false }) }
    CompositionLocalProvider(
        LocalViewModelStoreOwner provides entry,
        LocalSaveableStateRegistry provides saveableState,
        LocalRouteTransition provides settled,
        LocalPageMemory provides entry.memory,
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
        ) {
            Box(Modifier.fillMaxSize()) { RouteHost(entry.route) }
        }
    }
    DisposableEffect(saveableState) {
        onDispose { entry.savedState = saveableState.performSave() }
    }
}

/** How long a page takes to slide a full width in or out. */
private const val RouteSlideMillis = 320

/** How long the right-hand dual pane takes to crossfade between destinations. */
private const val PaneSwapFadeMillis = 160

/** How far the covered page trails the incoming one, as a fraction of the screen width. */
private const val RouteParallaxDivisor = 4

/**
 * The list's share of a wide window. Weights are relative: 0.72 against the pane's 1 leaves the
 * list about 42% — roughly 250dp on a 600dp window, 350dp on a tablet.
 */
private const val ListPaneWeight = 0.72f
private const val DetailPaneWeight = 1f

/** How long the page takes to ease back under the finger when a gesture is released early. */
private const val GestureSettleMillis = 200

/** How long the opening page takes to cover the list it grew from, before the list is aligned. */
private const val OpenCoverMillis = 260L

/**
 * How long the press state layer takes to fade out. COUI animates it with a critically damped spring
 * (stiffness 438.65, response 0.3 s), which is under 1% of its strength after ~0.22 s.
 */
internal const val SnapshotSettleMillis = 220L

/**
 * The page under the top one, drawn while a back gesture is pulling the top one away.
 *
 * It is composed rather than drawn from the picture taken when it was covered: the picture is a
 * still, and after a chain of pages it can be a frame behind what the page restores to, which
 * reads as the gesture previewing the same screen twice. Composing restores the entry's own state,
 * so the reveal is always the page the pop will actually land on.
 */
@Composable
private fun RevealedRoute(entry: BackStackEntry, modifier: Modifier = Modifier) = key(entry) {
    ComposedRevealedRoute(entry, modifier)
}

@Composable
private fun ComposedRevealedRoute(entry: BackStackEntry, modifier: Modifier = Modifier) {
    // The page's own state is the restore source, so anything it filed under an explicit key still
    // comes back here. What this composition files is never written back to the entry: its values
    // sit under this composition's own slots, which the real page can never read, so saving them
    // would only replace the state the real page left behind — and a gesture released early would
    // come back to a page that had lost it.
    val saveableState = remember(entry) { SaveableStateRegistry(entry.savedState) { true } }
    val settled = remember { RouteTransition(progress = SettledGesture, exiting = { false }, preview = true) }
    CompositionLocalProvider(
        LocalViewModelStoreOwner provides entry,
        LocalSaveableStateRegistry provides saveableState,
        LocalRouteTransition provides settled,
        // The page is composed outside the slot it was saved from, so its saved state cannot be
        // found here; the entry's own memory is what puts it back where the user left it.
        LocalPageMemory provides entry.memory,
        LocalCurrentBackStackEntry provides entry,
    ) {
        Box(Modifier.fillMaxSize().then(modifier)) {
            ScrollToTopPage(active = false) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0),
                ) {
                    Box(Modifier.fillMaxSize()) { RouteHost(entry.route) }
                }
            }
        }
    }
}

/**
 * Draws [content] live while its page is on the stack, recording a picture of it as it goes.
 * Once the page is on its way out it is drawn from that picture instead of being interactive: the
 * page underneath is the one the user is on now, and they have to be able to scroll it while this
 * one finishes shrinking back into where it came from — which also lets that shrink follow the list
 * as it moves. The content stays composed (that is what the picture is taken from) but is clipped
 * out of both sight and hit testing, so nothing of it can swallow a touch.
 */
@Composable
private fun LeavingPage(
    entry: BackStackEntry,
    leavingEntries: MutableList<BackStackEntry>,
    content: @Composable () -> Unit,
) {
    val navigator = LocalNavigator.current
    val leaving = !navigator.stack.contains(entry)
    DisposableEffect(entry, leaving) {
        if (leaving) {
            leavingEntries.add(entry)
            onDispose { leavingEntries.remove(entry) }
        } else {
            onDispose { }
        }
    }
    val picture = if (leaving) rememberGraphicsLayer() else null
    val recorded = remember(picture) { BooleanArray(1) }
    Box(
        Modifier.fillMaxSize().then(
            if (leaving && picture != null && !entry.fastForwarded && !entry.exitSettled) {
                Modifier.drawWithContent {
                    if (!recorded[0]) {
                        drawContent()
                        recorded[0] = true
                    }
                    drawLayer(picture)
                }
            } else {
                Modifier
            },
        ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (leaving && picture != null) {
                        Modifier
                            .graphicsLayer {
                                clip = true
                                shape = OutOfReach
                            }
                            .drawWithContent {
                                if (!recorded[0]) {
                                    picture.record { this@drawWithContent.drawContent() }
                                }
                            }
                    } else {
                        Modifier
                    },
                ),
        ) { content() }
    }
}

/** A clip that leaves nothing inside it, which also takes the node out of hit testing. */
private val OutOfReach = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect.Zero)
}

/** Renders one destination. */
@Composable
private fun RouteHost(route: Route) {
    val navigator = LocalNavigator.current
    when (route) {
        Route.Main -> Unit
        Route.Login -> LoginScreen(onDone = { navigator.pop() })
        Route.AppUpdate -> AppUpdateScreen()
        Route.DownloadManager -> DownloadManagerScreen()
        Route.Params -> ParamsScreen()
        Route.About -> AboutScreen()
        Route.Settings -> SettingsScreen()
        Route.SettingsAppearance -> SettingsAppearanceScreen()
        Route.SettingsWideScreen -> SettingsWideScreen()
        Route.SettingsBrowse -> SettingsBrowseScreen()
        Route.SettingsBottomBar -> SettingsBottomBarScreen()
        Route.SettingsContent -> SettingsContentScreen()
        Route.SettingsInteraction -> SettingsInteractionScreen()
        Route.SettingsUpdate -> SettingsUpdateScreen()
        Route.SettingsChangelog -> SettingsChangelogScreen()
        Route.SettingsDevice -> SettingsDeviceScreen()
        Route.McpSettings -> McpSettingsScreen()
        Route.SettingsBackup -> SettingsBackupScreen()
        Route.SettingsFeedback -> SettingsFeedbackScreen()
        Route.SettingsLabs -> SettingsLabsScreen()
        Route.Accounts -> AccountsScreen()
        Route.LocalFollowList -> LocalFollowListScreen()
        Route.Drafts -> DraftsScreen()
        Route.TemplateImport -> TemplateImportScreen()
        is Route.Feed -> FeedDetailScreen(id = route.id, preview = route.preview, replyId = route.replyId)
        is Route.Reply2Reply -> Reply2ReplyScreen(
            id = route.id,
            replyId = route.replyId,
            originUid = route.originUid,
            origin = route.origin,
        )
        is Route.User -> UserScreen(uid = route.uid)
        is Route.Apk -> ApkScreen(packageName = route.packageName)
        is Route.ApkHistory -> ApkHistoryScreen(route = route)
        is Route.Topic -> TopicScreen(tag = route.tag)
        is Route.Product -> ProductScreen(id = route.id)
        is Route.RelatedTopics -> RelatedTopicsScreen(url = route.url)
        is Route.Event -> EventScreen(id = route.id)
        is Route.Search -> SearchScreen(title = route.title, pageType = route.pageType, pageParam = route.pageParam)
        is Route.SearchResult -> SearchResultScreen(
            keyword = route.keyword,
            title = route.title,
            pageType = route.pageType,
            pageParam = route.pageParam,
        )

        is Route.Web -> WebScreen(url = route.url, isLogin = route.isLogin)
        is Route.Carousel -> CarouselScreen(url = route.url, title = route.title, isInit = route.isInit)
        is Route.Dyh -> DyhScreen(id = route.id, title = route.title)
        is Route.CoolPic -> CoolPicScreen(title = route.title)
        is Route.ImageView -> ImageViewScreen(images = route.images, initialPage = route.initialPage)
        is Route.Notification -> NotificationScreen(type = route.type)
        is Route.NotificationCenter -> NotificationScreen(
            type = NotificationType.System,
            title = "通知",
            showShortcuts = true,
        )
        is Route.FFFList -> FFFListScreen(type = route.type, uid = route.uid, id = route.id, title = route.title)
        is Route.History -> HistoryScreen(type = route.type)
        is Route.Blacklist -> BlacklistScreen(type = route.type)
        is Route.ContentFilter -> ContentFilterScreen()
        Route.TwilightRules -> TwilightRulesScreen()
        is Route.Chat -> ChatScreen(ukey = route.ukey, uid = route.uid, username = route.username)
        is Route.Copy -> CopyScreen(text = route.text)
    }
}

/** 整页横滑返回时上一级的黑遮罩；COUI 风格与仅压暗都保留（系统整页返回本就只压暗）。 */
private fun Modifier.backRevealScrim(
    effect: BackRevealEffect,
    active: () -> Boolean,
    backProgress: () -> Float,
): Modifier =
    if (effect == BackRevealEffect.None) this
    else predictiveBackBackgroundScrim(active = active, backProgress = backProgress)

/** 卡片展开 / 缩回时上一级的背景：COUI 风格走系统便签同款模糊，仅压暗退到纯黑遮罩。 */
@Composable
private fun Modifier.backRevealCardBackdrop(
    effect: BackRevealEffect,
    active: () -> Boolean,
    progress: () -> Float,
): Modifier = when (effect) {
    BackRevealEffect.Coui -> cardExpandBackdrop(active = active, progress = progress)
    BackRevealEffect.DimOnly -> cardExpandBackdrop(
        active = active,
        progress = progress,
        style = CardExpandTransitionDefaults.DimOnlyBackdropStyle,
    )
    BackRevealEffect.None -> this
}

internal data class NavLayers(
    val imageOverlay: BackStackEntry?,
    val paneEntry: BackStackEntry?,
    val pageOverlay: BackStackEntry?,
)

internal fun isMainScreenOccluded(
    paneEntry: BackStackEntry?,
    activePage: BackStackEntry?,
    stackSize: Int,
    gestureEntry: BackStackEntry?,
    revealing: Boolean,
    hasLeavingSlide: Boolean,
    hasLeavingCardExpand: Boolean,
    cardBackdropTailOnMain: Boolean,
): Boolean {
    if (paneEntry != null || activePage == null) return false
    if (!activePage.shown) return false
    if (gestureEntry != null && revealing && stackSize == 2) return false
    if (hasLeavingSlide || hasLeavingCardExpand || cardBackdropTailOnMain) return false
    if (stackSize == 2) {
        if (!activePage.shrinksToOrigin()) {
            val slideProgress = activePage.slideEnterProgress?.invoke() ?: return false
            if (slideProgress < 1f) return false
        }
        if (activePage.isCardExpandRoute()) {
            val cardProgress = activePage.cardEnterProgress?.invoke() ?: return false
            if (cardProgress < 1f) return false
        }
    }
    return true
}

internal data class SplitNavLayers(
    val paneEntries: List<BackStackEntry>,
    val imageOverlay: BackStackEntry?,
    val pageOverlay: BackStackEntry?,
)

/**
 * Resolves dual-pane display slots from [stack]. When [dualPane] is enabled and the stack root is
 * [Route.Main], all consecutive non-fullscreen entries after the root live in [SplitNavLayers.paneEntries]
 * and everything starting at the first fullscreen-only route overlays the full window above them.
 */
internal fun resolveSplitNavLayers(stack: List<BackStackEntry>, dualPane: Boolean): SplitNavLayers {
    if (!dualPane || stack.isEmpty() || stack[0].route !is Route.Main) {
        val top = stack.lastOrNull()
        val imageOverlay = top?.takeIf { it.route is Route.ImageView }
        val baseTop = if (imageOverlay != null) stack.getOrNull(stack.lastIndex - 1) else top
        val pageOverlay = baseTop?.takeIf { it !== stack.firstOrNull() }
        return SplitNavLayers(paneEntries = emptyList(), imageOverlay = imageOverlay, pageOverlay = pageOverlay)
    }
    var cutoff = stack.size
    for (i in 1 until stack.size) {
        if (stack[i].route.isFullscreenOnlyRoute()) {
            cutoff = i
            break
        }
    }
    val paneEntries = if (cutoff <= 1) emptyList() else stack.subList(1, cutoff).toList()
    val overlayCount = stack.size - cutoff
    val top = stack.lastOrNull().takeIf { overlayCount > 0 }
    val imageOverlay = top?.takeIf { it.route is Route.ImageView }
    val baseOverlay = when {
        imageOverlay != null && overlayCount >= 2 -> stack[stack.lastIndex - 1]
        imageOverlay != null -> null
        else -> top
    }
    return SplitNavLayers(
        paneEntries = paneEntries,
        imageOverlay = imageOverlay,
        pageOverlay = baseOverlay,
    )
}

/**
 * Resolves the active display slots from [stack]. Hosting [Route.ImageView] in its own overlay
 * slot keeps the underlying page live without cloning it into [RevealedRoute].
 */
internal fun resolveNavLayers(stack: List<BackStackEntry>, wide: Boolean): NavLayers {
    val top = stack.lastOrNull()
    val imageOverlay = top?.takeIf { it.route is Route.ImageView }
    val baseTop = if (imageOverlay != null) stack.getOrNull(stack.lastIndex - 1) else top
    val paneEntry = baseTop?.takeIf { wide && it.route is Route.Feed }
    val pageOverlay = if (paneEntry != null) null else baseTop?.takeIf { it !== stack.firstOrNull() }
    return NavLayers(imageOverlay = imageOverlay, paneEntry = paneEntry, pageOverlay = pageOverlay)
}

private fun exitExpandDuration(entry: BackStackEntry): Int {
    val base = (ExpandDurationMillis * entry.exitStartProgress).roundToInt().coerceAtLeast(1)
    return if (entry.exitStartOffset != Offset.Zero || entry.exitStartVelocity != Offset.Zero) {
        maxOf(base, MinFlingExitDurationMillis)
    } else {
        base
    }
}

internal fun shouldSettleCardExitOnScroll(
    popped: Boolean,
    isCardExpand: Boolean,
    previewed: Boolean,
    fastForwarded: Boolean,
    exitSettled: Boolean,
    inStack: Boolean,
): Boolean =
    popped && isCardExpand && !previewed && !fastForwarded && !exitSettled && !inStack

/**
 * Hands leaving card-expand overlays back to the real list item as soon as the user drags to
 * scroll, so the card scrolls 1:1 beneath the app bar instead of lagging inside [ExpandFrame].
 */
internal fun settleLeavingCardExpands(
    leavingEntries: List<BackStackEntry>,
    pendingEntry: BackStackEntry?,
    stack: List<BackStackEntry>,
) {
    for (i in leavingEntries.lastIndex downTo 0) {
        val leaving = leavingEntries[i]
        if (shouldSettleCardExitOnScroll(
                popped = leaving.popped,
                isCardExpand = leaving.isCardExpandRoute(),
                previewed = leaving.previewed,
                fastForwarded = leaving.fastForwarded,
                exitSettled = leaving.exitSettled,
                inStack = stack.contains(leaving),
            )
        ) {
            leaving.exitSettled = true
        }
    }
    if (pendingEntry != null &&
        shouldSettleCardExitOnScroll(
            popped = pendingEntry.popped,
            isCardExpand = pendingEntry.isCardExpandRoute(),
            previewed = pendingEntry.previewed,
            fastForwarded = pendingEntry.fastForwarded,
            exitSettled = pendingEntry.exitSettled,
            inStack = stack.contains(pendingEntry),
        )
    ) {
        pendingEntry.exitSettled = true
    }
}
