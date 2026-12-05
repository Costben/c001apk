package app.awavenue.c001apk.ui.app

import android.content.Context
import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.awavenue.c001apk.C001apkApp
import app.awavenue.c001apk.data.CoolapkRepository
import app.awavenue.c001apk.data.GitHubApkAsset
import app.awavenue.c001apk.data.GitHubAppRelease
import app.awavenue.c001apk.data.GitHubReleaseMatcher
import app.awavenue.c001apk.data.GitHubUpdateSource
import app.awavenue.c001apk.data.IgnoredAppUpdate
import app.awavenue.c001apk.data.IgnoredAppUpdateStore
import app.awavenue.c001apk.data.InAppUpdater
import app.awavenue.c001apk.data.TokenUtils
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.network.ApiFailure
import app.awavenue.c001apk.platform.ApkDownloadManager
import app.awavenue.c001apk.platform.InstalledApp
import app.awavenue.c001apk.platform.ObservePackageInstallEvents
import app.awavenue.c001apk.platform.installedApp
import app.awavenue.c001apk.platform.installedApps
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppPullToRefresh
import app.awavenue.c001apk.ui.common.NetworkImage
import app.awavenue.c001apk.ui.common.TopBarIconButton
import app.awavenue.c001apk.ui.common.fromToday
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.openBrowser
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.rememberSquircleShape
import app.awavenue.c001apk.ui.common.toImageBitmap
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.text.buildLinkedReleaseText
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.ButtonSize
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.SwipeRevealAction
import io.github.suqi8.coui.kmp.basic.SwipeRevealBox
import io.github.suqi8.coui.kmp.basic.SwipeRevealDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.rememberSwipeRevealState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Blocklist
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.icon.extended.FileDownloads
import io.github.suqi8.coui.kmp.icon.extended.Hide
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Composable
fun AppUpdateScreen() {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backdrop = rememberGlassBackdrop()

    var installed by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var updates by remember { mutableStateOf<List<Entity>?>(null) }
    var githubUpdates by remember { mutableStateOf<List<GitHubUpdateItem>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var attempts by remember { mutableStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var total by remember { mutableStateOf<Int?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var ignoredDialogOpen by remember { mutableStateOf(false) }

    fun syncTotal(coolapkList: List<Entity>?, ghList: List<GitHubUpdateItem>) {
        val count = (coolapkList?.size ?: 0) + ghList.size
        total = count.takeIf { it > 0 }
        InstalledAppUpdateState.update(count)
    }

    // Automatically re-check installed versions when any package finishes installing or when
    // returning from the system installer, immediately hiding apps that are now up to date.
    ObservePackageInstallEvents(context) { changedPkg ->
        scope.launch {
            val deviceApps = withContext(Dispatchers.IO) { installedApps(context) }
            installed = deviceApps
            val byPkg = deviceApps.associateBy { it.packageName }
            if (changedPkg != null) {
                byPkg[changedPkg]?.let {
                    ApkDownloadManager.onPackageInstalled(context, changedPkg, it.versionCode)
                }
            } else {
                deviceApps.forEach {
                    ApkDownloadManager.onPackageInstalled(context, it.packageName, it.versionCode)
                }
            }
            val currentCoolapk = updates
            val remainingCoolapk = currentCoolapk?.let { pruneUpdatedApps(it, byPkg, app.ignoredUpdates) }
            val remainingGithub = pruneUpdatedGitHubApps(githubUpdates, byPkg, app.ignoredUpdates)
            if (remainingCoolapk?.size != currentCoolapk?.size || remainingGithub.size != githubUpdates.size) {
                if (remainingCoolapk != null) updates = remainingCoolapk
                githubUpdates = remainingGithub
                syncTotal(remainingCoolapk, remainingGithub)
            }
        }
    }

    LaunchedEffect(attempts) {
        refreshing = updates != null || githubUpdates.isNotEmpty()
        try {
            val deviceApps = withContext(Dispatchers.IO) { installedApps(context) }
            installed = deviceApps
            val installedByPkg = deviceApps.associateBy { it.packageName }
            val abis = Build.SUPPORTED_ABIS.toList()

            val (coolapkResult, ghResults) = coroutineScope {
                val coolapkDeferred = async {
                    val request = JsonObject(
                        deviceApps.associate { it.packageName to JsonPrimitive("0,${it.versionCode},0") },
                    )
                    app.repository.appsUpdate(TokenUtils.base64NoPad(Json.encodeToString(request)))
                }
                val ghDeferred = async {
                    app.githubSources.checkAllInstalled(
                        deviceApps.associate { it.packageName to it.versionName },
                    )
                }
                coolapkDeferred.await() to ghDeferred.await()
            }

            val ghItems = ghResults
                .filter { it.hasUpdate && !app.ignoredUpdates.isGitHubIgnored(it.source.packageName, it.release) }
                .mapNotNull { res ->
                    val local = installedByPkg[res.source.packageName] ?: return@mapNotNull null
                    GitHubUpdateItem(
                        app = local,
                        source = res.source,
                        release = res.release,
                        asset = res.release.pickApkAsset(abis),
                    )
                }
            githubUpdates = ghItems

            val serverMessage = (coolapkResult["message"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (serverMessage.isNotEmpty() && ghItems.isEmpty()) {
                message = serverMessage
                updates = null
                total = null
            } else {
                val data = if (serverMessage.isEmpty()) {
                    pruneUpdatedApps(
                        updates = (coolapkResult["data"] as? JsonArray).orEmpty()
                            .mapNotNull { (it as? JsonObject)?.let(::Entity) },
                        installedByPackage = installedByPkg,
                        ignoredStore = app.ignoredUpdates,
                    )
                } else {
                    emptyList()
                }
                message = null
                updates = data
                syncTotal(data, ghItems)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (githubUpdates.isEmpty()) {
                message = ApiFailure.from(e).message
                updates = null
                total = null
            }
        }
        refreshing = false
    }

    val ignoredCount = app.ignoredUpdates.count()

    Scaffold(
        edgeToEdge = true,
        modifier = Modifier.fillMaxSize(),
        topBar = {
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                SmallTopAppBar(
                    title = "更新${total?.let { "：$it" } ?: ""}",
                    gradientGlass = true,
                    navigationIcon = {
                        TopBarIconButton(onClick = rememberHapticClick { navigator.pop() }) {
                            Icon(COUIIcons.ChevronBackward, contentDescription = "返回")
                        }
                    },
                    actions = {
                        val activeDownloads = ApkDownloadManager.activeCount()
                        Box {
                            TopBarIconButton(
                                onClick = rememberHapticClick { navigator.push(Route.DownloadManager) },
                            ) {
                                Icon(COUIIcons.FileDownloads, contentDescription = "下载管理")
                            }
                            if (activeDownloads > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(7.dp)
                                        .background(COUITheme.colorScheme.primary, CircleShape),
                                )
                            }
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
                                    val ignoredLabel = if (ignoredCount > 0) {
                                        "已忽略的更新（$ignoredCount）"
                                    } else {
                                        "已忽略的更新"
                                    }
                                    val menuEntries = listOf(
                                        ignoredLabel to { ignoredDialogOpen = true },
                                        "刷新列表" to { attempts++ },
                                    )
                                    menuEntries.forEachIndexed { index, entry ->
                                        DropdownImpl(
                                            item = DropdownItem(text = entry.first),
                                            optionSize = menuEntries.size,
                                            isSelected = false,
                                            index = index,
                                            groupKey = "app-update-menu",
                                            role = Role.Button,
                                            onSelectedIndexChange = {
                                                menuOpen = false
                                                entry.second()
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
        Box(Modifier.fillMaxSize().glassSource(backdrop)) {
            val error = message
            val list = updates
            val versions = remember(installed) { installed.associateBy { it.packageName } }
            when {
                error != null -> CenterBox(innerPadding) {
                    EmptyState(title = error, actionText = "重试", onActionClick = { attempts++ })
                }
                list == null && githubUpdates.isEmpty() -> CenterBox(innerPadding) { InfiniteProgressIndicator() }
                list.orEmpty().isEmpty() && githubUpdates.isEmpty() -> CenterBox(innerPadding) {
                    EmptyState(title = "全部应用已是最新版本", actionText = "刷新", onActionClick = { attempts++ })
                }
                else -> AppPullToRefresh(
                    isRefreshing = refreshing,
                    onRefresh = { attempts++ },
                    contentPadding = innerPadding,
                ) {
                    val listState = rememberLazyListState()
                    BindScrollToTop(listState)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().overScrollVertical(),
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            top = innerPadding.calculateTopPadding() + 10.dp,
                            end = 10.dp,
                            bottom = innerPadding.calculateBottomPadding() + 10.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            githubUpdates,
                            key = { "gh:${it.app.packageName}" },
                        ) { item ->
                            GitHubAppUpdateCard(
                                item = item,
                                modifier = Modifier.animateItem(),
                                onIgnoreThis = {
                                    app.ignoredUpdates.ignoreThisVersion(
                                        packageName = item.app.packageName,
                                        appName = item.app.appName,
                                        versionTag = item.release.tagName,
                                        displayVersion = item.release.displayVersion,
                                    )
                                    val nextGh = githubUpdates.filterNot { it.app.packageName == item.app.packageName }
                                    githubUpdates = nextGh
                                    syncTotal(updates, nextGh)
                                    context.toast("已忽略 ${item.app.appName} 本次更新")
                                },
                                onIgnoreForever = {
                                    app.ignoredUpdates.ignorePermanently(
                                        packageName = item.app.packageName,
                                        appName = item.app.appName,
                                    )
                                    val nextGh = githubUpdates.filterNot { it.app.packageName == item.app.packageName }
                                    githubUpdates = nextGh
                                    syncTotal(updates, nextGh)
                                    context.toast("已永久忽略 ${item.app.appName} 更新")
                                },
                            )
                        }
                        items(
                            list.orEmpty(),
                            key = { it.updatePackageName().ifEmpty { it.id } },
                        ) { item ->
                            val pkg = item.updatePackageName()
                            val verName = item.string("apkversionname")
                            val verCodeStr = item.string("apkversioncode")
                            val verCode = item.long("apkversioncode") ?: 0L
                            val displayVer = if (verCodeStr.isNotEmpty()) "$verName ($verCodeStr)" else verName
                            AppUpdateCard(
                                app = item,
                                installed = versions[pkg],
                                modifier = Modifier.animateItem(),
                                onIgnoreThis = {
                                    app.ignoredUpdates.ignoreThisVersion(
                                        packageName = pkg,
                                        appName = item.title,
                                        versionCode = verCode,
                                        displayVersion = displayVer,
                                    )
                                    val nextCoolapk = updates.orEmpty().filterNot { it.updatePackageName() == pkg }
                                    updates = nextCoolapk
                                    syncTotal(nextCoolapk, githubUpdates)
                                    context.toast("已忽略 ${item.title} 本次更新")
                                },
                                onIgnoreForever = {
                                    app.ignoredUpdates.ignorePermanently(
                                        packageName = pkg,
                                        appName = item.title,
                                    )
                                    val nextCoolapk = updates.orEmpty().filterNot { it.updatePackageName() == pkg }
                                    updates = nextCoolapk
                                    syncTotal(nextCoolapk, githubUpdates)
                                    context.toast("已永久忽略 ${item.title} 更新")
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (ignoredDialogOpen) {
        IgnoredUpdatesSheet(
            items = app.ignoredUpdates.allIgnored(),
            onUnignore = { pkg ->
                app.ignoredUpdates.unignore(pkg)
                attempts++
            },
            onDismiss = { ignoredDialogOpen = false },
        )
    }
}

@Composable
private fun AppUpdateCard(
    app: Entity,
    installed: InstalledApp?,
    onIgnoreThis: () -> Unit,
    onIgnoreForever: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = LocalApp.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current

    val packageName = app.updatePackageName()
    val versionName = app.string("apkversionname")
    val versionCode = app.string("apkversioncode")
    val versionCodeLong = app.long("apkversioncode") ?: 0L
    val bitType = app.updateBitTypeLabel()
    val downloadState = ApkDownloadManager.stateOf(packageName, versionCodeLong)
    val currentVersion = installed?.let { "${it.versionName} (${it.versionCode})" } ?: "未知版本"
    val targetVersion = if (versionCode.isNotEmpty()) "$versionName ($versionCode)" else versionName
    val metaLine = listOfNotNull(
        fromToday(app.long("lastupdate")).takeIf { it.isNotEmpty() },
        app.string("apksize").takeIf { it.isNotEmpty() },
    ).joinToString(" · ")

    UpdateCardFrame(
        modifier = modifier,
        title = app.title,
        badgeLabel = bitType.ifEmpty { null },
        badgeAccent = false,
        metaLine = metaLine,
        currentVersion = currentVersion,
        targetVersion = targetVersion,
        changelog = app.string("changelog").ifEmpty { "暂无更新说明" },
        onClick = { navigator.push(Route.Apk(packageName)) },
        onIgnoreThis = onIgnoreThis,
        onIgnoreForever = onIgnoreForever,
        iconContent = {
            NetworkImage(
                app.logo,
                Modifier.size(44.dp).clip(rememberSquircleShape(10.dp)),
                contentDescription = app.title,
            )
        },
        actionContent = {
            ApkDownloadPill(
                state = downloadState,
                idleText = "更新",
                onClick = {
                    ApkDownloadManager.startOrToggle(
                        context = context,
                        repository = container.repository,
                        userAgent = container.settings.deviceParams.userAgent,
                        packageName = packageName,
                        appId = app.id.toIntOrNull() ?: 0,
                        versionCode = versionCodeLong,
                        appName = app.title,
                        versionName = versionName,
                        logo = app.logo,
                    )
                },
            )
        },
    )
}

private data class GitHubUpdateItem(
    val app: InstalledApp,
    val source: GitHubUpdateSource,
    val release: GitHubAppRelease,
    val asset: GitHubApkAsset?,
)

@Composable
private fun GitHubAppUpdateCard(
    item: GitHubUpdateItem,
    onIgnoreThis: () -> Unit,
    onIgnoreForever: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = LocalApp.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val icon = remember(item.app) { item.app.icon?.toImageBitmap(120) }
    val currentVersion = if (item.app.versionCode > 0L) {
        "${item.app.versionName} (${item.app.versionCode})"
    } else {
        item.app.versionName
    }
    val metaLine = listOfNotNull(
        item.release.publishedAt?.let { fromToday(it) } ?: item.source.repo,
        item.asset?.let { InAppUpdater.formatBytes(it.sizeBytes) },
    ).joinToString(" · ")

    UpdateCardFrame(
        modifier = modifier,
        title = item.app.appName,
        badgeLabel = "GitHub",
        badgeAccent = true,
        metaLine = metaLine,
        currentVersion = currentVersion,
        targetVersion = item.release.displayVersion,
        changelog = item.release.notes,
        onClick = { navigator.push(Route.Apk(item.app.packageName)) },
        onIgnoreThis = onIgnoreThis,
        onIgnoreForever = onIgnoreForever,
        iconContent = {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = item.app.appName,
                    modifier = Modifier.size(44.dp).clip(rememberSquircleShape(10.dp)),
                )
            }
        },
        actionContent = {
            val asset = item.asset
            if (asset != null) {
                val downloadState = ApkDownloadManager.stateOf(item.app.packageName, item.release.stateKey)
                ApkDownloadPill(
                    state = downloadState,
                    idleText = "更新",
                    onClick = {
                        ApkDownloadManager.startOrToggle(
                            context = context,
                            repository = container.repository,
                            userAgent = container.settings.deviceParams.userAgent,
                            packageName = item.app.packageName,
                            appId = 0,
                            versionCode = item.release.stateKey,
                            appName = item.app.appName,
                            versionName = item.release.displayVersion,
                            directUrl = asset.downloadUrl,
                            sourceLabel = "GitHub",
                        )
                    },
                )
            } else {
                TextButton(
                    text = "发布页",
                    onClick = rememberHapticClick { context.openBrowser(item.release.htmlUrl) },
                )
            }
        },
    )
}

@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun UpdateCardFrame(
    title: String,
    badgeLabel: String?,
    badgeAccent: Boolean,
    metaLine: String,
    currentVersion: String,
    targetVersion: String,
    changelog: String,
    onClick: () -> Unit,
    onIgnoreThis: () -> Unit,
    onIgnoreForever: () -> Unit,
    iconContent: @Composable () -> Unit,
    actionContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val swipeState = rememberSwipeRevealState()
    val scope = rememberCoroutineScope()
    val hapticClick = rememberHapticClick(onClick = onClick)
    val errorColor = COUITheme.colorScheme.error
    val linkColor = COUITheme.colorScheme.primary
    val changelogText = remember(changelog, linkColor) { buildLinkedReleaseText(changelog, linkColor) }

    val swipeActions = remember(onIgnoreThis, onIgnoreForever, errorColor) {
        listOf(
            SwipeRevealAction(
                icon = COUIIcons.Hide,
                label = "本次",
                description = "忽略本次更新",
                onClick = onIgnoreThis,
            ),
            SwipeRevealAction(
                icon = COUIIcons.Blocklist,
                label = "永久",
                description = "永久忽略更新",
                color = errorColor,
                onClick = onIgnoreForever,
            ),
        )
    }

    SwipeRevealBox(
        actions = swipeActions,
        modifier = modifier.fillMaxWidth(),
        state = swipeState,
        style = SwipeRevealDefaults.largeActionStyle(),
        dismissOnFullSwipe = false,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (swipeState.isRevealed) {
                            scope.launch { swipeState.close() }
                        } else {
                            hapticClick()
                        }
                    },
                )
                .padding(12.dp)
                .animateContentSize(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                iconContent()
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            title,
                            modifier = Modifier.weight(1f, fill = false),
                            style = COUITheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (badgeLabel != null) {
                            Box(
                                Modifier
                                    .clip(rememberSquircleShape(6.dp))
                                    .background(
                                        if (badgeAccent) COUITheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else COUITheme.colorScheme.secondaryContainer,
                                    )
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    badgeLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (badgeAccent) COUITheme.colorScheme.primary
                                    else COUITheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (metaLine.isNotEmpty()) {
                        Text(
                            metaLine,
                            style = COUITheme.textStyles.footnote1,
                            color = COUITheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                actionContent()
            }

            Spacer(Modifier.height(8.dp))

            // Plan B: clean typographic two-line current/latest comparison directly on the card
            // surface without a nested background container, keeping long versions readable.
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "当前",
                        style = COUITheme.textStyles.footnote2,
                        color = COUITheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Text(
                        currentVersion,
                        modifier = Modifier.weight(1f),
                        style = COUITheme.textStyles.footnote1,
                        color = COUITheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "最新",
                        style = COUITheme.textStyles.footnote2,
                        color = COUITheme.colorScheme.primary,
                    )
                    Text(
                        targetVersion,
                        modifier = Modifier.weight(1f),
                        style = COUITheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = COUITheme.colorScheme.primary,
                    )
                }
            }

            Spacer(Modifier.height(7.dp))

            Text(
                changelogText,
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
                style = COUITheme.textStyles.body2,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IgnoredUpdatesSheet(
    items: List<IgnoredAppUpdate>,
    onUnignore: (packageName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    // The panel runs to the window edge, so its own foot has to clear the gesture bar; the sheet
    // only pads for the IME on its own.
    val gestureBar = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    // The caller drops this composable as soon as the panel has slid away, so the panel's own
    // exit animation is what the user sees; dismissing straight from `show` would cut it off.
    var shown by remember { mutableStateOf(true) }
    val installedIcons = remember(items) {
        items.associate { item ->
            item.packageName to runCatching { installedApp(context, item.packageName)?.icon }.getOrNull()
        }
    }

    OverlayBottomSheet(
        show = shown,
        title = "已忽略的更新",
        subtitle = "出现更高版本时自动恢复提示",
        insideMargin = DpSize(16.dp, gestureBar + 8.dp),
        onDismissRequest = { shown = false },
        onDismissFinished = onDismiss,
    ) {
        if (items.isEmpty()) {
            Box(
                Modifier.fillMaxWidth().height(120.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "暂无已忽略的应用",
                    style = COUITheme.textStyles.body2,
                    color = COUITheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        } else {
            val permanentItems = remember(items) { items.filter { it.permanent } }
            val onceItems = remember(items) { items.filter { !it.permanent } }

            @Composable
            fun IgnoredGroupCard(groupItems: List<IgnoredAppUpdate>, showVersion: Boolean) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 17.dp,
                    insideMargin = PaddingValues(0.dp),
                    weight = CardDefaults.GroupWeight,
                ) {
                    groupItems.forEachIndexed { index, item ->
                        val icon = remember(installedIcons[item.packageName]) {
                            installedIcons[item.packageName]?.toImageBitmap(120)
                        }
                        BasicComponent(
                            cardListPosition = cardListPosition(index, groupItems.size),
                            showDivider = true,
                            centerStartAction = true,
                            insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            startAction = {
                                Box(
                                    Modifier
                                        .size(40.dp)
                                        .clip(rememberSquircleShape(10.dp))
                                        .background(COUITheme.colorScheme.secondaryContainer),
                                ) {
                                    if (icon != null) {
                                        Image(
                                            bitmap = icon,
                                            contentDescription = item.appName.ifEmpty { item.packageName },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            },
                            endActions = {
                                TextButton(
                                    text = "取消忽略",
                                    onClick = rememberHapticClick { onUnignore(item.packageName) },
                                    size = ButtonSize.Small,
                                    minWidth = 0.dp,
                                )
                            },
                        ) {
                            Text(
                                text = item.appName.ifEmpty { item.packageName },
                                style = COUITheme.textStyles.headline1,
                                fontWeight = FontWeight.Medium,
                                color = COUITheme.colorScheme.onSurface,
                            )
                            if (showVersion) {
                                val ver = item.ignoredDisplayVersion.ifEmpty {
                                    item.ignoredVersionTag.ifEmpty { item.ignoredVersionCode.toString() }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "已忽略 v$ver",
                                    style = COUITheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                    color = COUITheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.packageName,
                                style = COUITheme.textStyles.footnote2,
                                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                if (permanentItems.isNotEmpty()) {
                    item(key = "group-permanent") {
                        SmallTitle(
                            text = "永久忽略 · ${permanentItems.size}",
                            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        )
                        IgnoredGroupCard(groupItems = permanentItems, showVersion = false)
                    }
                }
                if (onceItems.isNotEmpty()) {
                    item(key = "group-once") {
                        SmallTitle(
                            text = "仅忽略当前版本 · ${onceItems.size}",
                            insideMargin = PaddingValues(
                                start = 8.dp,
                                top = if (permanentItems.isNotEmpty()) 14.dp else 8.dp,
                                end = 8.dp,
                                bottom = 8.dp,
                            ),
                        )
                        IgnoredGroupCard(groupItems = onceItems, showVersion = true)
                    }
                }
            }
        }
    }
}

/**
 * Shared availability state for installed-app updates on Coolapk and GitHub-bound repositories,
 * so the bottom-right floating update ball on the 应用 tab highlights immediately.
 */
internal object InstalledAppUpdateState {
    private const val CHECK_COOLDOWN_MILLIS = 5 * 60 * 1000L

    var availableCount by mutableIntStateOf(0)
        private set

    private var lastCheckedAt = 0L
    private var checking = false

    fun update(count: Int) {
        availableCount = count.coerceAtLeast(0)
        lastCheckedAt = System.currentTimeMillis()
    }

    fun clear() {
        availableCount = 0
        lastCheckedAt = 0L
    }

    suspend fun refreshIfNeeded(
        context: Context,
        repository: CoolapkRepository,
        force: Boolean = false,
    ) {
        val now = System.currentTimeMillis()
        if (checking) return
        if (!force && lastCheckedAt > 0L && now - lastCheckedAt < CHECK_COOLDOWN_MILLIS) return
        checking = true
        try {
            val deviceApps = withContext(Dispatchers.IO) { installedApps(context) }
            if (deviceApps.isEmpty()) {
                update(0)
                return
            }
            val appCtx = context.applicationContext as? C001apkApp
            val githubSources = appCtx?.githubSources
            val ignoredStore = appCtx?.ignoredUpdates
            val installedByPkg = deviceApps.associateBy { it.packageName }

            val (coolapkResponse, ghResults) = coroutineScope {
                val coolapkDeferred = async {
                    val request = JsonObject(
                        deviceApps.associate { it.packageName to JsonPrimitive("0,${it.versionCode},0") },
                    )
                    runCatching {
                        repository.appsUpdate(TokenUtils.base64NoPad(Json.encodeToString(request)))
                    }.getOrNull()
                }
                val ghDeferred = async {
                    githubSources?.checkAllInstalled(
                        deviceApps.associate { it.packageName to it.versionName },
                    ).orEmpty()
                }
                coolapkDeferred.await() to ghDeferred.await()
            }

            val ghCount = ghResults.count { res ->
                res.hasUpdate && ignoredStore?.isGitHubIgnored(res.source.packageName, res.release) != true
            }
            val serverMessage = (coolapkResponse?.get("message") as? JsonPrimitive)?.contentOrNull.orEmpty()
            val coolapkCount = if (coolapkResponse != null && serverMessage.isEmpty()) {
                val entities = (coolapkResponse["data"] as? JsonArray).orEmpty()
                    .mapNotNull { (it as? JsonObject)?.let(::Entity) }
                pruneUpdatedApps(entities, installedByPkg, ignoredStore).size
            } else {
                0
            }
            if (coolapkResponse != null || ghCount > 0) {
                update(coolapkCount + ghCount)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Silent background check: leave the previous state intact on transient network failure.
        } finally {
            checking = false
        }
    }
}

internal fun Entity.updatePackageName(): String =
    string("packageName").ifEmpty { string("apkname") }

internal fun Entity.updateBitTypeLabel(): String = when (int("pkg_bit_type") ?: int("pkgBitType")) {
    1 -> "32位"
    2, 3 -> "64位"
    else -> ""
}

/**
 * Drops apps that have already been updated to (or past) the offered Coolapk version, are no
 * longer installed on the device, or are ignored by the user.
 */
internal fun pruneUpdatedApps(
    updates: List<Entity>,
    installedByPackage: Map<String, InstalledApp>,
    ignoredStore: IgnoredAppUpdateStore? = null,
): List<Entity> = updates.filter { item ->
    val pkg = item.updatePackageName()
    if (pkg.isEmpty()) return@filter true
    val local = installedByPackage[pkg] ?: return@filter false
    val remoteVersionCode = item.long("apkversioncode")
    if (ignoredStore?.isCoolapkIgnored(pkg, remoteVersionCode) == true) return@filter false
    remoteVersionCode == null || remoteVersionCode > local.versionCode
}

private fun pruneUpdatedGitHubApps(
    updates: List<GitHubUpdateItem>,
    installedByPackage: Map<String, InstalledApp>,
    ignoredStore: IgnoredAppUpdateStore? = null,
): List<GitHubUpdateItem> = updates.filter { item ->
    val local = installedByPackage[item.app.packageName] ?: return@filter false
    if (ignoredStore?.isGitHubIgnored(item.app.packageName, item.release) == true) return@filter false
    GitHubReleaseMatcher.isNewerRelease(local.versionName, item.release)
}

@Composable
private fun CenterBox(contentPadding: PaddingValues, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) { content() }
}
