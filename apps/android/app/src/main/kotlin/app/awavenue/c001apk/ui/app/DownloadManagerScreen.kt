package app.awavenue.c001apk.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.awavenue.c001apk.data.InAppUpdater
import app.awavenue.c001apk.platform.ApkDownloadEntry
import app.awavenue.c001apk.platform.ApkDownloadManager
import app.awavenue.c001apk.platform.ApkDownloadState
import app.awavenue.c001apk.platform.ObservePackageInstallEvents
import app.awavenue.c001apk.platform.installedApps
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.NetworkImage
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.common.TopBarIconButton
import app.awavenue.c001apk.ui.common.appDialogButtonColors
import app.awavenue.c001apk.ui.common.fromToday
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.rememberSquircleShape
import app.awavenue.c001apk.ui.common.toImageBitmap
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.nav.LocalAppBarBounds
import app.awavenue.c001apk.ui.nav.LocalFeedListState
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.nav.rememberPageListState
import app.awavenue.c001apk.ui.nav.rememberPageScrollBehavior
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Checkbox
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.SwipeRevealAction
import io.github.suqi8.coui.kmp.basic.SwipeRevealBox
import io.github.suqi8.coui.kmp.basic.SwipeRevealDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.rememberSwipeRevealState
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.icon.extended.FileDownloads
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Store
import io.github.suqi8.coui.kmp.overlay.OverlayAlertDialog
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface DownloadListStage {
    data object Empty : DownloadListStage

    data class Content(
        val activeEntries: List<ApkDownloadEntry>,
        val readyEntries: List<ApkDownloadEntry>,
        val totalReadyBytes: Long,
    ) : DownloadListStage
}

private data class DownloadMenuItem(
    val label: String,
    val enabled: Boolean = true,
    val alert: Boolean = false,
    val indicator: (@Composable () -> Unit)? = null,
    val onClick: () -> Unit,
)

/**
 * Unified APK download and cache management screen showing live transfer progress, download speed,
 * failed tasks, and downloaded installers ready for installation or swipe-to-delete cleanup.
 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
fun DownloadManagerScreen(
    outerPadding: PaddingValues = PaddingValues(0.dp),
    contentBackdrop: LayerBackdrop? = null,
    showBackButton: Boolean = true,
    returnTop: ReturnTopController? = null,
    barSlot: Int? = null,
) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = rememberPageScrollBehavior("download-manager")
    val ownBackdrop = rememberGlassBackdrop()
    val backdrop = contentBackdrop ?: ownBackdrop
    val appBarBounds = LocalAppBarBounds.current
    val listState = rememberPageListState("download-manager")
    BindScrollToTop(listState)
    if (returnTop != null) {
        LaunchedEffect(listState, returnTop) {
            returnTop.events.collect {
                if (listState.firstVisibleItemIndex > 20) listState.scrollToItem(20)
                listState.animateScrollToItem(0)
            }
        }
    }

    var installedVersions by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var menuOpen by remember { mutableStateOf(false) }
    var sourceSheetOpen by remember { mutableStateOf(false) }
    var confirmClearAll by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ApkDownloadManager.refreshFromDisk(context)
        installedVersions = withContext(Dispatchers.IO) {
            installedApps(context).associate { it.packageName to it.versionCode }
        }
    }

    ObservePackageInstallEvents(context) { changedPkg ->
        scope.launch {
            val deviceApps = withContext(Dispatchers.IO) { installedApps(context) }
            installedVersions = deviceApps.associate { it.packageName to it.versionCode }
            if (changedPkg != null) {
                deviceApps.firstOrNull { it.packageName == changedPkg }?.let { installed ->
                    ApkDownloadManager.onPackageInstalled(
                        context = context,
                        packageName = changedPkg,
                        installedVersionCode = installed.versionCode,
                        installedLastUpdateTime = installed.lastUpdateTime,
                        fromInstallBroadcast = true,
                    )
                }
            }
        }
    }

    val entries = ApkDownloadManager.allEntries()
    val activeEntries = entries.filter { it.state !is ApkDownloadState.ReadyToInstall }
    val readyEntries = entries.filter { it.state is ApkDownloadState.ReadyToInstall }
    val hasInstalledReady = readyEntries.any { entry ->
        val compareVer = entry.apkVersionCode.takeIf { it > 0L } ?: entry.versionCode
        compareVer > 0L && (installedVersions[entry.packageName] ?: -1L) >= compareVer
    }
    val totalReadyBytes = readyEntries.sumOf { it.fileSizeBytes }

    // Track cards already swept away by SwipeRevealBox so an exiting list snapshot on the last
    // item never flashes the card back to offset 0 when SwipeRevealBox resets its state.
    val swipedPackages = remember { mutableStateMapOf<String, Long>() }
    var lastClearWasSwipe by remember { mutableStateOf(false) }
    LaunchedEffect(entries) {
        val present = entries.mapTo(HashSet()) { it.packageName }
        for (pkg in swipedPackages.keys.toList()) {
            if (pkg in present) {
                swipedPackages.remove(pkg)
            }
        }
        if (swipedPackages.isNotEmpty()) {
            delay(450L)
            val latestPresent = ApkDownloadManager.allEntries().mapTo(HashSet()) { it.packageName }
            for (pkg in swipedPackages.keys.toList()) {
                if (pkg !in latestPresent) {
                    swipedPackages.remove(pkg)
                }
            }
        }
    }

    LaunchedEffect(entries.isEmpty()) {
        if (entries.isEmpty()) {
            scrollBehavior.state.heightOffset = 0f
            scrollBehavior.state.contentOffset = 0f
        }
    }

    val stage: DownloadListStage = if (entries.isEmpty()) {
        DownloadListStage.Empty
    } else {
        DownloadListStage.Content(
            activeEntries = activeEntries,
            readyEntries = readyEntries,
            totalReadyBytes = totalReadyBytes,
        )
    }

    Scaffold(
        edgeToEdge = true,
        modifier = Modifier.fillMaxSize(),
        topBar = {
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                SmallTopAppBar(
                    title = "下载管理",
                    modifier = Modifier.onGloballyPositioned {
                        val bottom = it.positionInRoot().y + it.size.height
                        if (barSlot != null) {
                            appBarBounds.report(barSlot, bottom)
                        } else {
                            appBarBounds.reportPage(Route.DownloadManager, bottom)
                        }
                    },
                    gradientGlass = true,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = if (showBackButton) {
                        {
                            TopBarIconButton(onClick = rememberHapticClick { navigator.pop() }) {
                                Icon(COUIIcons.ChevronBackward, contentDescription = "返回")
                            }
                        }
                    } else {
                        {}
                    },
                    actions = {
                        TopBarIconButton(onClick = rememberHapticClick { sourceSheetOpen = true }) {
                            Icon(COUIIcons.Store, contentDescription = "选择更新源")
                        }
                        Box {
                            TopBarIconButton(onClick = rememberHapticClick { menuOpen = true }) {
                                Icon(COUIIcons.More, contentDescription = "菜单")
                            }
                            OverlayListPopup(
                                show = menuOpen,
                                alignment = PopupPositionProvider.Align.End,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                ListPopupColumn {
                                    val items = buildList {
                                        add(
                                            DownloadMenuItem(
                                                label = "忽略签名验证",
                                                indicator = {
                                                    Checkbox(
                                                        state = if (app.settings.ignoreSignatureVerification) {
                                                            ToggleableState.On
                                                        } else {
                                                            ToggleableState.Off
                                                        },
                                                        onClick = null,
                                                    )
                                                },
                                            ) {
                                                val enabled = !app.settings.ignoreSignatureVerification
                                                app.settings.updateIgnoreSignatureVerification(enabled)
                                                context.toast(
                                                    if (enabled) "已开启忽略签名验证" else "已关闭忽略签名验证",
                                                )
                                            },
                                        )
                                        if (hasInstalledReady) {
                                            add(
                                                DownloadMenuItem("清理已安装安装包") {
                                                    lastClearWasSwipe = false
                                                    val cleared = ApkDownloadManager.clearInstalled(context, installedVersions)
                                                    context.toast(if (cleared > 0) "已清理 $cleared 个安装包" else "没有可清理的安装包")
                                                },
                                            )
                                        }
                                        add(
                                            DownloadMenuItem("刷新列表") {
                                                ApkDownloadManager.refreshFromDisk(context)
                                            },
                                        )
                                        add(
                                            DownloadMenuItem(
                                                label = "清空全部",
                                                enabled = entries.isNotEmpty(),
                                                alert = true,
                                            ) {
                                                confirmClearAll = true
                                            },
                                        )
                                    }
                                    items.forEachIndexed { index, menuItem ->
                                        DropdownImpl(
                                            item = DropdownItem(
                                                text = menuItem.label,
                                                enabled = menuItem.enabled,
                                                alert = menuItem.alert,
                                            ),
                                            optionSize = items.size,
                                            isSelected = false,
                                            indicator = menuItem.indicator,
                                            index = index,
                                            enabled = menuItem.enabled,
                                            groupKey = "download-manager-menu",
                                            role = Role.Button,
                                            onSelectedIndexChange = {
                                                if (!menuItem.enabled) return@DropdownImpl
                                                menuOpen = false
                                                menuItem.onClick()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        CompositionLocalProvider(
            LocalBackdrop provides backdrop,
            LocalFeedListState provides listState,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .glassSource(backdrop),
            ) {
                AnimatedContent(
                    targetState = stage,
                    modifier = Modifier.fillMaxSize(),
                    contentKey = { it is DownloadListStage.Empty },
                    transitionSpec = {
                        if (targetState is DownloadListStage.Empty) {
                            if (lastClearWasSwipe) {
                                // SwipeRevealBox already swept the last card off-screen; bring EmptyState
                                // in smoothly right after without fading a ghosted card back in.
                                val enter = fadeIn(
                                    animationSpec = tween(
                                        durationMillis = 240,
                                        delayMillis = 40,
                                        easing = FastOutSlowInEasing,
                                    ),
                                ) + scaleIn(
                                    initialScale = 0.94f,
                                    animationSpec = tween(
                                        durationMillis = 260,
                                        delayMillis = 40,
                                        easing = FastOutSlowInEasing,
                                    ),
                                ) + slideInVertically(
                                    animationSpec = tween(
                                        durationMillis = 260,
                                        delayMillis = 40,
                                        easing = FastOutSlowInEasing,
                                    ),
                                ) { it / 24 }
                                val exit = fadeOut(
                                    animationSpec = tween(
                                        durationMillis = 100,
                                        easing = FastOutSlowInEasing,
                                    ),
                                )
                                enter togetherWith exit
                            } else {
                                // Bulk clear: let the cards/headers fade & settle away before bringing in EmptyState.
                                val enter = fadeIn(
                                    animationSpec = tween(
                                        durationMillis = 260,
                                        delayMillis = 130,
                                        easing = FastOutSlowInEasing,
                                    ),
                                ) + scaleIn(
                                    initialScale = 0.93f,
                                    animationSpec = tween(
                                        durationMillis = 300,
                                        delayMillis = 130,
                                        easing = FastOutSlowInEasing,
                                    ),
                                ) + slideInVertically(
                                    animationSpec = tween(
                                        durationMillis = 300,
                                        delayMillis = 130,
                                        easing = FastOutSlowInEasing,
                                    ),
                                ) { it / 20 }
                                val exit = fadeOut(
                                    animationSpec = tween(
                                        durationMillis = 180,
                                        easing = FastOutSlowInEasing,
                                    ),
                                ) + scaleOut(
                                    targetScale = 0.96f,
                                    animationSpec = tween(
                                        durationMillis = 180,
                                        easing = FastOutSlowInEasing,
                                    ),
                                )
                                enter togetherWith exit
                            }
                        } else {
                            val enter = fadeIn(
                                animationSpec = tween(
                                    durationMillis = 220,
                                    delayMillis = 70,
                                    easing = FastOutSlowInEasing,
                                ),
                            ) + slideInVertically(
                                animationSpec = tween(
                                    durationMillis = 240,
                                    delayMillis = 70,
                                    easing = FastOutSlowInEasing,
                                ),
                            ) { it / 28 }
                            val exit = fadeOut(
                                animationSpec = tween(
                                    durationMillis = 150,
                                    easing = FastOutSlowInEasing,
                                ),
                            ) + scaleOut(
                                targetScale = 0.96f,
                                animationSpec = tween(
                                    durationMillis = 150,
                                    easing = FastOutSlowInEasing,
                                ),
                            )
                            enter togetherWith exit
                        }.using(SizeTransform(clip = false))
                    },
                    label = "downloadManagerContent",
                ) { currentStage ->
                    val bottomPadding = maxOf(
                        innerPadding.calculateBottomPadding(),
                        outerPadding.calculateBottomPadding(),
                    )
                    when (currentStage) {
                        DownloadListStage.Empty -> {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(
                                        top = innerPadding.calculateTopPadding(),
                                        bottom = bottomPadding,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                EmptyState(
                                    title = "暂无下载任务",
                                    subtitle = "下载的应用安装包和实时进度会显示在这里",
                                )
                            }
                        }

                        is DownloadListStage.Content -> {
                            val visibleActive = currentStage.activeEntries.filterNot { it.packageName in swipedPackages }
                            val visibleReady = currentStage.readyEntries.filterNot { it.packageName in swipedPackages }
                            val itemPlacementSpec = spring<androidx.compose.ui.unit.IntOffset>(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            )
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .overScrollVertical()
                                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    top = innerPadding.calculateTopPadding() + 4.dp,
                                    end = 12.dp,
                                    bottom = bottomPadding + 12.dp,
                                ),
                            ) {
                                if (visibleActive.isNotEmpty()) {
                                    item(key = "header-active") {
                                        SmallTitle(
                                            text = "进行中 · ${visibleActive.size}",
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = tween(220),
                                                fadeOutSpec = null,
                                                placementSpec = itemPlacementSpec,
                                            ),
                                            insideMargin = PaddingValues(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                        )
                                    }
                                    items(visibleActive, key = { "active:${it.packageName}" }) { entry ->
                                        DownloadEntryCard(
                                            entry = entry,
                                            installedVersionCode = installedVersions[entry.packageName],
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = tween(220),
                                                    // SwipeRevealBox already swept the card off-screen before calling onDelete,
                                                    // then resets offset to 0; disabling fadeOut prevents snapping back into view.
                                                    fadeOutSpec = null,
                                                    placementSpec = itemPlacementSpec,
                                                )
                                                .padding(bottom = 8.dp),
                                            onOpenDetail = {
                                                if (entry.packageName.isNotEmpty() && entry.packageName != context.packageName) {
                                                    navigator.push(Route.Apk(entry.packageName))
                                                }
                                            },
                                            onActionClick = {
                                                when (entry.state) {
                                                    is ApkDownloadState.Resolving,
                                                    is ApkDownloadState.Downloading,
                                                    -> {
                                                        lastClearWasSwipe = false
                                                        ApkDownloadManager.cancel(entry.packageName)
                                                        context.toast("已取消下载")
                                                    }

                                                    is ApkDownloadState.Failed -> {
                                                        if (entry.appId > 0 || entry.directUrl.isNotEmpty() || entry.sourceLabel.isNotEmpty()) {
                                                            ApkDownloadManager.startOrToggle(
                                                                context = context,
                                                                repository = app.repository,
                                                                userAgent = app.settings.deviceParams.userAgent,
                                                                packageName = entry.packageName,
                                                                appId = entry.appId,
                                                                versionCode = entry.versionCode,
                                                                appName = entry.appName,
                                                                versionName = entry.versionName,
                                                                logo = entry.logo,
                                                                directUrl = entry.directUrl,
                                                                directHeaders = entry.directHeaders,
                                                                expectedDigest = entry.expectedDigest,
                                                                sourceLabel = entry.sourceLabel,
                                                            )
                                                        } else {
                                                            navigator.push(Route.Apk(entry.packageName))
                                                        }
                                                    }

                                                    is ApkDownloadState.ReadyToInstall -> {
                                                        ApkDownloadManager.install(context, entry)
                                                    }

                                                    ApkDownloadState.Idle -> Unit
                                                }
                                            },
                                            onDelete = {
                                                lastClearWasSwipe = true
                                                swipedPackages[entry.packageName] = System.currentTimeMillis()
                                                ApkDownloadManager.remove(context, entry.packageName)
                                            },
                                        )
                                    }
                                }

                                if (visibleReady.isNotEmpty()) {
                                    item(key = "header-ready") {
                                        val sizeSummary = if (currentStage.totalReadyBytes > 0L) {
                                            " · ${InAppUpdater.formatBytes(currentStage.totalReadyBytes)}"
                                        } else {
                                            ""
                                        }
                                        SmallTitle(
                                            text = "已下载 · ${visibleReady.size}$sizeSummary",
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = tween(220),
                                                fadeOutSpec = null,
                                                placementSpec = itemPlacementSpec,
                                            ),
                                            insideMargin = PaddingValues(
                                                start = 8.dp,
                                                end = 8.dp,
                                                top = if (visibleActive.isNotEmpty()) 10.dp else 6.dp,
                                                bottom = 6.dp,
                                            ),
                                        )
                                    }
                                    items(visibleReady, key = { "ready:${it.packageName}" }) { entry ->
                                        DownloadEntryCard(
                                            entry = entry,
                                            installedVersionCode = installedVersions[entry.packageName],
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = tween(220),
                                                    fadeOutSpec = null,
                                                    placementSpec = itemPlacementSpec,
                                                )
                                                .padding(bottom = 8.dp),
                                            onOpenDetail = {
                                                if (entry.packageName.isNotEmpty() && entry.packageName != context.packageName) {
                                                    navigator.push(Route.Apk(entry.packageName))
                                                }
                                            },
                                            onActionClick = { ApkDownloadManager.install(context, entry) },
                                            onDelete = {
                                                lastClearWasSwipe = true
                                                swipedPackages[entry.packageName] = System.currentTimeMillis()
                                                ApkDownloadManager.remove(context, entry.packageName)
                                            },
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
                    scope.launch {
                        InstalledAppUpdateState.refreshIfNeeded(context, app.repository, force = true)
                    }
                }
            },
        )
    }

    OverlayAlertDialog(
        buttonColors = appDialogButtonColors(),
        show = confirmClearAll,
        title = "确定清空全部下载与安装包？",
        summary = "正在进行的下载会被取消，已缓存的 APK 安装包也会被删除。",
        confirmText = "清空",
        cancelText = "取消",
        onConfirm = {
            lastClearWasSwipe = false
            confirmClearAll = false
            ApkDownloadManager.clearAll(context)
            context.toast("已清空下载记录与安装包")
        },
        onCancel = { confirmClearAll = false },
    )
}

@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun DownloadEntryCard(
    entry: ApkDownloadEntry,
    installedVersionCode: Long?,
    modifier: Modifier = Modifier,
    onOpenDetail: () -> Unit,
    onActionClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val swipeState = rememberSwipeRevealState()
    val scope = rememberCoroutineScope()
    val hapticOpen = rememberHapticClick(onClick = onOpenDetail)

    val apkIcon by produceState<ImageBitmap?>(
        initialValue = null,
        entry.file?.absolutePath,
        entry.packageName,
        entry.logo,
    ) {
        if (entry.logo.isNotEmpty()) {
            value = null
        } else {
            value = withContext(Dispatchers.IO) {
                ApkDownloadManager.loadEntryIcon(context, entry)?.toImageBitmap(120)
            }
        }
    }

    val swipeActions = remember(onDelete) {
        listOf(
            SwipeRevealAction(
                description = "删除下载",
                color = null,
                onClick = onDelete,
            ),
        )
    }

    SwipeRevealBox(
        actions = swipeActions,
        modifier = modifier.fillMaxWidth(),
        state = swipeState,
        style = SwipeRevealDefaults.largeActionStyle(),
        dismissOnFullSwipe = true,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (swipeState.isRevealed) {
                            scope.launch { swipeState.close() }
                        } else {
                            hapticOpen()
                        }
                    },
                )
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val iconShape = rememberSquircleShape(10.dp)
                when {
                    entry.logo.isNotEmpty() -> NetworkImage(
                        entry.logo,
                        Modifier.size(44.dp).clip(iconShape),
                        contentDescription = entry.appName,
                    )
                    apkIcon != null -> Image(
                        bitmap = apkIcon!!,
                        contentDescription = entry.appName,
                        modifier = Modifier.size(44.dp).clip(iconShape),
                    )
                    else -> Box(
                        Modifier
                            .size(44.dp)
                            .clip(iconShape)
                            .background(COUITheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            COUIIcons.FileDownloads,
                            contentDescription = null,
                            tint = COUITheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            entry.appName,
                            modifier = Modifier.weight(1f, fill = false),
                            style = COUITheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val tag = resolveBadgeTag(entry, installedVersionCode)
                        if (tag != null) {
                            Box(
                                Modifier
                                    .clip(rememberSquircleShape(6.dp))
                                    .background(
                                        if (tag.isAccent) COUITheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else COUITheme.colorScheme.secondaryContainer,
                                    )
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    tag.label,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (tag.isAccent) COUITheme.colorScheme.primary
                                    else COUITheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    val versionText = formatVersionLine(entry)
                    if (versionText.isNotEmpty()) {
                        Text(
                            versionText,
                            style = COUITheme.textStyles.footnote1,
                            color = COUITheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                ApkDownloadPill(
                    state = entry.state,
                    idleText = "下载",
                    onClick = onActionClick,
                )
            }

            val footer = buildFooterLine(entry)
            if (footer != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 56.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        footer.leftText,
                        modifier = Modifier.weight(1f, fill = false),
                        style = COUITheme.textStyles.footnote1,
                        color = if (entry.state is ApkDownloadState.Failed) {
                            COUITheme.colorScheme.error
                        } else {
                            COUITheme.colorScheme.onSurfaceVariantSummary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (footer.rightText != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            footer.rightText,
                            style = COUITheme.textStyles.footnote1,
                            fontWeight = FontWeight.Medium,
                            color = COUITheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private data class BadgeTag(val label: String, val isAccent: Boolean)

private data class FooterMeta(val leftText: String, val rightText: String? = null)

private fun resolveBadgeTag(entry: ApkDownloadEntry, installedVersionCode: Long?): BadgeTag? {
    if (entry.state is ApkDownloadState.ReadyToInstall) {
        val compareVer = entry.apkVersionCode.takeIf { it > 0L } ?: entry.versionCode
        return when {
            installedVersionCode == null -> BadgeTag("未安装", isAccent = false)
            compareVer > 0L && installedVersionCode >= compareVer -> BadgeTag("已安装", isAccent = false)
            else -> BadgeTag("可更新", isAccent = true)
        }
    }
    if (entry.sourceLabel.isNotEmpty()) {
        return BadgeTag(entry.sourceLabel, isAccent = true)
    }
    return null
}

private fun formatVersionLine(entry: ApkDownloadEntry): String = buildString {
    if (entry.versionName.isNotEmpty()) append(entry.versionName)
    val verCode = entry.apkVersionCode.takeIf { it > 0L }
        ?: entry.versionCode.takeIf { it > 0L && entry.sourceLabel.isEmpty() }
    if (verCode != null) {
        if (isNotEmpty()) append(" ($verCode)") else append("ver $verCode")
    }
}

private fun buildFooterLine(entry: ApkDownloadEntry): FooterMeta? {
    return when (val state = entry.state) {
        is ApkDownloadState.Resolving -> FooterMeta("正在解析下载链接…")
        is ApkDownloadState.Downloading -> {
            val bytesText = when {
                state.totalBytes > 0L ->
                    "${InAppUpdater.formatBytes(state.downloadedBytes)} / ${InAppUpdater.formatBytes(state.totalBytes)}"
                state.downloadedBytes > 0L -> InAppUpdater.formatBytes(state.downloadedBytes)
                else -> "正在连接服务器…"
            }
            val speedText = state.speedBytesPerSec.takeIf { it > 0L }
                ?.let { "${InAppUpdater.formatBytes(it)}/s" }
            FooterMeta(leftText = bytesText, rightText = speedText)
        }
        is ApkDownloadState.ReadyToInstall -> {
            val sizeTag = entry.fileSizeBytes.takeIf { it > 0L }?.let(InAppUpdater::formatBytes)
            val timeTag = entry.updatedAt.takeIf { it > 0L }?.let { fromToday(it / 1000) }
            val text = listOfNotNull(sizeTag, timeTag).joinToString(" · ")
            text.takeIf { it.isNotEmpty() }?.let { FooterMeta(it) }
        }
        is ApkDownloadState.Failed -> FooterMeta("下载失败：${state.message}")
        ApkDownloadState.Idle -> null
    }
}
