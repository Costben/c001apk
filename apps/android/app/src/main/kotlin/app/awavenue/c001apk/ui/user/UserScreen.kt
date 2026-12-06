package app.awavenue.c001apk.ui.user

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awavenue.c001apk.data.Protocol
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.network.ApiFailure
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppPullToRefresh
import app.awavenue.c001apk.ui.common.copyText
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.shareText
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.feed.EntityItem
import app.awavenue.c001apk.ui.feed.FeedActions
import app.awavenue.c001apk.ui.feed.FeedListViewModel
import app.awavenue.c001apk.ui.feed.FooterStatus
import app.awavenue.c001apk.ui.feed.ListStatus
import app.awavenue.c001apk.ui.feed.PageLoader
import app.awavenue.c001apk.ui.nav.FFFListType
import app.awavenue.c001apk.ui.nav.LocalAppBarBounds
import app.awavenue.c001apk.ui.nav.LocalCurrentBackStackEntry
import app.awavenue.c001apk.ui.nav.LocalFeedListState
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.LocalRouteTransition
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.nav.rememberPageListState
import app.awavenue.c001apk.ui.nav.rememberPageScrollBehavior
import app.awavenue.c001apk.ui.theme.isAppInDarkTheme
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlay
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.Icon
import app.awavenue.c001apk.ui.common.TopBarIconButton
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.ScrollBehavior
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.CouiSystemBarsEffect
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class UserMenuItem(val label: String) {
    Copy("复制"),
    Share("分享"),
    Block("屏蔽"),
    Unblock("取消屏蔽"),
    Report("举报"),
    Info("用户信息"),
}

/**
 * The header outlives the screen itself. A post pushed on top disposes the user page, and loading
 * it again on the way back put a spinner over the list every time the user returned.
 */
private class UserHeaderState(uid: String) : ViewModel() {
    val user = mutableStateOf<Entity?>(null)
    val error = mutableStateOf<String?>(null)
    val loading = mutableStateOf(true)
    val blocked = mutableStateOf(false)
    val resolvedUid = mutableStateOf(uid)
    val username = mutableStateOf("")
    val sampledCoverUrl = mutableStateOf<String?>(null)
    val coverBandDark = mutableStateOf(true)

    /** Set once the header has been fetched, so a return reuses it instead of loading it again. */
    var loaded = false
}

@Composable
fun UserScreen(uid: String) {
    val app = LocalApp.current
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = rememberPageScrollBehavior("user")
    val backdrop = rememberGlassBackdrop()
    val listState = rememberPageListState("user")
    BindScrollToTop(listState)
    val appBarBounds = LocalAppBarBounds.current

    // Kept in the entry's ViewModel store, so a post stacked on top does not reset the header.
    val header = viewModel(key = "user-header-$uid") { UserHeaderState(uid) }
    var user by header.user
    var error by header.error
    var loading by header.loading
    var blocked by header.blocked
    var resolvedUid by header.resolvedUid
    var username by header.username
    var menuOpen by remember(uid) { mutableStateOf(false) }
    var infoOpen by remember(uid) { mutableStateOf(false) }
    var headerRefreshing by remember(uid) { mutableStateOf(false) }

    val loadUser: suspend (Boolean) -> Unit = { silent ->
        val showSpinner = !silent && user == null
        if (showSpinner) {
            loading = true
            error = null
        } else {
            headerRefreshing = true
        }
        try {
            val data = app.repository.userSpace(uid)
            val nextUid = data.uid.ifEmpty { uid }
            val nextUsername = data.username
            val nextBlocked = app.blacklist.isUserBlocked(nextUid)
            if (resolvedUid != nextUid) resolvedUid = nextUid
            if (username != nextUsername) username = nextUsername
            if (blocked != nextBlocked) blocked = nextBlocked
            if (user?.json != data.json) user = data
            header.loaded = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = ApiFailure.from(e).message
            if (showSpinner) error = message else context.toast(message)
        } finally {
            if (showSpinner) loading = false
            headerRefreshing = false
        }
    }

    LaunchedEffect(uid) {
        if (!header.loaded) loadUser(false)
    }

    val density = LocalDensity.current
    val hasFeed = user != null && !blocked
    val coverUrl = user?.string("cover").orEmpty()
    val statusTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    var headerWidthPx by remember { mutableIntStateOf(0) }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    var coverBitmap by remember(coverUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(coverUrl, coverBitmap, headerWidthPx, headerHeightPx, statusTopPx) {
        if (coverUrl.isEmpty()) {
            header.sampledCoverUrl.value = ""
            header.coverBandDark.value = true
            return@LaunchedEffect
        }
        val bitmap = coverBitmap ?: return@LaunchedEffect
        if (headerWidthPx <= 0 || headerHeightPx <= 0 || statusTopPx <= 0f) return@LaunchedEffect
        val dark = withContext(Dispatchers.Default) {
            sampleCoverBandDark(
                bitmap = bitmap,
                containerWidthPx = headerWidthPx.toFloat(),
                containerHeightPx = headerHeightPx.toFloat(),
                bandBottomPx = statusTopPx,
            )
        }
        header.sampledCoverUrl.value = coverUrl
        header.coverBandDark.value = dark
    }

    val scrollAlpha = remember(listState, density, hasFeed) {
        {
            if (!hasFeed) {
                1f
            } else {
                val scrolled = if (listState.firstVisibleItemIndex > 0) {
                    Float.MAX_VALUE
                } else {
                    listState.firstVisibleItemScrollOffset.toFloat()
                }
                AppBarBlurOverlayDefaults.scrollAlpha(scrolled, density)
            }
        }
    }
    val scrolledPastCover by remember(scrollAlpha) {
        derivedStateOf { scrollAlpha() >= 0.45f }
    }
    val collapsed by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 240 }
    }

    val currentEntry = LocalCurrentBackStackEntry.current
    val routeTransition = LocalRouteTransition.current
    val isTopRoute = routeTransition?.preview != true &&
        currentEntry != null &&
        navigator.stack.lastOrNull() === currentEntry
    val darkTheme = isAppInDarkTheme(app.settings.darkMode)
    val coverBandDark = if (coverUrl.isEmpty()) {
        true
    } else if (header.sampledCoverUrl.value == coverUrl) {
        header.coverBandDark.value
    } else {
        true
    }
    val useWhiteStatusIcons = hasFeed && !scrolledPastCover && coverBandDark
    CouiSystemBarsEffect(
        darkStatusBarIcons = !(darkTheme || useWhiteStatusIcons),
        darkNavigationBarIcons = !darkTheme,
        active = { isTopRoute && routeTransition?.exiting?.invoke() != true },
    )

    var followBusy by remember(uid) { mutableStateOf(false) }

    val onLocalFollow: () -> Unit = onLocalFollow@{
        val data = user ?: return@onLocalFollow
        if (followBusy || (app.session.isLogin && !app.localFollow.secretEnabled)) return@onLocalFollow
        val following = app.localFollow.contains(resolvedUid)
        val label = if (app.session.isLogin) "悄悄关注" else "本地关注"
        runCatching {
            if (following) {
                app.localFollow.unfollow(resolvedUid)
            } else {
                app.localFollow.follow(resolvedUid, data.username, data.userAvatar)
            }
        }.onSuccess {
            context.toast(if (following) "已取消$label，仅修改本机名单" else "已$label，仅保存在本机，不会同步到账号")
        }.onFailure {
            context.toast("本地关注保存失败，请重试")
        }
    }

    val onFollow: () -> Unit = onFollow@{
        if (!app.session.isLogin) {
            onLocalFollow()
            return@onFollow
        }
        if (followBusy) return@onFollow
        followBusy = true
        val isFollow = user?.string("isFollow") == "1"
        scope.launch {
            runCatching { app.repository.followUser(resolvedUid, isFollow) }
                .onSuccess { result ->
                    val current = user
                    when {
                        result.message.isNotEmpty() -> context.toast(result.message)
                        result.data != null && current != null -> {
                            val value = result.count.ifEmpty { if (isFollow) "0" else "1" }
                            user = Entity(JsonObject(current.json + ("isFollow" to JsonPrimitive(value))))
                            context.toast(if (isFollow) "取消关注成功" else "关注成功")
                        }
                    }
                }
                .onFailure { context.toast(ApiFailure.from(it).message) }
            followBusy = false
        }
    }

    Scaffold(
        edgeToEdge = true,
        topBar = {
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                AppBarBlurOverlay(
                    modifier = Modifier.onGloballyPositioned {
                        appBarBounds.reportPage(
                            Route.User(uid),
                            it.positionInRoot().y + it.size.height,
                        )
                    },
                    containerColor = COUITheme.colorScheme.surface,
                    platformRenderer = false,
                    scrollFraction = scrollAlpha,
                ) {
                    SmallTopAppBar(
                        title = if (collapsed) username else "",
                        color = Color.Transparent,
                        dividerColor = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        scrollBehavior = scrollBehavior,
                        navigationIcon = {
                            TopBarIconButton(onClick = rememberHapticClick { navigator.pop() }) {
                                Icon(COUIIcons.ChevronBackward, contentDescription = "返回")
                            }
                        },
                        actions = {
                            if (user != null) {
                                if (!blocked) {
                                    TopBarIconButton(
                                        onClick = rememberHapticClick {
                                            navigator.push(
                                                Route.Search(title = username, pageType = "user", pageParam = resolvedUid),
                                            )
                                        },
                                    ) {
                                        Icon(COUIIcons.Search, contentDescription = "搜索")
                                    }
                                }
                                Box {
                                    TopBarIconButton(onClick = rememberHapticClick { menuOpen = true }) {
                                        Icon(COUIIcons.More, contentDescription = "更多")
                                    }
                                    UserMenu(
                                        show = menuOpen,
                                        blocked = blocked,
                                        onDismiss = { menuOpen = false },
                                        onSelect = { item ->
                                            menuOpen = false
                                            when (item) {
                                                UserMenuItem.Copy -> context.copyText(Protocol.shareLink("u", resolvedUid))
                                                UserMenuItem.Share -> context.shareText(Protocol.shareLink("u", resolvedUid))
                                                UserMenuItem.Block -> {
                                                    app.blacklist.blockUser(resolvedUid)
                                                    blocked = true
                                                }
                                                UserMenuItem.Unblock -> {
                                                    app.blacklist.unblockUser(resolvedUid)
                                                    blocked = false
                                                }
                                                UserMenuItem.Report ->
                                                    navigator.push(Route.Web(Protocol.reportLink(resolvedUid, isUser = true)))
                                                UserMenuItem.Info -> infoOpen = true
                                            }
                                        },
                                    )
                                }
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            val contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 10.dp)
            Box(Modifier.fillMaxSize().glassSource(backdrop)) {
                when {
                    loading -> CenterState(innerPadding) { InfiniteProgressIndicator() }
                    user == null -> CenterState(innerPadding) {
                        TextButton(
                            text = error ?: "暂无内容",
                            onClick = rememberHapticClick { scope.launch { loadUser(false) } },
                        )
                    }
                    blocked -> CenterState(innerPadding) {
                        Text("已屏蔽用户 $username", color = COUITheme.colorScheme.onSurfaceVariantSummary)
                    }
                    else -> {
                        val feed = viewModel(key = "user-feed-$resolvedUid") {
                            FeedListViewModel(
                                PageLoader { page, first, last -> app.repository.userFeed(resolvedUid, page, first, last) },
                                app::contentGate,
                            )
                        }
                        val refreshState = rememberFullPagePullToRefreshState()
                        val pullExpanding = refreshState.dragOffset > 0.5f && headerHeightPx > 0
                        UserFeed(
                            viewModel = feed,
                            listState = listState,
                            scrollBehavior = scrollBehavior,
                            contentPadding = contentPadding,
                            headerRefreshing = headerRefreshing,
                            refreshState = refreshState,
                            cover = coverUrl,
                            headerHeightPx = headerHeightPx,
                            onReloadUser = { scope.launch { loadUser(true) } },
                            header = {
                                user?.let { data ->
                                    UserInfoCard(
                                        user = data,
                                        onFollowClick = rememberHapticClick(onClick = onFollow),
                                        onLocalFollow = rememberHapticClick(onClick = onLocalFollow),
                                        onStatClick = { index ->
                                            val target = when (index) {
                                                UserStat.Feed -> FFFListType.Feed
                                                UserStat.Like -> FFFListType.Like
                                                UserStat.Follow -> FFFListType.UserFollow
                                                else -> FFFListType.Fan
                                            }
                                            navigator.push(Route.FFFList(target, uid = resolvedUid))
                                        },
                                        modifier = Modifier.onSizeChanged {
                                            headerWidthPx = it.width
                                            headerHeightPx = it.height
                                        },
                                        pullProgress = refreshState.pullProgress,
                                        hideInlineCover = pullExpanding,
                                        onCoverBitmapLoaded = { coverBitmap = it },
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    user?.takeIf { infoOpen }?.let { data ->
        OverlayDialog(
            show = true,
            title = data.username,
            onDismissRequest = { infoOpen = false },
            content = {
                Text(
                    userDetails(data),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                )
            },
        )
    }
}

@Composable
private fun UserMenu(
    show: Boolean,
    blocked: Boolean,
    onDismiss: () -> Unit,
    onSelect: (UserMenuItem) -> Unit,
) {
    // The menu carries one block row: 屏蔽 flips to 取消屏蔽 while the user is blocked. The enum's
    // Unblock entry is only the label that row switches to, not a second item.
    val items = UserMenuItem.entries
        .filterNot { it == UserMenuItem.Unblock }
        .map { if (it == UserMenuItem.Block && blocked) UserMenuItem.Unblock else it }
    OverlayListPopup(
        show = show,
        onDismissRequest = onDismiss,
        alignment = PopupPositionProvider.Align.End,
    ) {
        ListPopupColumn {
            items.forEachIndexed { index, item ->
                DropdownImpl(
                    item = DropdownItem(text = item.label),
                    optionSize = items.size,
                    isSelected = false,
                    index = index,
                    groupKey = "user-menu",
                    role = Role.Button,
                    onSelectedIndexChange = { onSelect(item) },
                )
            }
        }
    }
}

@Composable
private fun UserFeed(
    viewModel: FeedListViewModel,
    listState: LazyListState,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    headerRefreshing: Boolean,
    refreshState: io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshState,
    cover: String,
    headerHeightPx: Int,
    onReloadUser: () -> Unit,
    header: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LaunchedEffect(viewModel.refreshError) {
        viewModel.refreshError?.let {
            context.toast(it)
            viewModel.refreshError = null
        }
    }
    LaunchedEffect(listState, viewModel) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount > 0 && last >= layout.totalItemsCount - 4
        }.distinctUntilChanged().filter { it }.collect { viewModel.loadMore() }
    }

    AppPullToRefresh(
        isRefreshing = viewModel.isRefreshing || headerRefreshing,
        onRefresh = {
            onReloadUser()
            viewModel.refresh()
        },
        state = refreshState,
        contentPadding = PaddingValues(top = statusTop),
        topAppBarScrollBehavior = scrollBehavior,
        colors = fullPagePullToRefreshColors(
            backgroundColor = COUITheme.colorScheme.background,
            textColor = Color.White.copy(alpha = 0.9f),
            indicatorColor = Color.White,
        ),
        background = { state ->
            if (state.dragOffset > 0.5f && headerHeightPx > 0) {
                val expandedHeight = with(density) { (headerHeightPx + state.dragOffset).toDp() }
                val coverScale = 1f + (state.dragOffset / 600f).coerceIn(0f, 0.24f)
                UserCoverBackdrop(
                    cover = cover,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(expandedHeight),
                    scale = coverScale,
                )
            }
        },
    ) {
        CompositionLocalProvider(LocalFeedListState provides listState) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "header", contentType = "header") { header() }
                when (val status = viewModel.status) {
                    ListStatus.Loading -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                            InfiniteProgressIndicator()
                        }
                    }
                    ListStatus.Empty -> item(key = "empty") {
                        FeedMessage("暂无内容") { viewModel.refresh() }
                    }
                    is ListStatus.Error -> item(key = "error") {
                        FeedMessage(status.message) { viewModel.refresh() }
                    }
                    ListStatus.Content -> {
                        val visibleItems = viewModel.items.filterNot(FeedActions::isHidden)
                        itemsIndexed(
                            visibleItems,
                            key = { index, item ->
                                item.entityId.ifEmpty { item.id }.ifEmpty { "user-feed-$index" }
                            },
                            contentType = { _, item -> item.entityTemplate.ifEmpty { item.entityType } },
                        ) { _, item ->
                            EntityItem(item)
                        }
                        item(key = "footer", contentType = "footer") { FeedFooter(viewModel) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedMessage(message: String, onRetry: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
            .clickable(onClick = rememberHapticClick(onClick = onRetry)),
        contentAlignment = Alignment.Center,
    ) {
        Text(message, color = COUITheme.colorScheme.onSurfaceVariantSummary)
    }
}

@Composable
private fun FeedFooter(viewModel: FeedListViewModel) {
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
            is FooterStatus.Error -> TextButton(text = "${status.message}，点击重试", onClick = viewModel::retryFooter)
        }
    }
}

@Composable
private fun CenterState(innerPadding: PaddingValues, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(top = innerPadding.calculateTopPadding(), bottom = innerPadding.calculateBottomPadding()),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private fun userDetails(user: Entity): String {
    val gender = when (user.int("gender")) {
        1 -> "男"
        0 -> "女"
        else -> "未知"
    }
    val regdate = user.long("regdate") ?: 0L
    val nowSeconds = System.currentTimeMillis() / 1000
    val days = if (regdate == 0L) 0L else (nowSeconds - regdate) / 24 / 3600
    val registered = SimpleDateFormat("yyyy年MM月dd日 HH:mm:ss", Locale.CHINA).format(Date(regdate * 1000))
    return """
        |
        |uid: ${user.uid}
        |
        |等级: Lv.${user.string("level")}
        |
        |性别: $gender
        |
        |注册时长: $days 天
        |
        |注册时间: $registered
        |
    """.trimMargin()
}
