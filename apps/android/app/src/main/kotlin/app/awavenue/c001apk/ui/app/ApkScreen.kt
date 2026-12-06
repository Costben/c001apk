package app.awavenue.c001apk.ui.app

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awavenue.c001apk.data.GitHubCheckResult
import app.awavenue.c001apk.data.GitHubReleaseMatcher
import app.awavenue.c001apk.data.GitHubUpdateSource
import app.awavenue.c001apk.data.InAppUpdater
import app.awavenue.c001apk.data.Protocol
import app.awavenue.c001apk.data.stores.StorePackage
import app.awavenue.c001apk.data.stores.StoreSource
import app.awavenue.c001apk.data.stores.StoreUpdate
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.network.ApiFailure
import app.awavenue.c001apk.network.ApiFailureKind
import app.awavenue.c001apk.platform.ApkDownloadManager
import app.awavenue.c001apk.platform.ApkDownloadState
import app.awavenue.c001apk.platform.InstalledApp
import app.awavenue.c001apk.platform.ObservePackageInstallEvents
import app.awavenue.c001apk.platform.ResolvedApkDownload
import app.awavenue.c001apk.platform.installedApp
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppBarTitleSize
import app.awavenue.c001apk.ui.common.AppFloatingActionButton
import app.awavenue.c001apk.ui.common.AppPullToRefresh
import app.awavenue.c001apk.ui.common.NetworkImage
import app.awavenue.c001apk.ui.common.copyText
import app.awavenue.c001apk.ui.common.fromToday
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.openBrowser
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.rememberSquircleShape
import app.awavenue.c001apk.ui.common.shareText
import app.awavenue.c001apk.ui.common.toImageBitmap
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.feed.EntityItem
import app.awavenue.c001apk.ui.feed.FeedActions
import app.awavenue.c001apk.ui.feed.FeedListViewModel
import app.awavenue.c001apk.ui.feed.FooterStatus
import app.awavenue.c001apk.ui.feed.ListStatus
import app.awavenue.c001apk.ui.feed.PageLoader
import app.awavenue.c001apk.ui.feed.reply.ReplyComposerSheet
import app.awavenue.c001apk.ui.feed.reply.ReplyTarget
import app.awavenue.c001apk.ui.image.imageOrigin
import app.awavenue.c001apk.ui.nav.LocalAppBarBounds
import app.awavenue.c001apk.ui.nav.LocalCurrentBackStackEntry
import app.awavenue.c001apk.ui.nav.LocalFeedListState
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.LocalRouteTransition
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.nav.rememberPageListState
import app.awavenue.c001apk.ui.nav.rememberPageScrollBehavior
import app.awavenue.c001apk.ui.search.InPlaceSearchBar
import app.awavenue.c001apk.ui.search.InPlaceSearchPanel
import app.awavenue.c001apk.ui.search.SearchResultTabs
import app.awavenue.c001apk.ui.search.rememberInPlaceSearchState
import app.awavenue.c001apk.ui.text.buildLinkedReleaseText
import app.awavenue.c001apk.ui.theme.ChromeDensity
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlay
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.BindTopAppBarScrollReset
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.Checkbox
import io.github.suqi8.coui.kmp.basic.CheckboxDefaults
import io.github.suqi8.coui.kmp.basic.ChipTabDefaults
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import app.awavenue.c001apk.ui.common.TopBarIconButton
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.LocalToolbarBackdropBlurFraction
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.ProvideAppBarMaterialRecorder
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SwipeRevealAction
import io.github.suqi8.coui.kmp.basic.SwipeRevealBox
import io.github.suqi8.coui.kmp.basic.SwipeRevealDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.rememberSwipeRevealState
import io.github.suqi8.coui.kmp.basic.scrollToTopOnTap
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.isBlurEnabled
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayeredBackdrop
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Sort
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val MATERIAL_MIN_ALPHA = 0.55f
private val SEARCH_CHIP_GAP = 8.dp

private enum class AppCommentTab(val label: String) {
    Reply("最近回复"),
    Dateline("最新发布"),
    Hot("热度排序"),
    ;

    fun url(id: String): String = when (this) {
        Reply -> "/page?url=/feed/apkCommentList?id=$id"
        Dateline -> "/page?url=/feed/apkCommentList?id=$id&sort=dateline_desc"
        Hot -> "/page?url=/feed/apkCommentList?id=$id&sort=popular"
    }
}

/**
 * Keeps the loaded app detail and selected tab on the BackStackEntry's ViewModelStore so
 * predictive back reveals and card-return transitions do not re-fetch the header or drop the tab
 * bar and feed list.
 */
private class ApkDetailState(val packageName: String) : ViewModel() {
    val detail = mutableStateOf<Entity?>(null)
    val failure = mutableStateOf<String?>(null)
    val failureKind = mutableStateOf<ApiFailureKind?>(null)
    val localApp = mutableStateOf<InstalledApp?>(null)
    val tab = mutableStateOf(AppCommentTab.Reply)
    val isFollow = mutableStateOf(false)
    val isBlocked = mutableStateOf(false)
    val attempts = mutableIntStateOf(0)
    var loaded = false
    var loadedAttempts = -1
    var localLoaded = false
}

@Composable
fun ApkScreen(packageName: String) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backdrop = rememberGlassBackdrop()
    val appBarBounds = LocalAppBarBounds.current
    val currentEntry = LocalCurrentBackStackEntry.current
    val isPreview = LocalRouteTransition.current?.preview == true
    val scrollBehavior = rememberPageScrollBehavior("apk")
    SideEffect {
        scrollBehavior.state.heightOffsetLimit = 0f
        scrollBehavior.state.heightOffset = 0f
    }

    val state = viewModel(key = "apk-detail-$packageName") { ApkDetailState(packageName) }
    var detail by state.detail
    var failure by state.failure
    var failureKind by state.failureKind
    var localApp by state.localApp
    var attempts by state.attempts
    var tab by state.tab
    var isFollow by state.isFollow
    var isBlocked by state.isBlocked
    var sortMenu by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var compose by remember { mutableStateOf(false) }
    var githubDialogOpen by remember { mutableStateOf(false) }
    var githubCheckNonce by remember { mutableIntStateOf(0) }
    var storeMatches by remember(packageName) {
        mutableStateOf(app.storeUpdates.cachedForPackage(packageName))
    }
    var selectedHeaderSourceId by remember(packageName) { mutableStateOf("coolapk") }
    var sourceSheetOpen by remember { mutableStateOf(false) }
    var headerStoreNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(packageName) {
        if (!state.localLoaded) {
            localApp = withContext(Dispatchers.IO) { installedApp(context, packageName) }
            state.localLoaded = true
        }
    }

    ObservePackageInstallEvents(context) { changedPkg ->
        if (changedPkg != null && changedPkg != packageName) return@ObservePackageInstallEvents
        scope.launch {
            val latest = withContext(Dispatchers.IO) { installedApp(context, packageName) }
            localApp = latest
            state.localLoaded = true
            if (latest != null) {
                ApkDownloadManager.onPackageInstalled(
                    context = context,
                    packageName = packageName,
                    installedVersionCode = latest.versionCode,
                    installedLastUpdateTime = latest.lastUpdateTime,
                    fromInstallBroadcast = changedPkg != null,
                )
                InstalledAppUpdateState.refreshIfNeeded(context, app.repository, force = true)
            }
        }
    }

    LaunchedEffect(packageName, attempts) {
        if (state.loaded && state.loadedAttempts == attempts) return@LaunchedEffect
        failure = null
        failureKind = null
        try {
            val fetched = app.repository.appDetail(packageName)
            detail = fetched
            isFollow = fetched.userAction?.string("follow") == "1"
            isBlocked = app.blacklist.topicBlacklist.any { fetched.title.contains(it) }
            state.loaded = true
            state.loadedAttempts = attempts
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val apiFailure = ApiFailure.from(e)
            failure = apiFailure.message
            failureKind = apiFailure.kind
            state.loaded = true
            state.loadedAttempts = attempts
        }
    }

    val id = detail?.id.orEmpty()
    val appName = detail?.title.orEmpty()
    val commentStatus = detail?.apkCommentStatus() ?: 0
    val commentStatusText = detail?.string("commentStatusText").orEmpty()
    val commentsOpen = !isBlocked && commentStatus == 1
    val showSearch = detail != null && commentsOpen

    val density = LocalDensity.current
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val search = rememberInPlaceSearchState(
        pageType = "apk",
        pageParam = id,
        placeholder = if (appName.isNotEmpty()) "在 $appName 中搜索" else "搜索",
    )
    BindTopAppBarScrollReset(scrollBehavior, enabled = !search.expanded)
    val searchFade = search.searchFade
    val resultsFade = search.resultsFade
    val resultScrollState = search.scrollState
    val resultsShown = search.resultsShown
    val entryDepth = remember { navigator.stack.size }
    val overlayAbove = isPreview || navigator.stack.size > entryDepth
    val searchActive = search.expanded && !overlayAbove
    BackHandler(enabled = searchActive) { search.close() }

    val listViewModel = if (commentsOpen) {
        viewModel(key = "apk-comments-$id-${tab.name}") {
            FeedListViewModel(
                PageLoader { page, first, last -> app.repository.dataList(tab.url(id), tab.label, page, first, last) },
                app::contentGate,
            )
        }
    } else {
        null
    }
    val listState = rememberPageListState(listViewModel ?: "apk")
    BindScrollToTop(listState)

    LaunchedEffect(listState, listViewModel) {
        val current = listViewModel ?: return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount > 0 && last >= layout.totalItemsCount - 3
        }.distinctUntilChanged().filter { it }.collect { current.loadMore() }
    }

    fun onFollowClick() {
        if (!app.session.isLogin) return
        val followed = isFollow
        scope.launch {
            try {
                val result = app.repository.followApk(id, followed)
                context.toast(result.message.ifEmpty { if (followed) "取消关注成功" else "关注成功" })
                isFollow = !followed
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                context.toast(ApiFailure.from(e).message)
            }
        }
    }

    val remoteVersionCode = detail?.long("apkversioncode") ?: 0L
    LaunchedEffect(packageName, detail != null, localApp?.versionCode, app.settings.enabledStoreSources, headerStoreNonce) {
        if (detail == null) return@LaunchedEffect
        if (app.settings.enabledStoreSources.isEmpty()) {
            storeMatches = emptyList()
            selectedHeaderSourceId = "coolapk"
            return@LaunchedEffect
        }
        val local = localApp
        storeMatches = app.storeUpdates.lookupPackage(
            installed = StorePackage(
                packageName = packageName,
                versionCode = local?.versionCode ?: 0L,
                versionName = local?.versionName.orEmpty(),
            ),
            force = headerStoreNonce > 0,
        )
        if (selectedHeaderSourceId != "coolapk" && storeMatches.none { it.source.id == selectedHeaderSourceId }) {
            selectedHeaderSourceId = "coolapk"
        }
    }

    val activeStoreMatch = storeMatches.firstOrNull { it.source.id == selectedHeaderSourceId }
    val activeVersionCode = activeStoreMatch?.versionCode ?: remoteVersionCode
    val downloadState = ApkDownloadManager.stateOf(packageName, activeVersionCode)
    val headerSourceOptions = remember(detail, storeMatches, selectedHeaderSourceId) {
        val current = detail
        buildList {
            if (current != null) {
                val verName = current.string("apkversionname")
                val verCode = current.string("apkversioncode")
                val verText = if (verCode.isNotEmpty()) "$verName ($verCode)" else verName
                val sizeText = current.string("apksize").takeIf { it.isNotEmpty() }
                add(
                    DownloadSourceOption(
                        id = "coolapk",
                        label = "酷安",
                        versionSummary = listOfNotNull(verText.takeIf { it.isNotEmpty() }, sizeText).joinToString(" · "),
                        selected = selectedHeaderSourceId == "coolapk",
                    ),
                )
            }
            storeMatches.forEach { match ->
                val verText = if (match.versionName.isNotBlank()) {
                    "${match.versionName} (${match.versionCode})"
                } else {
                    match.versionCode.toString()
                }
                val sizeText = match.sizeBytes.takeIf { it > 0L }?.let(InAppUpdater::formatBytes)
                add(
                    DownloadSourceOption(
                        id = match.source.id,
                        label = match.source.label,
                        versionSummary = listOfNotNull(verText, sizeText).joinToString(" · "),
                        selected = selectedHeaderSourceId == match.source.id,
                    ),
                )
            }
        }
    }

    fun onDownloadClick() {
        val storeMatch = activeStoreMatch
        if (storeMatch != null) {
            val local = localApp
            val localPkg = StorePackage(
                packageName = packageName,
                versionCode = local?.versionCode ?: 0L,
                versionName = local?.versionName.orEmpty(),
            )
            ApkDownloadManager.startOrToggle(
                context = context,
                repository = app.repository,
                userAgent = app.settings.deviceParams.userAgent,
                packageName = packageName,
                appId = 0,
                versionCode = storeMatch.versionCode,
                appName = appName.ifBlank { storeMatch.displayName },
                versionName = storeMatch.versionName,
                logo = detail?.logo.orEmpty().ifBlank { storeMatch.iconUrl },
                sourceLabel = storeMatch.source.label,
                resolveDownload = {
                    val resolved = app.storeUpdates.resolveDownload(storeMatch, localPkg)
                    ResolvedApkDownload(
                        url = resolved.url,
                        headers = resolved.headers,
                        expectedDigest = resolved.expectedDigest,
                    )
                },
            )
        } else {
            ApkDownloadManager.startOrToggle(
                context = context,
                repository = app.repository,
                userAgent = app.settings.deviceParams.userAgent,
                packageName = packageName,
                appId = id.toIntOrNull() ?: 0,
                versionCode = remoteVersionCode,
                appName = appName,
                versionName = detail?.string("apkversionname").orEmpty(),
                logo = detail?.logo.orEmpty(),
            )
        }
    }

    Scaffold(
        edgeToEdge = true,
        modifier = Modifier.fillMaxSize(),
        topBar = {
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                val barContainerColor = COUITheme.colorScheme.surface
                val materialExtra = AppBarBlurOverlayDefaults.ExtraHeight
                val materialScrollFraction = remember(
                    scrollBehavior,
                    density,
                    searchFade,
                    resultsFade,
                    resultScrollState,
                ) {
                    {
                        val ramp = AppBarBlurOverlayDefaults.scrollAlpha(
                            abs(scrollBehavior.state.contentOffset),
                            density,
                        )
                        val resultRamp = AppBarBlurOverlayDefaults.scrollAlpha(
                            abs(resultScrollState.contentOffset),
                            density,
                        )
                        (MATERIAL_MIN_ALPHA + (1f - MATERIAL_MIN_ALPHA) * ramp) * (1f - searchFade.value) +
                            (MATERIAL_MIN_ALPHA + (1f - MATERIAL_MIN_ALPHA) * resultRamp) * resultsFade.value
                    }
                }
                val blurEnabled = isBlurEnabled()
                val activeExtra = if (resultsShown) TwoRowTopAppBarDefaults.ExtraHeight else materialExtra
                val activeExtraPx = if (blurEnabled) with(density) { activeExtra.roundToPx() } else 0
                val activeFraction = remember(blurEnabled, materialScrollFraction) {
                    if (blurEnabled) materialScrollFraction else { { 0f } }
                }
                val barMaterialLayer = if (backdrop != null) {
                    rememberLayerBackdrop(upstream = backdrop)
                } else {
                    null
                }
                val barMaterialBackdrop = if (backdrop != null && barMaterialLayer != null) {
                    rememberLayeredBackdrop(parent = backdrop, overlay = barMaterialLayer)
                } else {
                    null
                }
                val hasRetry = detail == null && failure != null && failureKind != ApiFailureKind.Business
                val hasAddSource = detail == null && failure != null && localApp != null
                val hasSort = detail != null && commentsOpen
                val hasMore = detail != null || localApp != null
                val extraCount = (if (hasRetry) 1 else 0) +
                    (if (hasAddSource) 1 else 0) +
                    (if (hasSort) 1 else 0) +
                    (if (hasMore) 1 else 0)
                val titleEndInset = 16.dp +
                    (if (showSearch) 40.dp + (if (extraCount > 0) 6.dp else 0.dp) else 0.dp) +
                    (if (extraCount > 0) 40.dp * extraCount + TopAppBarDefaults.ActionMenuItemSpacing * (extraCount - 1) else 0.dp) +
                    8.dp
                Layout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .scrollToTopOnTap(enabled = !search.expanded || resultsShown)
                        .onGloballyPositioned {
                            if (!isPreview) {
                                appBarBounds.reportPage(
                                    currentEntry?.route ?: Route.Apk(packageName),
                                    it.positionInRoot().y + it.size.height,
                                )
                            }
                        },
                    content = {
                        ProvideAppBarMaterialRecorder(barMaterialLayer) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(if (blurEnabled) Modifier.padding(bottom = materialExtra) else Modifier),
                                ) {
                                    AppBarBlurOverlay(
                                        modifier = Modifier.fillMaxSize(),
                                        containerColor = barContainerColor,
                                        backdrop = backdrop,
                                        platformRenderer = false,
                                        scrollFraction = materialScrollFraction,
                                        extraHeight = activeExtra,
                                    ) {
                                        Spacer(Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                        CompositionLocalProvider(LocalToolbarBackdropBlurFraction provides activeFraction) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(modifier = Modifier.height(statusBar))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(TopAppBarDefaults.CollapsedHeight),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(Modifier.fillMaxWidth()) {
                                        InPlaceSearchBar(
                                            state = search,
                                            backdrop = barMaterialBackdrop ?: backdrop,
                                            showSearchButton = showSearch,
                                            overlayAbove = overlayAbove,
                                            extraActions = {
                                                // Unlisted locally installed apps can add an external update source from the `+`
                                                // button; network failures also keep a retry action.
                                                if (hasRetry) {
                                                    TopBarIconButton(onClick = rememberHapticClick { attempts++ }) {
                                                        Icon(COUIIcons.Refresh, contentDescription = "重试")
                                                    }
                                                }
                                                if (hasAddSource) {
                                                    TopBarIconButton(onClick = rememberHapticClick { githubDialogOpen = true }) {
                                                        Icon(COUIIcons.Add, contentDescription = "添加外部更新源")
                                                    }
                                                }
                                                if (hasSort) {
                                                    Box {
                                                        TopBarIconButton(onClick = rememberHapticClick { sortMenu = true }) {
                                                            Icon(COUIIcons.Sort, contentDescription = "排序方式：${tab.label}")
                                                        }
                                                        OverlayListPopup(
                                                            show = sortMenu,
                                                            alignment = PopupPositionProvider.Align.End,
                                                            onDismissRequest = { sortMenu = false },
                                                        ) {
                                                            ListPopupColumn {
                                                                val sortOptions = AppCommentTab.entries
                                                                sortOptions.forEachIndexed { index, option ->
                                                                    DropdownImpl(
                                                                        item = DropdownItem(text = option.label),
                                                                        optionSize = sortOptions.size,
                                                                        isSelected = tab == option,
                                                                        index = index,
                                                                        groupKey = "apk-comment-sort",
                                                                        role = Role.RadioButton,
                                                                        onSelectedIndexChange = {
                                                                            sortMenu = false
                                                                            tab = option
                                                                        },
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                if (hasMore) {
                                                    val currentDetail = detail
                                                    val wdjAppId = remember(storeMatches) {
                                                        storeMatches.firstOrNull { it.source == StoreSource.WANDOUJIA }?.appId ?: 0L
                                                    }
                                                    val historyRoute = Route.ApkHistory(
                                                        packageName = packageName,
                                                        appName = appName.ifEmpty { localApp?.appName.orEmpty() },
                                                        coolapkAppId = id,
                                                        coolapkVersionName = currentDetail?.string("apkversionname").orEmpty(),
                                                        coolapkVersionCode = currentDetail?.long("apkversioncode") ?: 0L,
                                                        coolapkSize = currentDetail?.string("apksize").orEmpty(),
                                                        logo = currentDetail?.logo.orEmpty(),
                                                        wandoujiaAppId = wdjAppId,
                                                    )
                                                    Box {
                                                        TopBarIconButton(onClick = rememberHapticClick { menu = true }) {
                                                            Icon(COUIIcons.More, contentDescription = "菜单")
                                                        }
                                                        OverlayListPopup(
                                                            show = menu,
                                                            alignment = PopupPositionProvider.Align.End,
                                                            onDismissRequest = { menu = false },
                                                        ) {
                                                            ListPopupColumn {
                                                                val entries = buildList {
                                                                    if (currentDetail != null) {
                                                                        add("复制链接" to { context.copyText(Protocol.shareLink("apk", id)) })
                                                                        add("分享链接" to { context.shareText(Protocol.shareLink("apk", id)) })
                                                                    }
                                                                    add("历史版本" to { navigator.push(historyRoute) })
                                                                    add("下载管理" to { navigator.push(Route.DownloadManager) })
                                                                    if (currentDetail != null) {
                                                                        add((if (isFollow) "取消关注" else "关注") to { onFollowClick() })
                                                                        add(
                                                                            (if (isBlocked) "取消屏蔽" else "屏蔽") to {
                                                                                if (isBlocked) {
                                                                                    app.blacklist.unblockTopic(appName)
                                                                                } else {
                                                                                    app.blacklist.blockTopic(appName)
                                                                                }
                                                                                isBlocked = !isBlocked
                                                                            },
                                                                        )
                                                                    }
                                                                }
                                                                entries.forEachIndexed { index, entry ->
                                                                    DropdownImpl(
                                                                        item = DropdownItem(text = entry.first),
                                                                        optionSize = entries.size,
                                                                        isSelected = false,
                                                                        index = index,
                                                                        groupKey = "apk-menu",
                                                                        role = Role.Button,
                                                                        onSelectedIndexChange = {
                                                                            menu = false
                                                                            entry.second()
                                                                        },
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                        )
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = !search.expanded,
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .fillMaxWidth(),
                                            enter = fadeIn(tween(120)),
                                            exit = fadeOut(tween(120)),
                                        ) {
                                            ChromeDensity {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = titleEndInset),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    TopBarIconButton(onClick = rememberHapticClick { navigator.pop() }) {
                                                        Icon(COUIIcons.ChevronBackward, contentDescription = "返回")
                                                    }
                                                    CompositionLocalProvider(LocalDensity provides density) {
                                                        Text(
                                                            text = appName.ifEmpty { localApp?.appName.orEmpty() },
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .padding(start = TopAppBarDefaults.NavigationIconGap),
                                                            fontSize = with(density) { AppBarTitleSize.toSp() },
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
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
                        Constraints.fixed(width = rows.width, height = rows.height + activeExtraPx),
                    )
                    layout(rows.width, rows.height) {
                        material.placeRelative(0, 0)
                        rows.placeRelative(0, 0)
                    }
                }
            }
        },
        floatingActionButton = {
            AppFloatingActionButton(
                visible = app.session.isLogin && detail != null && commentsOpen && !search.expanded,
                backdrop = backdrop,
                onClick = rememberHapticClick { compose = true },
                icon = COUIIcons.Add,
                contentDescription = "发布动态",
            )
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            Box(Modifier.fillMaxSize().glassSource(backdrop)) {
                val current = detail
                if (current == null) {
                    Box(
                        Modifier.fillMaxSize().padding(innerPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        val local = localApp
                        when {
                            failure == null -> InfiniteProgressIndicator()
                            local != null -> LocalApkFallback(
                                app = local,
                                notListed = failureKind == ApiFailureKind.Business,
                                message = failure.orEmpty(),
                                githubCheckNonce = githubCheckNonce,
                                onOpenGitHubDialog = { githubDialogOpen = true },
                                onRefreshGitHub = { githubCheckNonce++ },
                            )
                            else -> EmptyState(
                                title = "加载失败",
                                subtitle = failure,
                            )
                        }
                    }
                } else {
                    AppPullToRefresh(
                        isRefreshing = listViewModel?.isRefreshing == true,
                        onRefresh = { if (listViewModel != null) listViewModel.refresh() else attempts++ },
                        contentPadding = innerPadding,
                        topAppBarScrollBehavior = scrollBehavior,
                    ) {
                        CompositionLocalProvider(LocalFeedListState provides listState) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .overScrollVertical()
                                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                                contentPadding = PaddingValues(
                                    top = innerPadding.calculateTopPadding() + 12.dp,
                                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                item(contentType = "header") {
                                    ApkHeader(
                                        app = current,
                                        localApp = localApp,
                                        activeStoreMatch = activeStoreMatch,
                                        downloadState = downloadState,
                                        sourceOptions = headerSourceOptions,
                                        onSelectSource = { selectedHeaderSourceId = it },
                                        onOpenIcon = rememberHapticClick {
                                            navigator.push(Route.ImageView(listOf(current.logo)))
                                        },
                                        onDownload = { onDownloadClick() },
                                    )
                                }
                                when {
                                    isBlocked -> item(contentType = "state") {
                                        StateBox { Text("已屏蔽 $appName") }
                                    }
                                    commentStatus != 1 -> item(contentType = "state") {
                                        StateBox { Text(commentStatusText.ifEmpty { "暂不支持评论" }) }
                                    }
                                    listViewModel != null -> when (val status = listViewModel.status) {
                                        ListStatus.Loading -> item(contentType = "state") {
                                            StateBox { InfiniteProgressIndicator() }
                                        }
                                        ListStatus.Empty -> item(contentType = "state") {
                                            StateBox {
                                                EmptyState(title = "暂无内容", actionText = "刷新", onActionClick = listViewModel::refresh)
                                            }
                                        }
                                        is ListStatus.Error -> item(contentType = "state") {
                                            StateBox {
                                                EmptyState(
                                                    title = "加载失败",
                                                    subtitle = status.message,
                                                    actionText = "重试",
                                                    onActionClick = listViewModel::refresh,
                                                )
                                            }
                                        }
                                        ListStatus.Content -> {
                                            itemsIndexed(
                                                listViewModel.items.filterNot(FeedActions::isHidden),
                                                key = { index, item ->
                                                    item.entityId.takeIf { it.isNotEmpty() }?.let { "c:$it" } ?: "comment-$index"
                                                },
                                                contentType = { _, item -> item.entityTemplate.ifEmpty { item.entityType } },
                                            ) { _, item -> EntityItem(item) }
                                            item(contentType = "footer") { CommentFooter(listViewModel) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val searchChipHeight = ChipTabDefaults.Height
                InPlaceSearchPanel(
                    state = search,
                    historyTop = statusBar + TopAppBarDefaults.CollapsedHeight,
                    resultContentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + SEARCH_CHIP_GAP + searchChipHeight + 12.dp,
                        bottom = innerPadding.calculateBottomPadding() + 12.dp,
                    ),
                    bottomPadding = innerPadding.calculateBottomPadding(),
                    topChromeHeight = SEARCH_CHIP_GAP + searchChipHeight,
                    topChrome = { rowBackdrop ->
                        SearchResultTabs(
                            modifier = Modifier.padding(top = SEARCH_CHIP_GAP),
                            tabs = search.tabs,
                            selectedIndex = search.pagerState.currentPage,
                            onSelectedChange = {
                                scope.launch { search.pagerState.animateScrollToPage(it) }
                            },
                            searchType = search.searchType,
                            onSearchType = { search.searchType = it },
                            sortType = search.sortType,
                            onSortType = { search.sortType = it },
                            backdrop = rowBackdrop,
                        )
                    },
                )
            }
        }
    }

    if (compose) {
        ReplyComposerSheet(
            target = ReplyTarget(
                targetType = "apk",
                targetId = ((id.toIntOrNull() ?: 4599) + 1000000000).toString(),
                title = appName,
            ),
            onDismiss = { compose = false },
            onPosted = {
                compose = false
                listViewModel?.refresh()
            },
        )
    }

    if (sourceSheetOpen) {
        val initialStores = remember(sourceSheetOpen) { app.settings.enabledStoreSources }
        UpdateSourcePickerSheet(
            coolapkEnabled = app.settings.coolapkUpdateSource,
            enabledStores = app.settings.enabledStoreSources,
            onToggleCoolapk = app.settings::updateCoolapkUpdateSource,
            onToggleStore = app.settings::setStoreSourceEnabled,
            onDismiss = {
                sourceSheetOpen = false
                if (app.settings.enabledStoreSources != initialStores) {
                    headerStoreNonce++
                    scope.launch {
                        InstalledAppUpdateState.refreshIfNeeded(context, app.repository, force = true)
                    }
                }
            },
        )
    }

    if (githubDialogOpen && detail == null && localApp != null) {
        val existingSource = app.githubSources.sourceFor(packageName)
        GitHubSourceBindDialog(
            appName = localApp?.appName.orEmpty().ifEmpty { packageName },
            existing = existingSource,
            onDismiss = { githubDialogOpen = false },
            onSave = { repoInput, includePrerelease ->
                val saved = app.githubSources.bind(packageName, repoInput, includePrerelease)
                if (saved == null) {
                    context.toast("请输入有效的 GitHub 仓库（如 owner/repo 或链接）")
                } else {
                    githubDialogOpen = false
                    githubCheckNonce++
                }
            },
            onRemove = {
                app.githubSources.unbind(packageName)
                githubDialogOpen = false
                context.toast("已移除外部更新源")
            },
        )
    }
}

@Composable
private fun LocalApkFallback(
    app: InstalledApp,
    notListed: Boolean,
    message: String,
    githubCheckNonce: Int,
    onOpenGitHubDialog: () -> Unit,
    onRefreshGitHub: () -> Unit,
) {
    val container = LocalApp.current
    val context = LocalContext.current
    val icon = remember(app) { app.icon?.toImageBitmap(240) }
    val source = container.githubSources.sourceFor(app.packageName)
    var checkResult by remember(app.packageName, source) {
        mutableStateOf(container.githubSources.cachedResult(app.packageName))
    }
    var checking by remember(app.packageName, source) { mutableStateOf(false) }

    var storeCheckNonce by remember { mutableIntStateOf(0) }
    var storeMatches by remember(app.packageName) {
        mutableStateOf(container.storeUpdates.cachedForPackage(app.packageName))
    }
    var checkingStores by remember(app.packageName) { mutableStateOf(false) }
    var selectedStoreId by remember(app.packageName) { mutableStateOf<String?>(null) }

    LaunchedEffect(source, githubCheckNonce, app.versionName) {
        if (source == null) {
            checkResult = null
            checking = false
            return@LaunchedEffect
        }
        checking = true
        checkResult = container.githubSources.checkApp(source, app.versionName)
        checking = false
    }

    LaunchedEffect(app.packageName, app.versionCode, storeCheckNonce, container.settings.enabledStoreSources) {
        if (container.settings.enabledStoreSources.isEmpty()) {
            storeMatches = emptyList()
            checkingStores = false
            return@LaunchedEffect
        }
        checkingStores = true
        storeMatches = container.storeUpdates.lookupPackage(
            installed = StorePackage(
                packageName = app.packageName,
                versionCode = app.versionCode,
                versionName = app.versionName,
            ),
            force = storeCheckNonce > 0,
        )
        checkingStores = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The same width and margin as ApkHeader's card, so the two states of this page line up.
        Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp), insideMargin = PaddingValues(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = app.appName,
                        modifier = Modifier.size(80.dp).clip(rememberSquircleShape(18.dp)),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        app.appName,
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = COUITheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        app.packageName,
                        style = COUITheme.textStyles.footnote1,
                        color = COUITheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        "v${app.versionName} (${app.versionCode})",
                        style = COUITheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                        color = COUITheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(1.dp))
                    val updateDateText = if (app.lastUpdateTime > 0) fromToday(app.lastUpdateTime / 1000) else "未知"
                    Text(
                        "${Formatter.formatShortFileSize(context, app.apkSize)} · $updateDateText",
                        style = COUITheme.textStyles.footnote2,
                        color = COUITheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (source != null) {
            Spacer(Modifier.height(10.dp))
            GitHubSourceStatusCard(
                installedApp = app,
                source = source,
                checking = checking,
                result = checkResult,
                onRefresh = onRefreshGitHub,
                onEdit = onOpenGitHubDialog,
            )
        }
        if (storeMatches.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            StoreSourceStatusCard(
                installedApp = app,
                matches = storeMatches,
                selectedStoreId = selectedStoreId,
                checking = checkingStores,
                onSelectStore = { selectedStoreId = it },
                onRefresh = { storeCheckNonce++ },
                onBindGitHub = onOpenGitHubDialog,
            )
        } else if (source == null && checkingStores) {
            Spacer(Modifier.height(28.dp))
            InfiniteProgressIndicator()
            Spacer(Modifier.height(10.dp))
            Text(
                "正在查询第三方应用商店…",
                style = COUITheme.textStyles.body2,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
            )
        } else if (source == null) {
            Spacer(Modifier.height(28.dp))
            Text(
                if (notListed) "酷安未收录该应用" else "无法获取酷安详情",
                modifier = Modifier.padding(horizontal = 24.dp),
                style = COUITheme.textStyles.body1,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (notListed) {
                    "已安装的 ${app.appName} 在酷安没有对应页面。点击右上角 + 可添加外部更新源检查更新。"
                } else {
                    message
                },
                modifier = Modifier.padding(horizontal = 24.dp),
                style = COUITheme.textStyles.body2,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            TextButton(
                text = "添加外部更新源",
                onClick = rememberHapticClick(onClick = onOpenGitHubDialog),
            )
        }
    }
}

@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun StoreSourceStatusCard(
    installedApp: InstalledApp,
    matches: List<StoreUpdate>,
    selectedStoreId: String?,
    checking: Boolean,
    onSelectStore: (String) -> Unit,
    onRefresh: () -> Unit,
    onBindGitHub: () -> Unit,
) {
    val container = LocalApp.current
    val context = LocalContext.current
    val active = remember(matches, selectedStoreId) {
        matches.firstOrNull { it.source.id == selectedStoreId } ?: matches.first()
    }
    val hasUpdate = active.versionCode > installedApp.versionCode
    var notesExpanded by remember { mutableStateOf(false) }
    val linkColor = COUITheme.colorScheme.primary
    val notesText = remember(active.changeLog, linkColor) {
        active.changeLog.takeIf { it.isNotBlank() }?.let { buildLinkedReleaseText(it, linkColor) }
    }
    val sourceOptions = remember(matches, active.source.id) {
        matches.map { match ->
            val verText = if (match.versionName.isNotBlank()) {
                "${match.versionName} (${match.versionCode})"
            } else {
                match.versionCode.toString()
            }
            val sizeText = match.sizeBytes.takeIf { it > 0L }?.let(InAppUpdater::formatBytes)
            DownloadSourceOption(
                id = match.source.id,
                label = match.source.label,
                versionSummary = listOfNotNull(verText, sizeText).joinToString(" · "),
                selected = match.source.id == active.source.id,
            )
        }
    }
    val swipeState = rememberSwipeRevealState()
    val swipeActions = remember(onRefresh, onBindGitHub, checking) {
        listOf(
            SwipeRevealAction(
                icon = COUIIcons.Add,
                label = "GitHub",
                description = "添加 GitHub 更新源",
                onClick = onBindGitHub,
            ),
            SwipeRevealAction(
                icon = COUIIcons.Refresh,
                label = if (checking) "检查中" else "检查",
                description = if (checking) "正在检查更新" else "刷新商店信息",
                onClick = { if (!checking) onRefresh() },
            ),
        )
    }

    SwipeRevealBox(
        actions = swipeActions,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        state = swipeState,
        style = SwipeRevealDefaults.largeActionStyle(),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            "${active.source.label}应用商店",
                            modifier = Modifier.weight(1f, fill = false),
                            style = COUITheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val tagLabel = when {
                            checking -> "检查中"
                            hasUpdate -> "发现新版本"
                            else -> "已是最新"
                        }
                        Box(
                            Modifier
                                .clip(rememberSquircleShape(6.dp))
                                .background(
                                    if (hasUpdate) COUITheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else COUITheme.colorScheme.secondaryContainer,
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                tagLabel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (hasUpdate) COUITheme.colorScheme.primary
                                else COUITheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                            )
                        }
                    }

                    val verText = if (active.versionName.isNotBlank()) {
                        "${active.versionName} (${active.versionCode})"
                    } else {
                        active.versionCode.toString()
                    }
                    val subtitle = buildString {
                        append("最新: $verText")
                        if (active.sizeBytes > 0L) {
                            append(" · ${InAppUpdater.formatBytes(active.sizeBytes)}")
                        }
                    }
                    Text(
                        subtitle,
                        style = COUITheme.textStyles.body2,
                        color = COUITheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(8.dp))
                val dlState = ApkDownloadManager.stateOf(installedApp.packageName, active.versionCode)
                SplitApkDownloadPill(
                    state = dlState,
                    idleText = if (hasUpdate) "更新" else "下载",
                    options = sourceOptions,
                    onSelectSource = onSelectStore,
                    onClick = {
                        val localPkg = StorePackage(
                            packageName = installedApp.packageName,
                            versionCode = installedApp.versionCode,
                            versionName = installedApp.versionName,
                        )
                        ApkDownloadManager.startOrToggle(
                            context = context,
                            repository = container.repository,
                            userAgent = container.settings.deviceParams.userAgent,
                            packageName = installedApp.packageName,
                            appId = 0,
                            versionCode = active.versionCode,
                            appName = installedApp.appName.ifBlank { active.displayName },
                            versionName = active.versionName,
                            logo = active.iconUrl,
                            sourceLabel = active.source.label,
                            resolveDownload = {
                                val resolved = container.storeUpdates.resolveDownload(active, localPkg)
                                ResolvedApkDownload(
                                    url = resolved.url,
                                    headers = resolved.headers,
                                    expectedDigest = resolved.expectedDigest,
                                )
                            },
                        )
                    },
                )
            }

            if (notesText != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    notesText,
                    modifier = Modifier.fillMaxWidth().clickable { notesExpanded = !notesExpanded },
                    style = COUITheme.textStyles.body2,
                    color = COUITheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = if (notesExpanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun GitHubSourceStatusCard(
    installedApp: InstalledApp,
    source: GitHubUpdateSource,
    checking: Boolean,
    result: GitHubCheckResult?,
    onRefresh: () -> Unit,
    onEdit: () -> Unit,
) {
    val container = LocalApp.current
    val context = LocalContext.current
    val abis = remember { android.os.Build.SUPPORTED_ABIS.toList() }
    var notesExpanded by remember { mutableStateOf(false) }

    val success = result as? GitHubCheckResult.Success
    val failed = result as? GitHubCheckResult.Failed
    val release = success?.release
    val asset = remember(release, abis) { release?.pickApkAsset(abis) }
    val linkColor = COUITheme.colorScheme.primary
    val notesText = remember(release?.notes, linkColor) {
        release?.let { buildLinkedReleaseText(it.notes, linkColor) }
    }
    val swipeState = rememberSwipeRevealState()
    val swipeActions = remember(onRefresh, onEdit, checking) {
        listOf(
            SwipeRevealAction(
                icon = COUIIcons.Edit,
                label = "编辑",
                description = "编辑更新源",
                onClick = onEdit,
            ),
            SwipeRevealAction(
                icon = COUIIcons.Refresh,
                label = if (checking) "检查中" else "检查",
                description = if (checking) "正在检查更新" else "检查更新",
                onClick = { if (!checking) onRefresh() },
            ),
        )
    }

    SwipeRevealBox(
        actions = swipeActions,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        state = swipeState,
        style = SwipeRevealDefaults.largeActionStyle(),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            source.repo,
                            modifier = Modifier.weight(1f, fill = false),
                            style = COUITheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val tagLabel = when {
                            checking -> "检查中"
                            success?.hasUpdate == true -> "发现新版本"
                            success != null -> "已是最新"
                            else -> null
                        }
                        if (tagLabel != null) {
                            Box(
                                Modifier
                                    .clip(rememberSquircleShape(6.dp))
                                    .background(
                                        if (success?.hasUpdate == true) COUITheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else COUITheme.colorScheme.secondaryContainer,
                                    )
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    tagLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (success?.hasUpdate == true) COUITheme.colorScheme.primary
                                    else COUITheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    val subtitle = when {
                        checking && release == null -> "正在检查更新…"
                        failed != null -> failed.message
                        release != null -> buildString {
                            append("最新: ${release.displayVersion}")
                            if (asset != null) {
                                append(" · ${InAppUpdater.formatBytes(asset.sizeBytes)}")
                            } else {
                                append(" · 未包含 APK 附件")
                            }
                        }
                        else -> "已添加外部更新源"
                    }
                    Text(
                        subtitle,
                        style = COUITheme.textStyles.body2,
                        color = if (failed != null) COUITheme.colorScheme.error
                        else COUITheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (release != null) {
                    Spacer(Modifier.width(8.dp))
                    if (asset != null) {
                        val dlState = ApkDownloadManager.stateOf(installedApp.packageName, release.stateKey)
                        ApkDownloadPill(
                            state = dlState,
                            idleText = if (success.hasUpdate) "更新" else "下载",
                            onClick = {
                                ApkDownloadManager.startOrToggle(
                                    context = context,
                                    repository = container.repository,
                                    userAgent = container.settings.deviceParams.userAgent,
                                    packageName = installedApp.packageName,
                                    appId = 0,
                                    versionCode = release.stateKey,
                                    appName = installedApp.appName,
                                    versionName = release.displayVersion,
                                    directUrl = asset.downloadUrl,
                                    sourceLabel = "GitHub",
                                )
                            },
                        )
                    } else {
                        TextButton(
                            text = "打开发布页",
                            onClick = rememberHapticClick { context.openBrowser(release.htmlUrl) },
                        )
                    }
                }
            }

            if (notesText != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    notesText,
                    modifier = Modifier.fillMaxWidth().clickable { notesExpanded = !notesExpanded },
                    style = COUITheme.textStyles.body2,
                    color = COUITheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = if (notesExpanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GitHubSourceBindDialog(
    appName: String,
    existing: GitHubUpdateSource?,
    onDismiss: () -> Unit,
    onSave: (repoInput: String, includePrerelease: Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    var repoText by remember(existing) { mutableStateOf(existing?.repo.orEmpty()) }
    var includePrerelease by remember(existing) { mutableStateOf(existing?.includePrerelease ?: false) }
    val haptic = LocalHapticFeedback.current
    val textMargin = DialogDefaults.insideMargin.width
    val isDark = COUITheme.colorScheme.background.luminance() < 0.5f
    val recommendColors = ButtonDefaults.textButtonColorsPrimary(
        color = if (isDark) Color(0xFF1A8CFF) else Color(0xFF0080FF),
    )
    val checkboxColors = CheckboxDefaults.checkboxColors(
        uncheckedBackgroundColor = COUITheme.colorScheme.onBackgroundVariant.copy(alpha = 0.45f),
    )

    OverlayDialog(
        show = true,
        title = if (existing == null) "添加外部更新源" else "管理外部更新源",
        summary = "为 $appName 添加外部更新源以检查更新",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = onDismiss,
    ) {
        Column {
            Column(Modifier.fillMaxWidth().padding(horizontal = textMargin)) {
                TextField(
                    value = repoText,
                    onValueChange = { repoText = it },
                    label = "owner/repo 或 GitHub 仓库链接",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .toggleable(
                            value = includePrerelease,
                            interactionSource = null,
                            indication = null,
                            role = Role.Checkbox,
                            onValueChange = {
                                includePrerelease = it
                                haptic.performHapticFeedback(
                                    if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
                                )
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        state = ToggleableState(includePrerelease),
                        onClick = null,
                        colors = checkboxColors,
                    )
                    Text(
                        "包含预发布版本 (Pre-release)",
                        fontSize = 14.sp,
                        color = COUITheme.colorScheme.onBackgroundVariant,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            DialogButtonBar(
                negative = if (existing != null) {
                    DialogButtonBarAction(text = "移除", onClick = onRemove)
                } else {
                    DialogButtonBarAction(text = "取消", onClick = onDismiss)
                },
                positive = DialogButtonBarAction(
                    text = "保存并检查",
                    recommended = true,
                    enabled = GitHubReleaseMatcher.normalizeRepo(repoText) != null,
                    onClick = { onSave(repoText, includePrerelease) },
                ),
                recommendColors = recommendColors,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** Coolapk `/v6/apk/detail` sends `comment_status` (snake_case), with `commentStatus` as fallback. */
internal fun Entity.apkCommentStatus(): Int = int("comment_status") ?: int("commentStatus") ?: 0

/** True when the remote APK version code is strictly newer than the installed local package. */
internal fun Entity.hasNewerVersionThan(localApp: InstalledApp?): Boolean {
    val installedCode = localApp?.versionCode ?: return false
    val remoteCode = long("apkversioncode") ?: return false
    return remoteCode > installedCode
}

@Composable
private fun ApkHeader(
    app: Entity,
    localApp: InstalledApp?,
    activeStoreMatch: StoreUpdate?,
    downloadState: ApkDownloadState,
    sourceOptions: List<DownloadSourceOption>,
    onSelectSource: (String) -> Unit,
    onOpenIcon: () -> Unit,
    onDownload: () -> Unit,
) {
    val activeVersionCode = activeStoreMatch?.versionCode ?: (app.long("apkversioncode") ?: 0L)
    val hasUpdate = localApp != null && activeVersionCode > localApp.versionCode
    val remoteVersion = if (activeStoreMatch != null) {
        "${activeStoreMatch.versionName}(${activeStoreMatch.versionCode})"
    } else {
        "${app.string("apkversionname")}(${app.string("apkversioncode")})"
    }
    val versionLine = if (hasUpdate) {
        "版本: ${localApp.versionName}(${localApp.versionCode}) > $remoteVersion"
    } else {
        "版本: $remoteVersion"
    }
    val sizeText = activeStoreMatch?.sizeBytes?.takeIf { it > 0L }?.let(InAppUpdater::formatBytes)
        ?: app.string("apksize")
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp), insideMargin = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NetworkImage(
                app.logo,
                Modifier
                    .size(72.dp)
                    .imageOrigin(app.logo, 17.dp)
                    .clip(rememberSquircleShape(17.dp))
                    .clickable(onClick = onOpenIcon),
                contentDescription = app.title,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        app.title,
                        modifier = Modifier.weight(1f, fill = false),
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = COUITheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (activeStoreMatch != null) {
                        Box(
                            Modifier
                                .clip(rememberSquircleShape(6.dp))
                                .background(COUITheme.colorScheme.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                activeStoreMatch.source.label,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = COUITheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            versionLine,
                            style = COUITheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                            color = COUITheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(1.dp))
                        val updateDateText = app.long("lastupdate")?.let { fromToday(it) } ?: "未知"
                        Text(
                            listOfNotNull(sizeText.takeIf { it.isNotEmpty() }, updateDateText).joinToString(" · "),
                            style = COUITheme.textStyles.footnote2,
                            color = COUITheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (app.entityType == "apk") {
                        Spacer(Modifier.width(8.dp))
                        SplitApkDownloadPill(
                            state = downloadState,
                            idleText = if (hasUpdate) "更新" else "下载",
                            options = sourceOptions,
                            onSelectSource = onSelectSource,
                            onClick = onDownload,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StateBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun CommentFooter(viewModel: FeedListViewModel) {
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        when (val status = viewModel.footer) {
            FooterStatus.Idle, FooterStatus.Loading -> InfiniteProgressIndicator()
            FooterStatus.End -> Text(
                "没有更多了",
                style = COUITheme.textStyles.footnote1,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
            )
            is FooterStatus.Filtered -> TextButton(
                text = "已过滤 ${status.count} 条，点击继续加载",
                onClick = viewModel::continueFiltered,
            )
            is FooterStatus.Error -> TextButton(
                text = "${status.message}，点击重试",
                onClick = viewModel::retryFooter,
            )
        }
    }
}
