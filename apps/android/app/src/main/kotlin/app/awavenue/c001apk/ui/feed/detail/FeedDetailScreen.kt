package app.awavenue.c001apk.ui.feed.detail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awavenue.c001apk.data.Protocol
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.network.ApiFailure
import app.awavenue.c001apk.network.ApiFailureKind
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppFloatingActionButton
import app.awavenue.c001apk.ui.common.AppIcons
import app.awavenue.c001apk.ui.common.AppPullToRefresh
import app.awavenue.c001apk.ui.common.CounterButton
import app.awavenue.c001apk.ui.common.DeleteConfirmationDialog
import app.awavenue.c001apk.ui.common.appTabRowColors
import app.awavenue.c001apk.ui.common.MoreMenu
import app.awavenue.c001apk.ui.common.NetworkImage
import app.awavenue.c001apk.ui.common.copyText
import app.awavenue.c001apk.ui.common.fromToday
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.rememberCapsuleShape
import app.awavenue.c001apk.ui.common.rememberDeleteConfirmation
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.rememberLinkOpener
import app.awavenue.c001apk.ui.common.rememberSquircleShape
import app.awavenue.c001apk.ui.common.shareText
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.feed.AccountCollectionsSheet
import app.awavenue.c001apk.ui.feed.FeedActions
import app.awavenue.c001apk.ui.feed.FeedCard
import app.awavenue.c001apk.ui.feed.FeedVoteContent
import app.awavenue.c001apk.ui.feed.FooterStatus
import app.awavenue.c001apk.ui.feed.ImageGrid
import app.awavenue.c001apk.ui.feed.ListStatus
import app.awavenue.c001apk.ui.feed.ReplyCard
import app.awavenue.c001apk.ui.feed.VoteActions
import app.awavenue.c001apk.ui.feed.voteSelectedIds
import app.awavenue.c001apk.ui.feed.reply.EditFeedInput
import app.awavenue.c001apk.ui.feed.reply.ReplyComposerSheet
import app.awavenue.c001apk.ui.feed.reply.ReplyTarget
import app.awavenue.c001apk.ui.layout.LocalActiveDivisionGap
import app.awavenue.c001apk.ui.layout.LocalInDetailPane
import app.awavenue.c001apk.ui.layout.LocalScreenConfig
import app.awavenue.c001apk.ui.layout.rememberHorizontalSafePadding
import app.awavenue.c001apk.ui.layout.shouldSplitDetailScreen
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.LocalReadingSidebar
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.nav.rememberPageListState
import app.awavenue.c001apk.ui.nav.rememberPageScrollBehavior
import app.awavenue.c001apk.ui.text.FeedText
import app.awavenue.c001apk.ui.text.HtmlText
import app.awavenue.c001apk.ui.text.HtmlTextDefaults
import app.awavenue.c001apk.ui.theme.CappedChromeFontDensity
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.CircularProgressIndicator
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import app.awavenue.c001apk.ui.common.TopBarIconButton
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.LocalScrollToTopController
import io.github.suqi8.coui.kmp.basic.ListDetailViewDefaults
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Reply
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.overlay.OverlayLoadingDialog
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val CardPadding = 12.dp

/**
 * [preview] is the list entry the post was opened from; it stands in for the post while it loads.
 * [replyId] is the reply a notification pointed at; the page opens on the replies with it first.
 */
@Composable
fun FeedDetailScreen(id: String, preview: Entity? = null, replyId: String = "") {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel = viewModel(key = "feed-detail-$id-$replyId") {
        FeedDetailViewModel(id, app.repository, app.settings, app.history, app.blacklist, app.contentFilter, replyId)
    }
    val backdrop = rememberGlassBackdrop()
    val scrollBehavior = rememberPageScrollBehavior("feed-detail")
    val listState = rememberPageListState("feed-detail")
    val postListState = rememberPageListState("feed-detail-post")
    val screenConfig = LocalScreenConfig.current
    val inDetailPane = LocalInDetailPane.current
    val isSplitLandscape = shouldSplitDetailScreen(
        isWide = screenConfig.isWide,
        inDetailPane = inDetailPane,
        mode = app.settings.wideFeedLayoutMode,
    )
    BindScrollToTop(listState)
    val scrollToTopController = LocalScrollToTopController.current
    val scope = rememberCoroutineScope()

    var menuOpen by remember { mutableStateOf(false) }
    var collectionsOpen by remember { mutableStateOf(false) }
    var showSource by remember { mutableStateOf(false) }
    var accountDialog by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<ReplyTarget?>(null) }
    var editingFeed by remember { mutableStateOf<EditFeedInput?>(null) }
    var loadingEdit by remember { mutableStateOf(false) }
    var fabVisible by remember { mutableStateOf(true) }
    val deleteConfirm = rememberDeleteConfirmation()

    LaunchedEffect(viewModel.notice) {
        viewModel.notice?.let {
            context.toast(it)
            viewModel.notice = null
        }
    }
    LaunchedEffect(viewModel.refreshError) {
        viewModel.refreshError?.let {
            context.toast(it)
            viewModel.refreshError = null
        }
    }
    LaunchedEffect(viewModel.scrollToAnchor, isSplitLandscape) {
        if (!viewModel.scrollToAnchor) return@LaunchedEffect
        if (isSplitLandscape) {
            listState.animateScrollToItem(0)
        } else {
            // The reply header sits right after the body; landing on it keeps the sort tabs in view
            // with the anchor straight below.
            val header = if (viewModel.articles.isEmpty()) 1 else viewModel.articles.size + 2
            snapshotFlow { listState.layoutInfo.totalItemsCount > header + 1 }.first { it }
            listState.animateScrollToItem(header)
        }
        scrollBehavior.state.contentOffset = -listState.layoutInfo.viewportSize.height.toFloat()
        viewModel.onAnchorScrolled()
    }
    LaunchedEffect(listState, viewModel) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount > 0 && last >= layout.totalItemsCount - 3
        }.distinctUntilChanged().filter { it }.collect { viewModel.loadMoreReplies() }
    }
    LaunchedEffect(listState) {
        var previous = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { current ->
                val movedDown = current.first > previous.first ||
                    (current.first == previous.first && current.second > previous.second)
                if (movedDown != !fabVisible) fabVisible = !movedDown
                previous = current
            }
    }

    val scrolledPastHeader by remember(isSplitLandscape) {
        derivedStateOf {
            val state = if (isSplitLandscape) postListState else listState
            state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 50
        }
    }

    Scaffold(
        edgeToEdge = true,
        modifier = Modifier.fillMaxSize(),
        topBar = {
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                SmallTopAppBar(
                    modifier = Modifier.pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { scrollToTopController.triggerScrollToTop() })
                    },
                    title = when {
                        scrolledPastHeader -> viewModel.feedUsername
                        viewModel.feed == null -> preview?.string("feedTypeName").orEmpty()
                        else -> viewModel.feedTypeName.orEmpty()
                    },
                    gradientGlass = true,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        TopBarIconButton(onClick = { navigator.pop() }) {
                            Icon(COUIIcons.ChevronBackward, contentDescription = "返回")
                        }
                    },
                    actions = {
                        // Only present when this page sits in the wide-screen pane, where there is
                        // a list beside it to give the width to.
                        val readingSidebar = LocalReadingSidebar.current
                        if (readingSidebar != null) {
                            TopBarIconButton(onClick = readingSidebar::toggle) {
                                Icon(
                                    COUIIcons.ChevronBackward,
                                    contentDescription = if (readingSidebar.hidden) "显示信息流" else "收起信息流",
                                    modifier = Modifier.rotate(if (readingSidebar.hidden) 0f else 180f),
                                )
                            }
                        }
                        if (viewModel.feed != null) {
                            if (viewModel.isPublic && app.session.isLogin) {
                                TopBarIconButton(
                                    onClick = { accountDialog = true },
                                    enabled = !viewModel.isLoadingDetail,
                                ) {
                                    if (viewModel.isLoadingDetail) {
                                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(COUIIcons.Info, contentDescription = "账号信息暂不可用")
                                    }
                                }
                            }
                            ContentExportButton(viewModel.feed, viewModel.articles)
                            Box {
                                TopBarIconButton(onClick = { menuOpen = true }) {
                                    Icon(COUIIcons.More, contentDescription = "更多")
                                }
                                val isOwnFeed = viewModel.feedUid.isNotEmpty() && viewModel.feedUid == app.session.uid
                                MoreMenu(
                                    show = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                    groups = buildList {
                                        add(
                                            buildList {
                                                add("复制" to { context.copyText(viewModel.shareUrl) })
                                                if (isOwnFeed) {
                                                    add("编辑" to {
                                                        if (!loadingEdit) {
                                                            loadingEdit = true
                                                            scope.launch {
                                                                try {
                                                                    val detail = app.repository.feedChangeDetail(viewModel.id)
                                                                    val reason = EditFeedInput.unavailableReason(detail)
                                                                    if (reason != null) {
                                                                        context.toast(reason)
                                                                    } else {
                                                                        editingFeed = EditFeedInput.fromChangeDetail(detail)
                                                                    }
                                                                } catch (e: CancellationException) {
                                                                    throw e
                                                                } catch (e: Exception) {
                                                                    context.toast(ApiFailure.from(e).message)
                                                                } finally {
                                                                    loadingEdit = false
                                                                }
                                                            }
                                                        }
                                                    })
                                                }
                                                add("分享" to { context.shareText(viewModel.shareUrl) })
                                                add((if (viewModel.isFav) "取消本地收藏" else "本地收藏") to viewModel::toggleFav)
                                                add("添加到账号收藏夹" to {
                                                    if (app.session.isLogin) {
                                                        collectionsOpen = true
                                                    } else {
                                                        context.toast("请先登录后使用账号收藏夹")
                                                    }
                                                })
                                                if (viewModel.hasMarkdown) {
                                                    add((if (showSource) "格式化显示" else "查看原文") to { showSource = !showSource })
                                                }
                                            },
                                        )
                                        add(
                                            listOf(
                                                (if (viewModel.isBlocked) "取消屏蔽" else "屏蔽") to viewModel::toggleBlock,
                                                "举报" to {
                                                    if (viewModel.feedUid.isNotEmpty()) {
                                                        navigator.push(Route.Web(viewModel.reportUrl))
                                                    }
                                                },
                                            ),
                                        )
                                        if (isOwnFeed) {
                                            add(
                                                listOf(
                                                    "删除" to {
                                                        deleteConfirm.ask("动态") {
                                                            scope.launch {
                                                                try {
                                                                    val result = app.repository.deleteFeed(viewModel.id)
                                                                    if (result.message.isNotEmpty()) {
                                                                        context.toast(result.message)
                                                                    } else {
                                                                        FeedActions.removeFeed(viewModel.id)
                                                                        context.toast(result.count.ifEmpty { "已删除" })
                                                                        navigator.pop()
                                                                    }
                                                                } catch (e: CancellationException) {
                                                                    throw e
                                                                } catch (e: Exception) {
                                                                    context.toast(ApiFailure.from(e).message)
                                                                }
                                                            }
                                                        }
                                                    },
                                                ),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            val haptic = LocalHapticFeedback.current
            AppFloatingActionButton(
                visible = viewModel.feed != null && fabVisible,
                backdrop = backdrop,
                onClick = {
                    val currentFeed = viewModel.feed
                    val vote = currentFeed?.let { VoteActions.voteFor(it) ?: it.vote }
                    if (!app.session.isLogin) {
                        context.toast("请先登录后回复")
                    } else if (
                        currentFeed?.isVoteFeed == true &&
                        vote != null &&
                        vote.voteSelectedIds().isNotEmpty() &&
                        vote.int("user_vote_comment_status") != 1
                    ) {
                        replyTarget = ReplyTarget(
                            id = "",
                            type = "voteComment",
                            targetType = "",
                            targetId = "",
                            title = "发表投票观点",
                            feedType = "voteComment",
                            fid = currentFeed.id,
                            isAnonymous = vote.int("user_anonymous_status") == 1,
                        )
                    } else {
                        replyTarget = ReplyTarget(
                            id = viewModel.id,
                            type = "feed",
                            targetType = "",
                            targetId = "",
                            title = viewModel.feedUsername,
                            feedType = "feed",
                        )
                    }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val targetIndex = if (isSplitLandscape) {
                        0
                    } else if (viewModel.articles.isEmpty()) {
                        1
                    } else {
                        viewModel.articles.size + 2
                    }
                    scope.launch {
                        listState.animateScrollToItem(targetIndex)
                        val viewportHeight = listState.layoutInfo.viewportSize.height
                        if (viewportHeight > 0) {
                            scrollBehavior.state.contentOffset = -viewportHeight.toFloat()
                        }
                    }
                },
                icon = COUIIcons.Reply,
                contentDescription = "回复",
            )
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            Box(Modifier.fillMaxSize().glassSource(backdrop)) {
                val activeFeed = viewModel.feed ?: preview
                val isLoadingFeed = viewModel.feedStatus == ListStatus.Loading
                val showFeedList = viewModel.feedStatus == ListStatus.Content || (isLoadingFeed && preview != null)
                val showReplySkeleton = isLoadingFeed || viewModel.replyStatus == ListStatus.Loading
                val replyRevealAlpha = remember(id) { Animatable(if (showReplySkeleton) 0f else 1f) }
                val replyCrossfading by remember(replyRevealAlpha) {
                    derivedStateOf { replyRevealAlpha.value < 0.999f }
                }
                val keepReplyShimmer = showFeedList && (showReplySkeleton || replyCrossfading)
                val replyShimmerProgress = if (keepReplyShimmer) rememberReplyShimmerProgress() else null
                val replyShimmerColors = if (keepReplyShimmer) rememberReplyShimmerColors() else null
                LaunchedEffect(id, showReplySkeleton) {
                    if (showReplySkeleton) {
                        if (replyRevealAlpha.value != 0f) replyRevealAlpha.snapTo(0f)
                    } else if (replyRevealAlpha.value < 1f) {
                        replyRevealAlpha.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = ReplyRevealDurationMs,
                                easing = LinearOutSlowInEasing,
                            ),
                        )
                    }
                }

                when {
                    showFeedList && activeFeed != null && isSplitLandscape -> {
                        val safePadding = rememberHorizontalSafePadding()
                        val layoutDirection = LocalLayoutDirection.current
                        val leftSafePadding = safePadding.calculateLeftPadding(layoutDirection)
                        val rightSafePadding = safePadding.calculateRightPadding(layoutDirection)
                        val divisionGap = LocalActiveDivisionGap.current
                        val dividerSpacer = if (divisionGap != null) {
                            (divisionGap.second - divisionGap.first).coerceAtLeast(1f).dp
                        } else {
                            0.dp
                        }
                        Row(Modifier.fillMaxSize()) {
                            val leftPaneModifier = if (divisionGap != null) {
                                Modifier.width(divisionGap.first.dp).fillMaxHeight()
                            } else {
                                Modifier.weight(0.46f).fillMaxHeight()
                            }
                            LazyColumn(
                                state = postListState,
                                modifier = leftPaneModifier
                                    .overScrollVertical()
                                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                                contentPadding = PaddingValues(
                                    start = leftSafePadding,
                                    top = innerPadding.calculateTopPadding(),
                                    end = if (divisionGap != null) 0.dp else 6.dp,
                                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                                ),
                                userScrollEnabled = !isLoadingFeed,
                            ) {
                                feedBody(activeFeed, viewModel, showSource)
                            }
                            if (dividerSpacer > 0.dp) {
                                Spacer(Modifier.width(dividerSpacer).fillMaxHeight())
                            } else {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .width(1.dp)
                                        .background(COUITheme.colorScheme.dividerLine),
                                )
                            }
                            AppPullToRefresh(
                                isRefreshing = viewModel.isRefreshing,
                                onRefresh = viewModel::refreshReplies,
                                contentPadding = innerPadding,
                                topAppBarScrollBehavior = scrollBehavior,
                                modifier = Modifier.weight(0.54f).fillMaxHeight(),
                            ) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .overScrollVertical()
                                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                                    contentPadding = PaddingValues(
                                        start = if (divisionGap != null) 0.dp else 6.dp,
                                        top = innerPadding.calculateTopPadding(),
                                        end = maxOf(rightSafePadding, 8.dp),
                                        bottom = innerPadding.calculateBottomPadding() + 80.dp,
                                    ),
                                    userScrollEnabled = !isLoadingFeed,
                                ) {
                                    replySectionItems(
                                        id = id,
                                        activeFeed = activeFeed,
                                        viewModel = viewModel,
                                        showReplySkeleton = showReplySkeleton,
                                        replyCrossfading = replyCrossfading,
                                        replyRevealAlpha = replyRevealAlpha,
                                        replyShimmerProgress = replyShimmerProgress,
                                        replyShimmerColors = replyShimmerColors,
                                        onReplyTarget = { replyTarget = it },
                                    )
                                }
                            }
                        }
                    }

                    showFeedList && activeFeed != null -> {
                        // Keep the preview post and loaded full post inside the same LazyColumn slot
                        // so upgrading preview -> detail never tears down or flashes FeedDetailBody / ImageGrid.
                        AppPullToRefresh(
                            isRefreshing = viewModel.isRefreshing,
                            onRefresh = viewModel::refreshReplies,
                            contentPadding = innerPadding,
                            topAppBarScrollBehavior = scrollBehavior,
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .overScrollVertical()
                                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                                contentPadding = PaddingValues(
                                    top = innerPadding.calculateTopPadding(),
                                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                                ),
                                userScrollEnabled = !isLoadingFeed,
                            ) {
                                feedBody(activeFeed, viewModel, showSource)
                                replySectionItems(
                                    id = id,
                                    activeFeed = activeFeed,
                                    viewModel = viewModel,
                                    showReplySkeleton = showReplySkeleton,
                                    replyCrossfading = replyCrossfading,
                                    replyRevealAlpha = replyRevealAlpha,
                                    replyShimmerProgress = replyShimmerProgress,
                                    replyShimmerColors = replyShimmerColors,
                                    onReplyTarget = { replyTarget = it },
                                )
                            }
                        }
                    }

                    viewModel.feedStatus == ListStatus.Loading -> {
                        CenterBox(innerPadding) { InfiniteProgressIndicator() }
                    }

                    viewModel.feedStatus == ListStatus.Empty -> CenterBox(innerPadding) {
                        EmptyState(
                            title = "暂无内容",
                            actionText = "刷新",
                            onActionClick = { viewModel.loadFeed() },
                        )
                    }

                    viewModel.feedStatus is ListStatus.Error -> {
                        val status = viewModel.feedStatus as ListStatus.Error
                        val challenge = viewModel.feedFailureKind in setOf(ApiFailureKind.Captcha, ApiFailureKind.Authentication)
                        CenterBox(innerPadding) {
                            EmptyState(
                                title = status.message,
                                actionText = if (challenge) "验证" else "重试",
                                onActionClick = { viewModel.loadFeed(verify = challenge) },
                            )
                        }
                    }
                }
                // The reply bar is a plain list item: it scrolls away with the feed instead of
                // staying pinned under the app bar.
            }
        }
    }

    OverlayDialog(
        show = accountDialog,
        title = "账号信息暂不可用",
        summary = viewModel.accountDetailNotice,
        onDismissRequest = { accountDialog = false },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(text = "关闭", onClick = { accountDialog = false })
            Spacer(Modifier.width(8.dp))
            TextButton(
                text = "重试账号详情",
                onClick = {
                    accountDialog = false
                    viewModel.loadFeed(verify = true)
                },
            )
        }
    }

    replyTarget?.let { target ->
        ReplyComposerSheet(
            target = target,
            onDismiss = { replyTarget = null },
            onPosted = {
                val isVoteComment = target.feedType == "voteComment"
                replyTarget = null
                if (isVoteComment) {
                    viewModel.onVoteCommentPosted()
                } else {
                    viewModel.refreshReplies()
                }
            },
        )
    }

    editingFeed?.let { editing ->
        ReplyComposerSheet(
            target = ReplyTarget(feedType = editing.feedType),
            editingFeed = editing,
            onDismiss = { editingFeed = null },
            onEdited = { updated -> viewModel.onFeedEdited(updated) },
            onPosted = { editingFeed = null },
        )
    }

    OverlayLoadingDialog(show = loadingEdit, text = "正在加载动态信息")

    if (collectionsOpen) {
        AccountCollectionsSheet(
            feedId = viewModel.id,
            onDismiss = { collectionsOpen = false },
        )
    }

    DeleteConfirmationDialog(deleteConfirm)
}

private fun LazyListScope.replySectionItems(
    id: String,
    activeFeed: Entity,
    viewModel: FeedDetailViewModel,
    showReplySkeleton: Boolean,
    replyCrossfading: Boolean,
    replyRevealAlpha: Animatable<Float, *>,
    replyShimmerProgress: androidx.compose.runtime.State<Float>?,
    replyShimmerColors: Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color>?,
    onReplyTarget: (ReplyTarget) -> Unit,
) {
    item(key = "reply-header", contentType = "reply-header") {
        ReplyHeader(viewModel, previewFeed = activeFeed)
    }
    if (showReplySkeleton) {
        if (replyShimmerProgress != null && replyShimmerColors != null) {
            itemsIndexed(
                DetailReplySkeletonSpecs,
                key = { index, _ -> "reply-skeleton-$index" },
                contentType = { _, _ -> "reply-skeleton" },
            ) { _, spec ->
                ReplySkeletonRow(
                    spec = spec,
                    shimmerProgress = replyShimmerProgress,
                    shimmerColors = replyShimmerColors,
                )
            }
        }
        return
    }
    when (val replyStatus = viewModel.replyStatus) {
        ListStatus.Loading -> Unit
        ListStatus.Empty -> item(key = "reply-empty", contentType = "reply-state") {
            if (replyCrossfading && replyShimmerProgress != null && replyShimmerColors != null) {
                Box(Modifier.fillMaxWidth()) {
                    ReplyStateBox(
                        modifier = Modifier.graphicsLayer { alpha = replyRevealAlpha.value },
                    ) { Text("暂无内容") }
                    ReplySkeletonFadeOutStack(
                        specs = DetailReplySkeletonSpecs,
                        shimmerProgress = replyShimmerProgress,
                        shimmerColors = replyShimmerColors,
                        alphaProvider = { 1f - replyRevealAlpha.value },
                    )
                }
            } else {
                ReplyStateBox { Text("暂无内容") }
            }
        }
        is ListStatus.Error -> item(contentType = "reply-state") {
            ReplyStateBox(onClick = viewModel::refreshReplies) { Text(replyStatus.message) }
        }
        ListStatus.Content -> {
            itemsIndexed(
                viewModel.replies,
                key = { index, reply ->
                    reply.entityId.takeIf { it.isNotEmpty() }?.let { "r:$it" } ?: "reply-$index"
                },
                contentType = { _, item ->
                    if (item.entityType == "feed") "feed-comment" else "reply"
                },
            ) { index, reply ->
                val app = LocalApp.current
                val navigator = LocalNavigator.current
                ReplyRevealCrossfadeContainer(
                    crossfading = replyCrossfading,
                    revealAlpha = { replyRevealAlpha.value },
                    skeletonSpec = DetailReplySkeletonSpecs.getOrNull(index),
                    shimmerProgress = replyShimmerProgress,
                    shimmerColors = replyShimmerColors,
                ) {
                    if (reply.entityType == "feed") {
                        FeedCard(
                            feed = reply,
                            modifier = Modifier.padding(horizontal = CardPadding),
                        )
                    } else {
                        val highlight = remember { Animatable(0f) }
                        if (reply.id == viewModel.highlightReplyId) {
                            LaunchedEffect(Unit) {
                                highlight.snapTo(1f)
                                delay(1200)
                                highlight.animateTo(0f, tween(600))
                                viewModel.onAnchorHighlighted()
                            }
                        }
                        val highlightColor = COUITheme.colorScheme.primary
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    drawRect(highlightColor.copy(alpha = 0.12f * highlight.value))
                                }
                                .padding(vertical = 5.dp),
                        ) {
                            ReplyCard(
                                reply = reply,
                                onOpenFeed = {
                                    val url = reply.url.ifEmpty { "${Protocol.URL_COOLAPK}/feed/$id" }
                                    navigator.push(Route.Web(url))
                                },
                                isTopReply = reply.id == viewModel.pinnedReplyId,
                                canPin = viewModel.feedUid.isNotEmpty() &&
                                    viewModel.feedUid == app.session.uid,
                                onTogglePin = {
                                    val pinned = viewModel.pinnedReplyId == reply.id
                                    viewModel.onTogglePinReply(reply.id, !pinned)
                                },
                                onBlock = viewModel::onBlockReply,
                                onReply = { replyId, username, _ ->
                                    onReplyTarget(
                                        ReplyTarget(
                                            id = replyId,
                                            type = "reply",
                                            title = username,
                                            feedType = "feed",
                                        ),
                                    )
                                },
                                onDelete = viewModel::onDeleteReply,
                                onLike = { replyId, liked ->
                                    viewModel.onLike(replyId, liked, isFeed = false)
                                },
                                onShowReplies = {
                                    navigator.push(
                                        Route.Reply2Reply(
                                            id = it.id,
                                            replyId = viewModel.id,
                                            originUid = it.uid,
                                            origin = it,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }
            if (
                replyCrossfading &&
                viewModel.replies.size < DetailReplySkeletonSpecs.size &&
                replyShimmerProgress != null &&
                replyShimmerColors != null
            ) {
                item(key = "reply-skeleton-tail", contentType = "reply-skeleton") {
                    ReplySkeletonFadeOutStack(
                        specs = DetailReplySkeletonSpecs.drop(viewModel.replies.size),
                        shimmerProgress = replyShimmerProgress,
                        shimmerColors = replyShimmerColors,
                        alphaProvider = { 1f - replyRevealAlpha.value },
                    )
                }
            }
            item(contentType = "footer") {
                LaunchedEffect(viewModel.replies) { viewModel.loadMoreReplies() }
                ReplyFooter(viewModel.replyFooter, viewModel::retryReplyFooter)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.feedBody(
    feed: Entity,
    viewModel: FeedDetailViewModel,
    forcePlain: Boolean,
) {
    val vote = VoteActions.voteFor(feed) ?: feed.vote
    val voteContent: (@Composable () -> Unit)? = if (feed.isVoteFeed) {
        {
            val app = LocalApp.current
            val voteTitle = vote?.string("message_title")?.takeIf {
                it.isNotEmpty() && it != feed.messageTitle && it != feed.title
            }
            FeedVoteContent(
                vote = vote,
                title = voteTitle,
                canVote = app.session.isLogin,
                submitting = viewModel.submittingVote,
                refreshing = viewModel.isRefreshing,
                error = viewModel.voteError,
                onSubmit = viewModel::submitVote,
            )
        }
    } else {
        null
    }
    if (viewModel.articles.isEmpty()) {
        item(key = "feed", contentType = "feed") {
            FeedDetailBody(
                feed = feed,
                modifier = Modifier.padding(horizontal = CardPadding),
                forcePlain = forcePlain,
                voteContent = voteContent,
            )
        }
        return
    }
    item(contentType = "feed-header") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            FeedAuthorRow(feed, showDate = true)
        }
    }
    itemsIndexed(viewModel.articles, contentType = { _, article -> article.type }) { _, article ->
        ArticleBody(article, viewModel.articleImages, Modifier.padding(top = 12.dp), forcePlain = forcePlain)
    }
    item(contentType = "feed-footer") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            voteContent?.invoke()
            FeedCounters(
                feed,
                onLike = { viewModel.onLike(feed.id, feed.isLiked, isFeed = true) },
            )
            SectionBadgeRow(feed, Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun ReplyHeader(
    viewModel: FeedDetailViewModel,
    previewFeed: Entity? = null,
) {
    val activeFeed = viewModel.feed ?: previewFeed
    val isVoteFeed = activeFeed?.isVoteFeed == true
    val count = viewModel.replyCount.ifEmpty { activeFeed?.replyNum.orEmpty() }
    Column(
        Modifier
            .fillMaxWidth()
            .background(COUITheme.colorScheme.surface),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (isVoteFeed) "共 $count 条观点" else "共 $count 回复",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!isVoteFeed) {
                Spacer(Modifier.width(10.dp))
                // The same segmented capsule as the home bar, in the tiny style: three labels plus
                // the reply count have to share one line, so the count is measured first and the
                // capsule takes what is left.
                CappedChromeFontDensity {
                    TabRowWithContour(
                        tabs = ReplySortType.entries.map { it.label },
                        selectedTabIndex = viewModel.replySort.ordinal,
                        onTabSelected = { viewModel.selectReplySort(ReplySortType.entries[it]) },
                        colors = appTabRowColors(),
                        height = TabRowDefaults.TabRowWithContourTinyHeight,
                        cornerRadius = TabRowDefaults.TabRowWithContourTinyCornerRadius,
                        contourPadding = TabRowDefaults.TabRowWithContourTinyPadding,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** The body of the detail page without its reply list, reused wherever a feed is shown in full. */
@Composable
fun FeedDetailBody(
    feed: Entity,
    modifier: Modifier = Modifier,
    forcePlain: Boolean = false,
    voteContent: (@Composable () -> Unit)? = null,
) {
    val navigator = LocalNavigator.current
    // Upstream's feed content card copies its text on a long press but has no tap or ripple.
    Column(
        modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = {},
                onLongClick = { navigator.push(Route.Copy(feed.message)) },
            ),
    ) {
        Spacer(Modifier.height(12.dp))
        FeedAuthorRow(feed, showDate = true)
        if (feed.messageTitle.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            HtmlText(
                feed.messageTitle,
                style = HtmlTextDefaults.style().copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
        }
        if (feed.message.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            FeedText(feed.message, fontSize = 16.sp, forcePlain = forcePlain)
        }
        if (feed.picArr.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            ImageGrid(feed.picArr, onClick = { index -> navigator.push(Route.ImageView(feed.picArr, index)) })
        }
        if (feed.forwardSourceType.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            ForwardSource(feed.forwardSourceFeed)
        }
        if (feed.extraUrl.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            ExtraLink(feed)
        }
        val hotReply = feed.replyRows.firstOrNull()
        if (hotReply != null) {
            Spacer(Modifier.height(10.dp))
            val hotReplyPics = hotReply.picArr
            val hotReplyPic = if (hotReplyPics.isEmpty()) {
                ""
            } else {
                " <a href=\"${hotReply.pic}\">查看图片(${hotReplyPics.size})</a>"
            }
            InsetBlock(onLongClick = { navigator.push(Route.Copy(hotReply.message)) }) {
                HtmlText(
                    "<a href=\"/u/${hotReply.uid}\">${app.awavenue.c001apk.ui.text.escapeHtml(hotReply.username)}</a>: ${hotReply.message}$hotReplyPic",
                    style = COUITheme.textStyles.footnote1,
                    maxLines = 3,
                    onShowTotalReply = { navigator.push(Route.Feed(feed.id)) },
                    picArr = hotReplyPics,
                )
            }
        }
        if (voteContent != null) {
            voteContent()
        } else {
            Spacer(Modifier.height(10.dp))
        }
        FeedCounters(feed, onLike = null)
        SectionBadgeRow(feed, Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun FeedAuthorRow(feed: Entity, showDate: Boolean) {
    val navigator = LocalNavigator.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        NetworkImage(
            feed.userAvatar,
            Modifier
                .size(35.dp)
                .clip(CircleShape)
                .clickable { navigator.push(Route.User(feed.uid)) },
            contentDescription = feed.username,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(feed.username, style = COUITheme.textStyles.body1.copy(fontSize = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val info = listOfNotNull(
                fromToday(feed.dateline).takeIf { showDate && it.isNotEmpty() },
                "仅自己可见".takeIf { feed.isSelfOnly },
                stripHtml(feed.infoHtml).takeIf { it.isNotEmpty() },
                stripHtml(feed.deviceTitle).takeIf { it.isNotEmpty() },
            )
            if (info.isNotEmpty()) {
                Text(
                    info.joinToString("  "),
                    style = COUITheme.textStyles.footnote1,
                    color = COUITheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FeedCounters(feed: Entity, modifier: Modifier = Modifier, onLike: (() -> Unit)?) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            feed.string("ip_location").let { if (it.isEmpty()) "" else "发布于 $it" },
            modifier = Modifier.weight(1f),
            style = COUITheme.textStyles.footnote1,
            color = COUITheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (feed.replyNum.isNotEmpty()) {
            CounterButton(AppIcons.ChatBubbleOutlined, feed.replyNum, highlighted = false, onClick = null)
        }
        if (feed.likeNum.isNotEmpty()) {
            Spacer(Modifier.width(12.dp))
            CounterButton(
                if (feed.isLiked) AppIcons.ThumbUp else AppIcons.ThumbUpOutlined,
                feed.likeNum,
                feed.isLiked,
                onLike,
            )
        }
    }
}

@Composable
private fun ForwardSource(source: Entity?) {
    val navigator = LocalNavigator.current
    InsetBlock(
        onClick = source?.let { { navigator.push(Route.Feed(it.id)) } },
        onLongClick = source?.let { { navigator.push(Route.Copy(it.message)) } },
    ) {
        if (source == null) {
            Text("动态已被删除", color = COUITheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
            return@InsetBlock
        }
        val author = "<a href=\"/u/${source.uid}\">@${app.awavenue.c001apk.ui.text.escapeHtml(source.username)}</a>: "
        if (source.messageTitle.isNotEmpty()) {
            HtmlText(author + source.messageTitle, maxLines = 2)
            FeedText(source.message, preview = true, previewMaxLines = 6)
        } else {
            FeedText(author + "\n" + source.message, preview = true, previewMaxLines = 6)
        }
        if (source.picArr.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            ImageGrid(source.picArr, onClick = { navigator.push(Route.Feed(source.id)) })
        }
    }
}

@Composable
private fun ExtraLink(feed: Entity) {
    val openLink = rememberLinkOpener()
    InsetBlock(onClick = { openLink(feed.extraUrl, feed.extraTitle) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NetworkImage(feed.extraPic, Modifier.size(40.dp).clip(rememberSquircleShape(8.dp)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(feed.extraTitle.ifEmpty { feed.extraUrl }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    feed.extraUrl,
                    style = COUITheme.textStyles.footnote1,
                    color = COUITheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun InsetBlock(
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(rememberSquircleShape(12.dp))
            .background(COUITheme.colorScheme.surface)
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick)
                } else {
                    Modifier
                },
            )
            .padding(10.dp),
    ) { content() }
}

@Composable
private fun ReplyFooter(status: FooterStatus, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        when (status) {
            FooterStatus.Idle, FooterStatus.Loading -> InfiniteProgressIndicator()
            FooterStatus.End -> Text(
                "没有更多了",
                style = COUITheme.textStyles.footnote1,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
            )
            is FooterStatus.Filtered -> TextButton(
                text = "已过滤 ${status.count} 条，点击继续加载",
                onClick = onRetry,
            )
            is FooterStatus.Error -> TextButton(text = "${status.message}，点击重试", onClick = onRetry)
        }
    }
}

/** The 80dp slot the reply list shows instead of rows while it loads, is empty or failed. */
@Composable
private fun ReplyStateBox(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(80.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun CenterBox(contentPadding: PaddingValues, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private val tagPattern = Regex("<[^>]*>")

private fun stripHtml(html: String): String =
    tagPattern.replace(html, "").replace("&nbsp;", " ").replace("&amp;", "&").trim()

/**
 * The topic or product this post belongs to, right under the publish location the way the official
 * client shows it. Tapping it opens the section.
 */
@Composable
private fun SectionBadgeRow(feed: Entity, modifier: Modifier = Modifier) {
    val url = feed.string("turl")
    if (url.isEmpty()) return
    val title = feed.string("ttitle")
    val icon = feed.string("tpic")
    val openLink = rememberLinkOpener()
    Row(
        modifier = modifier
            .clip(rememberCapsuleShape())
            .background(COUITheme.colorScheme.surfaceContainerHigh)
            .clickable { openLink(url, title) }
            .padding(start = 5.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon.isNotEmpty()) {
            NetworkImage(icon, Modifier.size(22.dp).clip(CircleShape), contentDescription = title)
        } else {
            Text(
                "#",
                modifier = Modifier.size(22.dp),
                style = COUITheme.textStyles.footnote1,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            title,
            style = COUITheme.textStyles.footnote1,
            color = COUITheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
