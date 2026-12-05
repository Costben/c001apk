package app.awavenue.c001apk.ui.app

import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awavenue.c001apk.data.Protocol
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.network.ApiFailure
import app.awavenue.c001apk.network.ApiFailureKind
import app.awavenue.c001apk.platform.ApkDownloadManager
import app.awavenue.c001apk.platform.ApkDownloadState
import app.awavenue.c001apk.platform.InstalledApp
import app.awavenue.c001apk.platform.ObservePackageInstallEvents
import app.awavenue.c001apk.platform.installedApp
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppBarTitleSize
import app.awavenue.c001apk.ui.common.AppFloatingActionButton
import app.awavenue.c001apk.ui.common.AppPullToRefresh
import app.awavenue.c001apk.ui.common.NetworkImage
import app.awavenue.c001apk.ui.common.copyText
import app.awavenue.c001apk.ui.common.fromToday
import app.awavenue.c001apk.ui.common.glassSource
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
import app.awavenue.c001apk.ui.theme.CappedChromeFontDensity
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.BindTopAppBarScrollReset
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import app.awavenue.c001apk.ui.common.TopBarIconButton
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBar
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Search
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
    BindTopAppBarScrollReset(scrollBehavior)

    val state = viewModel(key = "apk-detail-$packageName") { ApkDetailState(packageName) }
    var detail by state.detail
    var failure by state.failure
    var failureKind by state.failureKind
    var localApp by state.localApp
    var attempts by state.attempts
    var tab by state.tab
    var isFollow by state.isFollow
    var isBlocked by state.isBlocked
    var menu by remember { mutableStateOf(false) }
    var compose by remember { mutableStateOf(false) }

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
                ApkDownloadManager.onPackageInstalled(context, packageName, latest.versionCode)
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
    val downloadState = ApkDownloadManager.stateOf(packageName, remoteVersionCode)

    fun onDownloadClick() {
        ApkDownloadManager.startOrToggle(
            context = context,
            repository = app.repository,
            userAgent = app.settings.deviceParams.userAgent,
            packageName = packageName,
            appId = id.toIntOrNull() ?: 0,
            versionCode = remoteVersionCode,
        )
    }

    Scaffold(
        edgeToEdge = true,
        modifier = Modifier.fillMaxSize(),
        topBar = {
            val density = LocalDensity.current
            val materialScrollFraction = remember(scrollBehavior, density) {
                {
                    val ramp = TwoRowTopAppBarDefaults.scrollAlpha(
                        abs(scrollBehavior.state.contentOffset),
                        density,
                    )
                    MATERIAL_MIN_ALPHA + (1f - MATERIAL_MIN_ALPHA) * ramp
                }
            }
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                TwoRowTopAppBar(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned {
                            if (!isPreview) {
                                appBarBounds.reportPage(
                                    currentEntry?.route ?: Route.Apk(packageName),
                                    it.positionInRoot().y + it.size.height,
                                )
                            }
                        },
                    firstRowHeight = TwoRowTopAppBarDefaults.FirstRowHeight,
                    secondRowHeight = TabRowDefaults.TabRowWithContourHeight,
                    containerColor = COUITheme.colorScheme.surface,
                    backdrop = backdrop,
                    platformRenderer = false,
                    scrollFraction = materialScrollFraction,
                    secondRow = if (commentsOpen) {
                        {
                            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                CappedChromeFontDensity {
                                    TabRowWithContour(
                                        tabs = AppCommentTab.entries.map { it.label },
                                        selectedTabIndex = tab.ordinal,
                                        onTabSelected = { tab = AppCommentTab.entries[it] },
                                        modifier = Modifier.fillMaxWidth(),
                                        minWidth = 44.dp,
                                        segmentPadding = 8.dp,
                                        backdrop = backdrop,
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                    firstRow = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = TopAppBarDefaults.NavigationIconPadding,
                                    end = TopAppBarDefaults.ActionIconPadding,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TopBarIconButton(onClick = rememberHapticClick { navigator.pop() }) {
                                Icon(COUIIcons.ChevronBackward, contentDescription = "返回")
                            }
                            Text(
                                text = appName.ifEmpty { localApp?.appName.orEmpty() },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = TopAppBarDefaults.NavigationIconGap),
                                fontSize = with(density) { AppBarTitleSize.toSp() },
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            // The page's only retry lives here, on the state that failed; a page that
                            // loaded has nothing to refresh from the bar.
                            if (detail == null && failure != null) {
                                TopBarIconButton(onClick = rememberHapticClick { attempts++ }) {
                                    Icon(COUIIcons.Refresh, contentDescription = "重试")
                                }
                            }
                            if (detail != null) {
                                if (commentsOpen) {
                                    TopBarIconButton(
                                        onClick = rememberHapticClick {
                                            navigator.push(
                                                Route.Search(title = appName, pageType = "apk", pageParam = id),
                                            )
                                        },
                                    ) {
                                        Icon(COUIIcons.Search, contentDescription = "搜索")
                                    }
                                    Spacer(Modifier.width(TopAppBarDefaults.ActionMenuItemSpacing))
                                }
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
                                                add("复制" to { context.copyText(Protocol.shareLink("apk", id)) })
                                                add("分享" to { context.shareText(Protocol.shareLink("apk", id)) })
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
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            AppFloatingActionButton(
                visible = app.session.isLogin && detail != null && commentsOpen,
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
                            )
                            else -> EmptyState(
                                title = "加载失败",
                                subtitle = failure,
                            )
                        }
                    }
                    return@Box
                }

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
                                    downloadState = downloadState,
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
}

@Composable
private fun LocalApkFallback(
    app: InstalledApp,
    notListed: Boolean,
    message: String,
) {
    val context = LocalContext.current
    val icon = remember(app) { app.icon?.toImageBitmap(240) }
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
                        style = COUITheme.textStyles.body1,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        app.packageName,
                        style = COUITheme.textStyles.body2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "版本: ${app.versionName}(${app.versionCode})",
                        style = COUITheme.textStyles.body2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "大小: ${Formatter.formatShortFileSize(context, app.apkSize)}",
                        style = COUITheme.textStyles.body2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "更新时间: ${if (app.lastUpdateTime > 0) fromToday(app.lastUpdateTime / 1000) else "未知"}",
                        style = COUITheme.textStyles.body2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        Text(
            if (notListed) "酷安未收录该应用" else "无法获取酷安详情",
            modifier = Modifier.padding(horizontal = 24.dp),
            style = COUITheme.textStyles.body1,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (notListed) "已安装的 ${app.appName} 在酷安没有对应页面。" else message,
            modifier = Modifier.padding(horizontal = 24.dp),
            style = COUITheme.textStyles.body2,
            color = COUITheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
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
    downloadState: ApkDownloadState,
    onOpenIcon: () -> Unit,
    onDownload: () -> Unit,
) {
    val hasUpdate = app.hasNewerVersionThan(localApp)
    val remoteVersion = "${app.string("apkversionname")}(${app.string("apkversioncode")})"
    val versionLine = if (hasUpdate && localApp != null) {
        "版本: ${localApp.versionName}(${localApp.versionCode}) > $remoteVersion"
    } else {
        "版本: $remoteVersion"
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp), insideMargin = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NetworkImage(
                app.logo,
                Modifier
                    .size(80.dp)
                    .imageOrigin(app.logo, 18.dp)
                    .clip(rememberSquircleShape(18.dp))
                    .clickable(onClick = onOpenIcon),
                contentDescription = app.title,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    app.title,
                    style = COUITheme.textStyles.body1,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    versionLine,
                    style = COUITheme.textStyles.body2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "大小: ${app.string("apksize")}",
                            style = COUITheme.textStyles.body2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "更新时间: ${app.long("lastupdate")?.let { fromToday(it) } ?: "未知"}",
                            style = COUITheme.textStyles.body2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (app.entityType == "apk") {
                        Spacer(Modifier.width(8.dp))
                        ApkDownloadPill(
                            state = downloadState,
                            idleText = if (hasUpdate) "更新" else "下载",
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
