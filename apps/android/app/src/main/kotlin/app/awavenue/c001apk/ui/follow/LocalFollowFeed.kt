package app.awavenue.c001apk.ui.follow

import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awavenue.c001apk.data.LocalFollowPager
import app.awavenue.c001apk.data.UserFeedFetcher
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.network.ApiFailure
import app.awavenue.c001apk.network.ApiFailureKind
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppPullToRefresh
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.feed.EntityItem
import app.awavenue.c001apk.ui.feed.FeedActions
import app.awavenue.c001apk.ui.feed.FeedListViewModel
import app.awavenue.c001apk.ui.feed.FooterStatus
import app.awavenue.c001apk.ui.feed.ListStatus
import app.awavenue.c001apk.ui.feed.PageLoader
import app.awavenue.c001apk.ui.layout.LocalActiveDivisionGap
import app.awavenue.c001apk.ui.layout.LocalInDetailPane
import app.awavenue.c001apk.ui.layout.LocalScreenConfig
import app.awavenue.c001apk.ui.layout.PinchColumnsContainer
import app.awavenue.c001apk.ui.layout.pinchReflowItemScale
import app.awavenue.c001apk.ui.layout.rememberHorizontalSafePadding
import app.awavenue.c001apk.ui.layout.rememberPinchReflowPlacementSpec
import app.awavenue.c001apk.ui.layout.rememberSingleColumnHorizontalPadding
import app.awavenue.c001apk.ui.layout.resolveEffectiveFeedColumns
import app.awavenue.c001apk.ui.layout.resolveGridHorizontalSpacing
import app.awavenue.c001apk.ui.layout.shouldUseWaterfallFeed
import app.awavenue.c001apk.ui.nav.LocalFeedListState
import app.awavenue.c001apk.ui.nav.LocalFeedStaggeredGridState
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.ScrollBehavior
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/**
 * Pages over the merged timelines of the local list. A refresh starts a new merge from the users
 * listed at that moment; a load that yields nothing because a read failed surfaces as an error, so
 * the footer offers a retry instead of claiming the list has ended.
 */
private class LocalFollowLoader(private val uids: () -> List<String>, private val fetch: UserFeedFetcher) : PageLoader {
    var warning by mutableStateOf<String?>(null)
        private set
    private var pager: LocalFollowPager? = null

    override suspend fun load(page: Int, firstItem: String?, lastItem: String?): List<Entity> {
        val current = pager?.takeIf { page > 1 } ?: LocalFollowPager(uids(), fetch).also { pager = it }
        val items = current.next()
        warning = current.warning
        current.warning?.let { if (items.isEmpty()) throw ApiFailure(ApiFailureKind.Transport, it) }
        return items
    }
}

/** Holds the loader beside the list's ViewModel, so both are cleared together. */
private class LocalFollowLoaderHolder(val loader: LocalFollowLoader) : ViewModel()

@Composable
fun LocalFollowFeed(
    returnTop: ReturnTopController?,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    viewModelKeyPrefix: String = "local-follow",
    header: (@Composable () -> Unit)? = null,
) {
    val app = LocalApp.current
    val settings = app.settings
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val label = localFollowLabel()
    val users = app.localFollow.users
    val screenConfig = LocalScreenConfig.current
    val inDetailPane = LocalInDetailPane.current
    val useWaterfall = shouldUseWaterfallFeed(
        isWide = screenConfig.isWide,
        mode = settings.wideFeedLayoutMode,
        inDetailPane = inDetailPane,
    )
    val useFoldableColumns = settings.foldableMode && screenConfig.isLargeDisplay
    val effectiveColumns = if (useWaterfall) {
        resolveEffectiveFeedColumns(
            screenConfig = screenConfig,
            foldableMode = settings.foldableMode,
            landscapeColumns = settings.landscapeFollowColumns,
            foldableColumns = settings.foldableFollowColumns,
        )
    } else {
        1
    }
    val onColumnsChange: (Int) -> Unit = { next ->
        if (useFoldableColumns) {
            settings.updateFoldableFollowColumns(next)
        } else {
            settings.updateLandscapeFollowColumns(next)
        }
    }
    val useMultiColumnGrid = useWaterfall && effectiveColumns >= 2

    val holder = viewModel(key = "$viewModelKeyPrefix-loader") {
        LocalFollowLoaderHolder(
            LocalFollowLoader(
                uids = { app.localFollow.users.map { it.uid }.filterNot(app.blacklist::isUserBlocked) },
                fetch = { uid, page, first, last -> app.repository.userFeed(uid, page, first, last, includeTop = false) },
            ),
        )
    }
    val viewModel = viewModel(key = viewModelKeyPrefix) { FeedListViewModel(holder.loader, app::contentGate) }
    val listState = rememberLazyListState()
    val gridState = rememberLazyStaggeredGridState()
    BindScrollToTop(listState, enabled = !useMultiColumnGrid)
    BindScrollToTop(gridState, enabled = useMultiColumnGrid)

    LaunchedEffect(viewModel) {
        snapshotFlow { app.localFollow.users.map { it.uid } to app.blacklist.userBlacklist }
            .distinctUntilChanged()
            .drop(1)
            .collect { viewModel.refresh() }
    }
    LaunchedEffect(viewModel.refreshError) {
        viewModel.refreshError?.let {
            context.toast(it)
            viewModel.refreshError = null
        }
    }
    LaunchedEffect(listState, viewModel, useMultiColumnGrid) {
        if (useMultiColumnGrid) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount > 0 && last >= layout.totalItemsCount - 4
        }.distinctUntilChanged().filter { it }.collect { viewModel.loadMore() }
    }
    LaunchedEffect(gridState, viewModel, useMultiColumnGrid) {
        if (!useMultiColumnGrid) return@LaunchedEffect
        snapshotFlow {
            val layout = gridState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount > 0 && last >= layout.totalItemsCount - 6
        }.distinctUntilChanged().filter { it }.collect { viewModel.loadMore() }
    }
    if (returnTop != null) {
        LaunchedEffect(listState, gridState, returnTop, useMultiColumnGrid) {
            returnTop.events.collect {
                scrollBehavior.state.contentOffset = 0f
                coroutineScope {
                    launch {
                        animate(scrollBehavior.state.heightOffset, 0f) { value, _ -> scrollBehavior.state.heightOffset = value }
                    }
                    if (useMultiColumnGrid) gridState.animateScrollToItem(0) else listState.animateScrollToItem(0)
                }
            }
        }
    }

    val shownItems = viewModel.items.filterNot(FeedActions::isRemoved)

    AppPullToRefresh(
        isRefreshing = viewModel.isRefreshing,
        onRefresh = viewModel::refresh,
        contentPadding = contentPadding,
        topAppBarScrollBehavior = scrollBehavior,
    ) {
        PinchColumnsContainer(
            enabled = useWaterfall,
            columns = effectiveColumns,
            onColumnsChange = onColumnsChange,
            scrollableState = if (useMultiColumnGrid) gridState else listState,
            hudTopOffset = contentPadding.calculateTopPadding() + 12.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (useMultiColumnGrid) {
                val divisionGap = LocalActiveDivisionGap.current
                val layoutDirection = LocalLayoutDirection.current
                val safePadding = rememberHorizontalSafePadding()
                val gridSpacing = resolveGridHorizontalSpacing(effectiveColumns, divisionGap)
                val verticalSpacing = if (effectiveColumns >= 3) 8.dp else 10.dp
                val placementSpec = rememberPinchReflowPlacementSpec()
                val gridPadding = remember(contentPadding, safePadding, layoutDirection) {
                    PaddingValues(
                        start = safePadding.calculateLeftPadding(layoutDirection) + 12.dp,
                        top = contentPadding.calculateTopPadding(),
                        end = safePadding.calculateRightPadding(layoutDirection) + 12.dp,
                        bottom = contentPadding.calculateBottomPadding(),
                    )
                }
                CompositionLocalProvider(
                    LocalFeedListState provides null,
                    LocalFeedStaggeredGridState provides gridState,
                ) {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(effectiveColumns),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .overScrollVertical()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = gridPadding,
                        horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                        verticalItemSpacing = verticalSpacing,
                    ) {
                        if (header != null) {
                            item(
                                key = "follow-selection-header",
                                span = StaggeredGridItemSpan.FullLine,
                                contentType = "follow-selection-header",
                            ) { header() }
                        }
                        item(
                            key = "catalog-header",
                            span = StaggeredGridItemSpan.FullLine,
                            contentType = "header",
                        ) {
                            Card(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                BasicComponent(
                                    title = "${label}动态",
                                    summary = "读取本机名单中的用户动态，不会同步账号关注",
                                    endActions = { TextButton(text = "管理", onClick = { navigator.push(Route.LocalFollowList) }) },
                                )
                                val warning = holder.loader.warning
                                if (warning != null && viewModel.status == ListStatus.Content) {
                                    BasicComponent(
                                        title = warning,
                                        endActions = { TextButton(text = "重试", onClick = viewModel::retryFooter) },
                                    )
                                }
                            }
                        }
                        when {
                            users.isEmpty() -> item(key = "empty", span = StaggeredGridItemSpan.FullLine, contentType = "empty") {
                                Text(
                                    if (app.session.isLogin) {
                                        "还没有悄悄关注的用户\n在设置中开启后，长按用户主页的关注按钮即可添加"
                                    } else {
                                        "还没有本地关注的用户\n在用户主页点击“本地关注”，即可在这里查看动态"
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                            else -> when (val status = viewModel.status) {
                                ListStatus.Loading -> item(key = "state", span = StaggeredGridItemSpan.FullLine, contentType = "loading") {
                                    Notice { InfiniteProgressIndicator() }
                                }
                                ListStatus.Empty -> item(key = "empty", span = StaggeredGridItemSpan.FullLine, contentType = "empty") {
                                    Notice { EmptyState(title = "暂无内容", actionText = "刷新", onActionClick = viewModel::refresh) }
                                }
                                is ListStatus.Error -> item(key = "state", span = StaggeredGridItemSpan.FullLine, contentType = "error") {
                                    Notice {
                                        EmptyState(
                                            title = "加载失败",
                                            subtitle = status.message,
                                            actionText = "重试",
                                            onActionClick = viewModel::refresh,
                                        )
                                    }
                                }
                                ListStatus.Content -> {
                                    staggeredItemsIndexed(
                                        shownItems,
                                        key = { _, item -> item.id },
                                        contentType = { _, item -> item.entityType },
                                    ) { index, item ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem(placementSpec = placementSpec)
                                                .pinchReflowItemScale(index = index, itemKey = item.id),
                                        ) {
                                            EntityItem(item, horizontalPadding = 0.dp)
                                        }
                                    }
                                    item(key = "footer", span = StaggeredGridItemSpan.FullLine, contentType = "footer") {
                                        Footer(viewModel.footer, viewModel::retryFooter, viewModel::continueFiltered)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val singleColHorizontal = if (useWaterfall) {
                    rememberSingleColumnHorizontalPadding()
                } else {
                    PaddingValues(horizontal = 12.dp)
                }
                val layoutDirection = LocalLayoutDirection.current
                val startPad = singleColHorizontal.calculateLeftPadding(layoutDirection)
                val endPad = singleColHorizontal.calculateRightPadding(layoutDirection)
                val placementSpec = rememberPinchReflowPlacementSpec()
                CompositionLocalProvider(
                    LocalFeedListState provides listState,
                    LocalFeedStaggeredGridState provides null,
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .overScrollVertical()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = contentPadding,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (header != null) {
                            item(key = "follow-selection-header", contentType = "follow-selection-header") {
                                header()
                            }
                        }
                        item(key = "catalog-header", contentType = "header") {
                            Card(Modifier.padding(start = startPad, end = endPad, top = 6.dp)) {
                                BasicComponent(
                                    title = "${label}动态",
                                    summary = "读取本机名单中的用户动态，不会同步账号关注",
                                    endActions = { TextButton(text = "管理", onClick = { navigator.push(Route.LocalFollowList) }) },
                                )
                                val warning = holder.loader.warning
                                if (warning != null && viewModel.status == ListStatus.Content) {
                                    BasicComponent(
                                        title = warning,
                                        endActions = { TextButton(text = "重试", onClick = viewModel::retryFooter) },
                                    )
                                }
                            }
                        }
                        when {
                            users.isEmpty() -> item(key = "empty", contentType = "empty") {
                                Text(
                                    if (app.session.isLogin) {
                                        "还没有悄悄关注的用户\n在设置中开启后，长按用户主页的关注按钮即可添加"
                                    } else {
                                        "还没有本地关注的用户\n在用户主页点击“本地关注”，即可在这里查看动态"
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                            else -> when (val status = viewModel.status) {
                                ListStatus.Loading -> item(key = "state", contentType = "loading") { Notice { InfiniteProgressIndicator() } }
                                ListStatus.Empty -> item(key = "empty", contentType = "empty") {
                                    Notice { EmptyState(title = "暂无内容", actionText = "刷新", onActionClick = viewModel::refresh) }
                                }
                                is ListStatus.Error -> item(key = "state", contentType = "error") {
                                    Notice {
                                        EmptyState(
                                            title = "加载失败",
                                            subtitle = status.message,
                                            actionText = "重试",
                                            onActionClick = viewModel::refresh,
                                        )
                                    }
                                }
                                ListStatus.Content -> {
                                    itemsIndexed(
                                        shownItems,
                                        key = { _, item -> item.id },
                                        contentType = { _, item -> item.entityType },
                                    ) { index, item ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem(placementSpec = placementSpec)
                                                .pinchReflowItemScale(index = index, itemKey = item.id)
                                                .padding(start = startPad, end = endPad),
                                        ) {
                                            EntityItem(item, horizontalPadding = 0.dp)
                                        }
                                    }
                                    item(key = "footer", contentType = "footer") {
                                        Footer(viewModel.footer, viewModel::retryFooter, viewModel::continueFiltered)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Notice(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun Footer(status: FooterStatus, onRetry: () -> Unit, onContinue: () -> Unit) {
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
                onClick = onContinue,
            )
            is FooterStatus.Error -> TextButton(text = "${status.message}，点击重试", onClick = onRetry)
        }
    }
}
