package app.awavenue.c001apk.ui.app

import android.os.Build
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.awavenue.c001apk.data.GitHubAppRelease
import app.awavenue.c001apk.data.GitHubReleaseMatcher
import app.awavenue.c001apk.data.InAppUpdater
import app.awavenue.c001apk.data.stores.HistoricalSourceOffer
import app.awavenue.c001apk.data.stores.HistoricalSourceTarget
import app.awavenue.c001apk.data.stores.HistoricalVersionGroup
import app.awavenue.c001apk.data.stores.StoreHistoryVersion
import app.awavenue.c001apk.data.stores.StorePackage
import app.awavenue.c001apk.data.stores.StoreSource
import app.awavenue.c001apk.data.stores.availableHistorySources
import app.awavenue.c001apk.data.stores.filterHistoricalGroups
import app.awavenue.c001apk.data.stores.mergeHistoricalVersions
import app.awavenue.c001apk.platform.ApkDownloadManager
import app.awavenue.c001apk.platform.ApkDownloadState
import app.awavenue.c001apk.platform.InstalledApp
import app.awavenue.c001apk.platform.ObservePackageInstallEvents
import app.awavenue.c001apk.platform.ResolvedApkDownload
import app.awavenue.c001apk.platform.installedApp
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.NetworkImage
import app.awavenue.c001apk.ui.common.TopBarIconButton
import app.awavenue.c001apk.ui.common.appDialogButtonColors
import app.awavenue.c001apk.ui.common.fromToday
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.openBrowser
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.rememberSquircleShape
import app.awavenue.c001apk.ui.common.toImageBitmap
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.nav.LocalFeedListState
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.nav.rememberPageListState
import app.awavenue.c001apk.ui.nav.rememberPageScrollBehavior
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Store
import io.github.suqi8.coui.kmp.overlay.OverlayAlertDialog
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PendingDowngradeDownload(
    val group: HistoricalVersionGroup,
    val offer: HistoricalSourceOffer,
    val installed: InstalledApp,
)

/**
 * Displays historical versions aggregated across archive-capable third-party stores (`Wandoujia`,
 * `F-Droid`, `IzzyOnDroid`) and current store/Coolapk offers, letting the user inspect version
 * metadata, filter or choose the download source per version, and download on demand.
 */
@Composable
fun ApkHistoryScreen(route: Route.ApkHistory) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backdrop = rememberGlassBackdrop()
    val scrollBehavior = rememberPageScrollBehavior("apk-history")
    val listState = rememberPageListState("apk-history:${route.packageName}")
    BindScrollToTop(listState)

    val githubSource = app.githubSources.sourceFor(route.packageName)
    val abis = remember { Build.SUPPORTED_ABIS.toList() }

    var localApp by remember(route.packageName) { mutableStateOf<InstalledApp?>(null) }
    var loading by remember(route.packageName) { mutableStateOf(true) }
    var loadingMore by remember(route.packageName) { mutableStateOf(false) }
    var refreshNonce by remember(route.packageName) { mutableIntStateOf(0) }
    var storeVersions by remember(route.packageName) { mutableStateOf<List<StoreHistoryVersion>>(emptyList()) }
    var githubReleases by remember(route.packageName) { mutableStateOf<List<GitHubAppRelease>>(emptyList()) }
    var githubError by remember(route.packageName) { mutableStateOf<String?>(null) }
    var githubPage by remember(route.packageName) { mutableIntStateOf(1) }
    var githubHasMore by remember(route.packageName) { mutableStateOf(false) }
    var failedSources by remember(route.packageName) { mutableStateOf<Map<StoreSource, String>>(emptyMap()) }
    var wdjAppId by remember(route.packageName) { mutableStateOf(route.wandoujiaAppId) }
    var wdjNextOffset by remember(route.packageName) { mutableStateOf<Int?>(null) }
    var selectedFilterSource by remember(route.packageName) { mutableStateOf<String?>(null) }
    var sourceSheetOpen by remember { mutableStateOf(false) }
    var pendingDowngrade by remember { mutableStateOf<PendingDowngradeDownload?>(null) }
    val perVersionSourceSelection = remember(route.packageName) { mutableStateMapOf<String, String>() }

    ObservePackageInstallEvents(context) { changedPkg ->
        if (changedPkg == null || changedPkg == route.packageName) {
            scope.launch {
                val installed = withContext(Dispatchers.IO) { installedApp(context, route.packageName) }
                localApp = installed
                if (installed != null) {
                    ApkDownloadManager.onPackageInstalled(
                        context = context,
                        packageName = route.packageName,
                        installedVersionCode = installed.versionCode,
                        installedLastUpdateTime = installed.lastUpdateTime,
                        fromInstallBroadcast = changedPkg != null,
                    )
                }
            }
        }
    }

    LaunchedEffect(route.packageName, refreshNonce, app.settings.enabledStoreSources, app.settings.coolapkUpdateSource, githubSource) {
        loading = true
        githubError = null
        try {
            val installed = withContext(Dispatchers.IO) { installedApp(context, route.packageName) }
            localApp = installed
            if (installed != null) {
                ApkDownloadManager.onPackageInstalled(
                    context = context,
                    packageName = route.packageName,
                    installedVersionCode = installed.versionCode,
                    installedLastUpdateTime = installed.lastUpdateTime,
                    fromInstallBroadcast = false,
                )
            }
            val (storeResult, ghOutcome) = coroutineScope {
                val storeDeferred = async {
                    app.storeUpdates.lookupHistory(
                        packageName = route.packageName,
                        wandoujiaAppId = route.wandoujiaAppId.takeIf { it > 0L } ?: wdjAppId,
                        installedVersionCode = installed?.versionCode ?: 1L,
                        installedVersionName = installed?.versionName.orEmpty(),
                    )
                }
                val ghDeferred = async {
                    githubSource?.let { src ->
                        runCatching { app.githubSources.fetchReleasesPage(src, page = 1) }
                    }
                }
                storeDeferred.await() to ghDeferred.await()
            }
            storeVersions = storeResult.versions
            failedSources = storeResult.failedSources
            if (storeResult.wandoujiaAppId > 0L) wdjAppId = storeResult.wandoujiaAppId
            wdjNextOffset = storeResult.wandoujiaNextOffset

            if (ghOutcome != null) {
                ghOutcome.onSuccess { page ->
                    githubReleases = page.items
                    githubPage = 1
                    githubHasMore = page.hasMore
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    githubReleases = emptyList()
                    githubHasMore = false
                    githubError = err.message ?: "GitHub Release 加载失败"
                }
            } else {
                githubReleases = emptyList()
                githubPage = 1
                githubHasMore = false
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            loading = false
        }
    }

    fun loadMoreHistory() {
        val nextWdj = wdjNextOffset
        val nextGhSource = githubSource?.takeIf { githubHasMore }
        if (nextWdj == null && nextGhSource == null) return
        if (loadingMore || loading) return
        loadingMore = true
        scope.launch {
            try {
                coroutineScope {
                    val wdjDeferred = nextWdj?.let { offset ->
                        async {
                            app.storeUpdates.loadMoreWandoujiaHistory(
                                packageName = route.packageName,
                                wandoujiaAppId = wdjAppId,
                                offset = offset,
                            )
                        }
                    }
                    val ghDeferred = nextGhSource?.let { src ->
                        async {
                            app.githubSources.fetchReleasesPage(src, page = githubPage + 1)
                        }
                    }
                    wdjDeferred?.await()?.let { page ->
                        if (page.appId > 0L) wdjAppId = page.appId
                        storeVersions = (storeVersions + page.items).distinctBy {
                            "${it.source.id}:${it.versionCode}:${it.downloadUrl}"
                        }
                        wdjNextOffset = page.nextOffset
                    }
                    ghDeferred?.await()?.let { page ->
                        githubReleases = (githubReleases + page.items).distinctBy { it.tagName }
                        githubPage++
                        githubHasMore = page.hasMore
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                context.toast(e.message ?: "加载更多历史版本失败")
            } finally {
                loadingMore = false
            }
        }
    }

    LaunchedEffect(listState, wdjNextOffset, githubHasMore, loading, loadingMore) {
        if ((wdjNextOffset == null && !githubHasMore) || loading || loadingMore) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount > 0 && last >= layout.totalItemsCount - 2
        }.distinctUntilChanged().filter { it }.collect {
            loadMoreHistory()
        }
    }

    val coolapkOffer = remember(
        route.coolapkAppId,
        route.coolapkVersionCode,
        route.coolapkVersionName,
        route.coolapkSize,
        route.logo,
        app.settings.coolapkUpdateSource,
    ) {
        val parsedAppId = route.coolapkAppId.toIntOrNull() ?: 0
        if (!app.settings.coolapkUpdateSource || parsedAppId <= 0 || route.coolapkVersionCode <= 0L) {
            null
        } else {
            HistoricalSourceOffer(
                sourceId = "coolapk",
                sourceLabel = "酷安",
                sortOrder = 0,
                versionName = route.coolapkVersionName,
                versionCode = route.coolapkVersionCode,
                sizeLabel = route.coolapkSize,
                iconUrl = route.logo,
                target = HistoricalSourceTarget.Coolapk(
                    appId = parsedAppId,
                    versionCode = route.coolapkVersionCode,
                ),
            )
        }
    }

    val enabledStoreIds = app.settings.enabledStoreSources
    val visibleStoreVersions = remember(storeVersions, enabledStoreIds) {
        storeVersions.filter { it.source.id in enabledStoreIds }
    }
    val groups = remember(coolapkOffer, visibleStoreVersions, githubReleases, abis) {
        mergeHistoricalVersions(
            coolapkOffer = coolapkOffer,
            storeVersions = visibleStoreVersions,
            githubReleases = githubReleases,
            deviceAbis = abis,
        )
    }
    val sourceFilters = remember(groups) { availableHistorySources(groups) }
    LaunchedEffect(sourceFilters, selectedFilterSource) {
        if (selectedFilterSource != null && sourceFilters.none { it.first == selectedFilterSource }) {
            selectedFilterSource = null
        }
    }
    val visibleGroups = remember(groups, selectedFilterSource) {
        filterHistoricalGroups(groups, selectedFilterSource)
    }
    val displayAppName = remember(route.appName, storeVersions, localApp) {
        route.appName.ifBlank {
            storeVersions.firstNotNullOfOrNull { it.displayName.takeIf(String::isNotBlank) }
                ?: localApp?.appName?.takeIf(String::isNotBlank)
                ?: route.packageName
        }
    }
    val resolvedLogo = remember(route.logo, storeVersions) {
        route.logo.ifBlank { storeVersions.firstNotNullOfOrNull { it.iconUrl.takeIf(String::isNotBlank) }.orEmpty() }
    }

    fun startOfferDownload(group: HistoricalVersionGroup, offer: HistoricalSourceOffer) {
        when (val target = offer.target) {
            is HistoricalSourceTarget.Coolapk -> {
                ApkDownloadManager.startOrToggle(
                    context = context,
                    repository = app.repository,
                    userAgent = app.settings.deviceParams.userAgent,
                    packageName = route.packageName,
                    appId = target.appId,
                    versionCode = target.versionCode,
                    appName = displayAppName,
                    versionName = offer.versionName.ifBlank { group.versionName },
                    logo = resolvedLogo,
                    sourceLabel = offer.sourceLabel,
                )
            }

            is HistoricalSourceTarget.Store -> {
                val installed = localApp
                val localPkg = StorePackage(
                    packageName = route.packageName,
                    versionCode = installed?.versionCode ?: 0L,
                    versionName = installed?.versionName.orEmpty(),
                )
                val storeUpdate = target.version.toStoreUpdate()
                ApkDownloadManager.startOrToggle(
                    context = context,
                    repository = app.repository,
                    userAgent = app.settings.deviceParams.userAgent,
                    packageName = route.packageName,
                    appId = 0,
                    versionCode = target.version.versionCode,
                    appName = displayAppName,
                    versionName = target.version.versionName.ifBlank { group.versionName },
                    logo = resolvedLogo.ifBlank { target.version.iconUrl },
                    sourceLabel = offer.sourceLabel,
                    resolveDownload = {
                        val resolved = app.storeUpdates.resolveDownload(storeUpdate, localPkg)
                        ResolvedApkDownload(
                            url = resolved.url,
                            headers = resolved.headers,
                            expectedDigest = resolved.expectedDigest,
                        )
                    },
                )
            }

            is HistoricalSourceTarget.GitHub -> {
                val asset = target.asset
                if (asset == null) {
                    context.openBrowser(target.release.htmlUrl)
                    return
                }
                ApkDownloadManager.startOrToggle(
                    context = context,
                    repository = app.repository,
                    userAgent = app.settings.deviceParams.userAgent,
                    packageName = route.packageName,
                    appId = 0,
                    versionCode = target.release.stateKey,
                    appName = displayAppName,
                    versionName = target.release.displayVersion,
                    logo = resolvedLogo,
                    directUrl = asset.downloadUrl,
                    sourceLabel = offer.sourceLabel,
                )
            }
        }
    }

    fun offerStateKey(group: HistoricalVersionGroup, offer: HistoricalSourceOffer): Long = when (val target = offer.target) {
        is HistoricalSourceTarget.Coolapk -> target.versionCode
        is HistoricalSourceTarget.Store -> target.version.versionCode
        is HistoricalSourceTarget.GitHub -> target.release.stateKey
    }

    fun isOlderThanInstalled(installed: InstalledApp, group: HistoricalVersionGroup, offer: HistoricalSourceOffer): Boolean {
        return when (val target = offer.target) {
            is HistoricalSourceTarget.GitHub -> {
                if (target.asset == null) return false
                if (GitHubReleaseMatcher.isSameVersion(installed.versionName, target.release)) return false
                !GitHubReleaseMatcher.isNewerRelease(installed.versionName, target.release)
            }

            is HistoricalSourceTarget.Coolapk,
            is HistoricalSourceTarget.Store,
            -> group.versionCode > 0L && group.versionCode < installed.versionCode
        }
    }

    fun handleOfferAction(group: HistoricalVersionGroup, offer: HistoricalSourceOffer) {
        val target = offer.target
        if (target is HistoricalSourceTarget.GitHub && target.asset == null) {
            context.openBrowser(target.release.htmlUrl)
            return
        }
        val currentState = ApkDownloadManager.stateOf(route.packageName, offerStateKey(group, offer))
        val installed = localApp
        val isIdle = currentState is ApkDownloadState.Idle || currentState is ApkDownloadState.Failed
        if (isIdle && installed != null && isOlderThanInstalled(installed, group, offer)) {
            pendingDowngrade = PendingDowngradeDownload(group = group, offer = offer, installed = installed)
            return
        }
        startOfferDownload(group, offer)
    }

    Scaffold(
        edgeToEdge = true,
        modifier = Modifier.fillMaxSize(),
        topBar = {
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                SmallTopAppBar(
                    title = "历史版本",
                    gradientGlass = true,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        TopBarIconButton(onClick = rememberHapticClick { navigator.pop() }) {
                            Icon(COUIIcons.ChevronBackward, contentDescription = "返回")
                        }
                    },
                    actions = {
                        TopBarIconButton(onClick = rememberHapticClick { sourceSheetOpen = true }) {
                            Icon(COUIIcons.Store, contentDescription = "更新源设置")
                        }
                        TopBarIconButton(
                            onClick = rememberHapticClick {
                                if (!loading) refreshNonce++
                            },
                        ) {
                            Icon(COUIIcons.Refresh, contentDescription = "刷新")
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            Box(Modifier.fillMaxSize().glassSource(backdrop)) {
                CompositionLocalProvider(LocalFeedListState provides listState) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .overScrollVertical()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = PaddingValues(
                            top = innerPadding.calculateTopPadding() + 12.dp,
                            bottom = innerPadding.calculateBottomPadding() + 20.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "app-summary", contentType = "app-summary") {
                            HistoryAppHeaderCard(
                                appName = displayAppName,
                                packageName = route.packageName,
                                logo = resolvedLogo,
                                installed = localApp,
                                githubRepo = githubSource?.repo,
                                versionCount = visibleGroups.size,
                            )
                        }

                        if (sourceFilters.isNotEmpty()) {
                            item(key = "source-filter", contentType = "source-filter") {
                                HistorySourceFilterRow(
                                    sources = sourceFilters,
                                    selectedSourceId = selectedFilterSource,
                                    onSelect = { selectedFilterSource = it },
                                )
                            }
                        }

                        when {
                            loading && groups.isEmpty() -> item(key = "loading") {
                                Box(
                                    Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    InfiniteProgressIndicator()
                                }
                            }

                            visibleGroups.isEmpty() -> item(key = "empty") {
                                val failureHint = buildList {
                                    githubError?.let { add("GitHub：$it") }
                                    failedSources.entries.forEach { add("${it.key.label}：${it.value}") }
                                }.joinToString("\n").ifBlank {
                                    "当前启用的应用商店（豌豆荚 / F-Droid / IzzyOnDroid 等）" +
                                        (githubSource?.let { "及 GitHub (${it.repo})" } ?: "") +
                                        "未收录该应用，或可点击右上角调整下载源后重试"
                                }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 32.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EmptyState(
                                        title = "暂无可下载版本",
                                        subtitle = failureHint,
                                        actionText = "重试",
                                        onActionClick = { refreshNonce++ },
                                    )
                                }
                            }

                            else -> {
                                items(
                                    items = visibleGroups,
                                    key = { it.key },
                                    contentType = { "history-version" },
                                ) { group ->
                                    val preferredSourceId = selectedFilterSource
                                        ?: perVersionSourceSelection[group.key]
                                    val activeOffer = group.offers.firstOrNull { it.sourceId == preferredSourceId }
                                        ?: group.offers.first()
                                    val dlState = ApkDownloadManager.stateOf(route.packageName, offerStateKey(group, activeOffer))
                                    HistoryVersionCard(
                                        group = group,
                                        activeOffer = activeOffer,
                                        installed = localApp,
                                        coolapkVersionCode = route.coolapkVersionCode,
                                        downloadState = dlState,
                                        onSelectSource = { sourceId ->
                                            perVersionSourceSelection[group.key] = sourceId
                                        },
                                        onActionClick = { handleOfferAction(group, activeOffer) },
                                    )
                                }

                                if (wdjNextOffset != null || githubHasMore) {
                                    item(key = "load-more") {
                                        Box(
                                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (loadingMore) {
                                                InfiniteProgressIndicator()
                                            } else {
                                                TextButton(
                                                    text = "加载更多历史版本",
                                                    onClick = ::loadMoreHistory,
                                                )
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
    }

    pendingDowngrade?.let { pending ->
        val installed = pending.installed
        val selectedLabel = if (pending.group.versionCode > 0L) {
            "v${pending.group.versionName} (${pending.group.versionCode})"
        } else {
            pending.group.versionName
        }
        @Suppress("OPT_IN_USAGE")
        OverlayAlertDialog(
            buttonColors = appDialogButtonColors(),
            show = true,
            title = "降级安装提示",
            summary = "所选版本 $selectedLabel 低于当前已安装的 v${installed.versionName} (${installed.versionCode})。\n\nAndroid 系统通常不允许直接降级覆盖安装，下载完成后如需安装可能需要先卸载当前版本。是否从「${pending.offer.sourceLabel}」下载该版本？",
            confirmText = "下载",
            cancelText = "取消",
            onConfirm = {
                val target = pending
                pendingDowngrade = null
                startOfferDownload(target.group, target.offer)
            },
            onCancel = { pendingDowngrade = null },
        )
    }

    if (sourceSheetOpen) {
        val initialCoolapk = remember(sourceSheetOpen) { app.settings.coolapkUpdateSource }
        val initialStores = remember(sourceSheetOpen) { app.settings.enabledStoreSources }
        UpdateSourcePickerSheet(
            coolapkEnabled = app.settings.coolapkUpdateSource,
            enabledStores = app.settings.enabledStoreSources,
            onToggleCoolapk = app.settings::updateCoolapkUpdateSource,
            onToggleStore = app.settings::setStoreSourceEnabled,
            onDismiss = {
                sourceSheetOpen = false
                if (app.settings.coolapkUpdateSource != initialCoolapk ||
                    app.settings.enabledStoreSources != initialStores
                ) {
                    refreshNonce++
                }
            },
        )
    }
}

@Composable
private fun HistoryAppHeaderCard(
    appName: String,
    packageName: String,
    logo: String,
    installed: InstalledApp?,
    githubRepo: String?,
    versionCount: Int,
) {
    val localIcon = remember(installed) { installed?.icon?.toImageBitmap(240) }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        insideMargin = PaddingValues(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val iconShape = rememberSquircleShape(14.dp)
            when {
                logo.isNotBlank() -> NetworkImage(
                    url = logo,
                    contentDescription = appName,
                    modifier = Modifier.size(56.dp).clip(iconShape),
                )

                localIcon != null -> Image(
                    bitmap = localIcon,
                    contentDescription = appName,
                    modifier = Modifier.size(56.dp).clip(iconShape),
                )

                else -> Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(iconShape)
                        .background(COUITheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = appName.take(1).uppercase(),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = COUITheme.colorScheme.onSurface,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = appName,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = COUITheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = packageName,
                    style = COUITheme.textStyles.footnote1,
                    color = COUITheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                val statusLine = buildString {
                    if (installed != null) {
                        append("当前已安装 v${installed.versionName} (${installed.versionCode})")
                    } else {
                        append("未安装")
                    }
                    if (versionCount > 0) {
                        append(" · 共 $versionCount 个版本")
                    }
                }
                Text(
                    text = statusLine,
                    style = COUITheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                    color = COUITheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!githubRepo.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "GitHub · $githubRepo",
                        style = COUITheme.textStyles.footnote2,
                        color = COUITheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistorySourceFilterRow(
    sources: List<Pair<String, String>>,
    selectedSourceId: String?,
    onSelect: (String?) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") {
            SourceFilterChip(
                label = "全部源",
                selected = selectedSourceId == null,
                onClick = { onSelect(null) },
            )
        }
        items(sources, key = { it.first }) { (sourceId, label) ->
            SourceFilterChip(
                label = label,
                selected = selectedSourceId == sourceId,
                onClick = { onSelect(if (selectedSourceId == sourceId) null else sourceId) },
            )
        }
    }
}

@Composable
private fun SourceFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = if (selected) {
        COUITheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        COUITheme.colorScheme.secondaryContainer
    }
    val textColor = if (selected) {
        COUITheme.colorScheme.primary
    } else {
        COUITheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .clickable(role = Role.Tab, onClick = rememberHapticClick(onClick = onClick))
            .padding(horizontal = 13.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryVersionCard(
    group: HistoricalVersionGroup,
    activeOffer: HistoricalSourceOffer,
    installed: InstalledApp?,
    coolapkVersionCode: Long,
    downloadState: ApkDownloadState,
    onSelectSource: (String) -> Unit,
    onActionClick: () -> Unit,
) {
    val context = LocalContext.current
    var notesExpanded by remember(group.key) { mutableStateOf(false) }
    val ghTarget = activeOffer.target as? HistoricalSourceTarget.GitHub
    val isInstalledVersion = installed != null && (
        (group.versionCode > 0L && group.versionCode == installed.versionCode) ||
            (ghTarget != null && GitHubReleaseMatcher.isSameVersion(installed.versionName, ghTarget.release))
        )
    val isCoolapkLatest = coolapkVersionCode > 0L && group.versionCode == coolapkVersionCode
    val isPrerelease = ghTarget?.release?.prerelease ?: group.prerelease
    val isGitHubWithoutApk = ghTarget != null && ghTarget.asset == null
    val sourceOptions = remember(group.offers, activeOffer.sourceId) {
        group.offers.map { offer ->
            val sizeDesc = offer.sizeLabel.ifBlank {
                offer.sizeBytes.takeIf { it > 0L }?.let { InAppUpdater.formatBytes(it) }.orEmpty()
            }
            DownloadSourceOption(
                id = offer.sourceId,
                label = offer.sourceLabel,
                versionSummary = sizeDesc,
                selected = offer.sourceId == activeOffer.sourceId,
            )
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        insideMargin = PaddingValues(12.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = group.versionName.ifBlank { "Build ${group.versionCode}" },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = COUITheme.colorScheme.onSurface,
                        )
                        if (isInstalledVersion) {
                            VersionBadgePill(
                                text = "当前安装",
                                background = COUITheme.colorScheme.primary.copy(alpha = 0.14f),
                                contentColor = COUITheme.colorScheme.primary,
                            )
                        } else if (isCoolapkLatest) {
                            VersionBadgePill(
                                text = "酷安最新",
                                background = COUITheme.colorScheme.secondaryContainer,
                                contentColor = COUITheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (isPrerelease) {
                            VersionBadgePill(
                                text = "预发布",
                                background = COUITheme.colorScheme.secondaryContainer,
                                contentColor = COUITheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    val sizeText = activeOffer.sizeLabel.ifBlank {
                        activeOffer.sizeBytes.takeIf { it > 0L }?.let { Formatter.formatShortFileSize(context, it) }.orEmpty()
                    }
                    val dateText = formatHistoryTime(group.updatedAt)
                    val sdkText = group.minSdkVersion.takeIf { it > 0 }?.let { "API $it+" }
                    val metaLine = listOfNotNull(
                        group.versionCode.takeIf { it > 0L }?.let { "v$it" },
                        ghTarget?.asset?.name?.takeIf { it.isNotBlank() && sizeText.isBlank() },
                        sizeText.takeIf { it.isNotBlank() },
                        dateText.takeIf { it.isNotBlank() },
                        sdkText,
                    ).joinToString(" · ")
                    if (metaLine.isNotEmpty()) {
                        Text(
                            text = metaLine,
                            style = COUITheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                            color = COUITheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }

                    Spacer(Modifier.height(3.dp))
                    val sourceLine = if (group.offers.size > 1) {
                        "下载源：${activeOffer.sourceLabel}（共 ${group.offers.size} 个可选）"
                    } else {
                        "下载源：${activeOffer.sourceLabel}"
                    }
                    Text(
                        text = sourceLine,
                        style = COUITheme.textStyles.footnote2,
                        color = COUITheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(10.dp))
                val idleLabel = if (isGitHubWithoutApk) "网页" else "下载"
                if (sourceOptions.size > 1) {
                    SplitApkDownloadPill(
                        state = if (isGitHubWithoutApk) ApkDownloadState.Idle else downloadState,
                        idleText = idleLabel,
                        options = sourceOptions,
                        onSelectSource = onSelectSource,
                        onClick = onActionClick,
                    )
                } else {
                    ApkDownloadPill(
                        state = if (isGitHubWithoutApk) ApkDownloadState.Idle else downloadState,
                        idleText = idleLabel,
                        onClick = onActionClick,
                    )
                }
            }

            val notes = activeOffer.changeLog.ifBlank { group.changeLog }
            if (notes.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = notes,
                    modifier = Modifier.fillMaxWidth().clickable { notesExpanded = !notesExpanded },
                    style = COUITheme.textStyles.body2,
                    color = COUITheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = if (notesExpanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun VersionBadgePill(
    text: String,
    background: Color,
    contentColor: Color,
) {
    Box(
        modifier = Modifier
            .clip(rememberSquircleShape(6.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
        )
    }
}

private fun formatHistoryTime(millis: Long): String {
    if (millis <= 0L) return ""
    val ageDays = (System.currentTimeMillis() - millis) / 86_400_000L
    return if (ageDays in 0..30) {
        fromToday(millis / 1000L)
    } else {
        SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(millis))
    }
}
