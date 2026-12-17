package app.awavenue.c001apk.ui.app

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.awavenue.c001apk.platform.InstalledApp
import app.awavenue.c001apk.platform.installedApps
import app.awavenue.c001apk.ui.common.AppPullToRefresh
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.common.SquircleBitmapImage
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.toImageBitmap
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.ScrollBehavior
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.ChevronForward
import io.github.suqi8.coui.kmp.squircle.squircleSurface
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private class AppRow(val app: InstalledApp, val icon: ImageBitmap?)

/** Applies the bottom bar's filter, keeping the loader's newest-first order when nothing is set. */
private fun List<AppRow>.matching(query: String, sort: AppSort, ascending: Boolean): List<AppRow> {
    val filtered = if (query.isEmpty()) {
        this
    } else {
        filter {
            it.app.appName.contains(query, ignoreCase = true) ||
                it.app.packageName.contains(query, ignoreCase = true)
        }
    }
    val ordered = when (sort) {
        AppSort.Name -> filtered.sortedBy { it.app.appName.lowercase() }
        AppSort.Recent -> filtered.sortedBy { it.app.lastUpdateTime }
        AppSort.Size -> filtered.sortedBy { it.app.apkSize }
    }
    return if (ascending) ordered else ordered.asReversed()
}

private val AppCardRadius = 17.dp

internal fun cardListPosition(index: Int, count: Int): CardListPosition = when {
    count <= 1 -> CardListPosition.Full
    index == 0 -> CardListPosition.Head
    index == count - 1 -> CardListPosition.Tail
    else -> CardListPosition.Middle
}

/**
 * The card's surface for one row of the single long list card. A `Modifier` rather than a `Shape`
 * because only two of the four corners are rounded per row, and COUI's continuous corner is
 * per-corner in the modifier API only.
 */
@Composable
internal fun Modifier.groupedCardSurface(
    index: Int,
    count: Int,
    color: androidx.compose.ui.graphics.Color,
    radius: Dp = AppCardRadius,
): Modifier = when {
    count <= 1 -> squircleSurface(color, radius)
    index == 0 -> squircleSurface(
        color = color,
        topStart = radius,
        topEnd = radius,
        bottomEnd = 0.dp,
        bottomStart = 0.dp,
    )
    index == count - 1 -> squircleSurface(
        color = color,
        topStart = 0.dp,
        topEnd = 0.dp,
        bottomEnd = radius,
        bottomStart = radius,
    )
    else -> background(color)
}

@Composable
fun AppListPage(
    returnTop: ReturnTopController?,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior? = null,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val filter = LocalAppFilter.current
    val listState = rememberLazyListState()
    BindScrollToTop(listState)

    var rows by remember { mutableStateOf<List<AppRow>?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var attempts by remember { mutableStateOf(0) }

    LaunchedEffect(attempts) {
        // The app list is a slow start, and the Flutter client keeps it off the first frame too.
        if (attempts == 0) delay(500)
        refreshing = rows != null
        val result = withContext(Dispatchers.IO) {
            runCatching { installedApps(context) }
        }
        result
            .onSuccess { installed ->
                rows = withContext(Dispatchers.Default) {
                    installed.map { AppRow(it, it.icon?.toImageBitmap()) }
                }
                failure = null
            }
            .onFailure { failure = it.message ?: "加载失败，请重试" }
        refreshing = false
    }

    if (returnTop != null) {
        LaunchedEffect(listState, returnTop) {
            returnTop.events.collect {
                if (listState.firstVisibleItemIndex > 20) {
                    listState.scrollToItem(20)
                }
                listState.animateScrollToItem(0)
                attempts++
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            failure != null -> CenterBox(contentPadding) {
                EmptyState(
                    title = "加载失败",
                    subtitle = failure,
                    actionText = "重试",
                    onActionClick = { attempts++ },
                )
            }
            rows == null -> CenterBox(contentPadding) { InfiniteProgressIndicator() }
            rows.isNullOrEmpty() -> CenterBox(contentPadding) {
                EmptyState(title = "暂无内容", actionText = "刷新", onActionClick = { attempts++ })
            }
            else -> {
                val apps = rows.orEmpty()
                val query = filter.query.trim()
                val matched = remember(apps, query, filter.sort, filter.ascending) {
                    apps.matching(query, filter.sort, filter.ascending)
                }
                val itemPlacementSpec = remember {
                    spring<IntOffset>(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    )
                }
                var filterInitialized by remember { mutableStateOf(false) }
                LaunchedEffect(query, filter.sort, filter.ascending) {
                    if (!filterInitialized) {
                        filterInitialized = true
                        return@LaunchedEffect
                    }
                    if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                        listState.animateScrollToItem(0)
                    }
                }
                AppPullToRefresh(
                    isRefreshing = refreshing,
                    onRefresh = { attempts++ },
                    contentPadding = contentPadding,
                    topAppBarScrollBehavior = scrollBehavior,
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .overScrollVertical()
                            .then(
                                if (scrollBehavior != null) {
                                    Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                                } else {
                                    Modifier
                                },
                            ),
                        contentPadding = contentPadding,
                    ) {
                        item(key = "app-list-title") {
                            SmallTitle(
                                if (query.isEmpty()) {
                                    "已安装应用 · ${matched.size}"
                                } else {
                                    "筛选结果 · ${matched.size}"
                                },
                            )
                        }
                        if (matched.isEmpty()) {
                            item(key = "app-list-empty") {
                                EmptyState(
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = tween(180),
                                            fadeOutSpec = tween(140),
                                            placementSpec = itemPlacementSpec,
                                        )
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                    title = "没有匹配的应用",
                                    subtitle = "换个关键词，或者清空筛选",
                                    actionText = "清空筛选",
                                    onActionClick = { filter.query = "" },
                                )
                            }
                        } else {
                            itemsIndexed(matched, key = { _, row -> row.app.packageName }) { index, row ->
                                AppRowItem(
                                    row = row,
                                    surfaceModifier = Modifier.groupedCardSurface(
                                        index = index,
                                        count = matched.size,
                                        color = COUITheme.colorScheme.surfaceContainer,
                                    ),
                                    cardListPosition = cardListPosition(index, matched.size),
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(180),
                                        fadeOutSpec = tween(140),
                                        placementSpec = itemPlacementSpec,
                                    ),
                                ) {
                                    navigator.push(Route.Apk(row.app.packageName))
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
private fun AppRowItem(
    row: AppRow,
    surfaceModifier: Modifier,
    cardListPosition: CardListPosition,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val icon = row.icon
    BasicComponent(
        // The rows stack without gaps and only the outer edges are rounded, so the whole list
        // reads as one long card while each row still composes and recycles on its own.
        modifier = modifier
            .padding(horizontal = 12.dp)
            .then(surfaceModifier),
        cardListPosition = cardListPosition,
        showDivider = true,
        centerStartAction = true,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        startAction = if (icon != null) {
            {
                SquircleBitmapImage(
                    bitmap = icon,
                    cornerRadius = 10.dp,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
            }
        } else {
            null
        },
        endActions = {
            Icon(
                COUIIcons.ChevronForward,
                contentDescription = null,
                tint = COUITheme.colorScheme.onSurfaceSecondary,
            )
        },
        onClick = rememberHapticClick(onClick = onClick),
    ) {
        Text(
            text = row.app.appName,
            style = COUITheme.textStyles.headline1,
            fontWeight = FontWeight.SemiBold,
            color = COUITheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = row.app.packageName,
            style = COUITheme.textStyles.footnote1,
            color = COUITheme.colorScheme.onSurfaceVariantSummary,
        )
        if (row.app.versionName.isNotEmpty()) {
            Spacer(Modifier.height(1.dp))
            Text(
                text = "v${row.app.versionName}",
                style = COUITheme.textStyles.footnote2.copy(
                    fontSize = 11.5.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = COUITheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun CenterBox(contentPadding: PaddingValues, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) { content() }
}
