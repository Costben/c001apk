package app.awavenue.c001apk.ui.settings

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.awavenue.c001apk.BuildConfig
import app.awavenue.c001apk.data.InAppUpdater
import app.awavenue.c001apk.data.UpdateResult
import app.awavenue.c001apk.data.stores.StoreSource
import app.awavenue.c001apk.platform.ApkDownloadManager
import app.awavenue.c001apk.platform.InstallerAppOption
import app.awavenue.c001apk.platform.ShizukuInstaller
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.app.cardListPosition
import app.awavenue.c001apk.ui.common.appDialogButtonColors
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.overlay.OverlayAlertDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import coil3.SingletonImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 版本检查、安装方式与缓存。 */
@Composable
fun SettingsUpdateScreen() {
    val app = LocalApp.current
    val settings = app.settings
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var cacheSize by remember { mutableStateOf<Long?>(null) }
    var askClearCache by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<UpdateResult.Available?>(null) }
    var shizukuAvailable by remember { mutableStateOf(ShizukuInstaller.isShizukuAvailable(context)) }
    var shizukuGranted by remember { mutableStateOf(ShizukuInstaller.hasShizukuPermission(context)) }
    var isSui by remember { mutableStateOf(ShizukuInstaller.isSui()) }
    var availableInstallers by remember { mutableStateOf(ShizukuInstaller.queryAvailableInstallers(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                shizukuAvailable = ShizukuInstaller.isShizukuAvailable(context)
                shizukuGranted = ShizukuInstaller.hasShizukuPermission(context)
                isSui = ShizukuInstaller.isSui()
                availableInstallers = ShizukuInstaller.queryAvailableInstallers(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Upstream reads the cache size when the page opens, so the row shows it before any tap.
    LaunchedEffect(Unit) {
        ApkDownloadManager.refreshFromDisk(context)
        cacheSize = runCatching { cacheBytes(context) }.getOrNull()
    }

    SettingsSubPage(title = "更新", scrollKey = "settings-update") {
        item {
            SmallTitle("版本更新")
            SettingsGroupCard {
                ArrowPreference(
                    title = "检查更新",
                    summary = if (checkingUpdate) "正在检查…" else "当前版本 ${BuildConfig.VERSION_NAME}",
                    cardListPosition = CardListPosition.Head,
                    enabled = !checkingUpdate,
                    onClick = rememberHapticClick(enabled = !checkingUpdate) {
                        scope.launch {
                            checkingUpdate = true
                            when (val result = app.updates.check()) {
                                is UpdateResult.Available -> update = result
                                UpdateResult.UpToDate -> context.toast("已是最新版本")
                                is UpdateResult.Failed -> context.toast(result.message)
                                UpdateResult.Busy -> context.toast("正在检查更新，请稍候")
                                UpdateResult.Suppressed -> Unit
                            }
                            checkingUpdate = false
                        }
                    },
                )
                ArrowPreference(
                    title = "更新日志",
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsChangelog) },
                )
                SwitchPreference(
                    title = "自动检查更新",
                    summary = "每次启动时自动检查最新版本",
                    checked = settings.autoCheckAppUpdate,
                    onCheckedChange = settings::updateAutoCheckAppUpdate,
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "接收预发布版本",
                    summary = "包含 pre / beta 预发布更新；关闭时只接收正式版",
                    checked = settings.acceptPrereleaseUpdates,
                    onCheckedChange = settings::updateAcceptPrereleaseUpdates,
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "应用内更新",
                    summary = "开启后在应用内下载 APK 并调起安装器；关闭时跳转浏览器下载",
                    checked = settings.inAppUpdate,
                    onCheckedChange = settings::updateInAppUpdate,
                    cardListPosition = CardListPosition.Tail,
                )
            }
        }
        item {
            SmallTitle("安装")
            SettingsGroupCard {
                val installerOptions = remember(availableInstallers, settings.preferredInstallerPackage) {
                    buildList {
                        add(InstallerAppOption(packageName = "", label = "系统默认（自动匹配）"))
                        addAll(availableInstallers)
                        val saved = settings.preferredInstallerPackage
                        if (saved.isNotEmpty() && none { it.packageName == saved }) {
                            add(InstallerAppOption(packageName = saved, label = "$saved（未安装）"))
                        }
                    }
                }
                val selectedInstallerIndex = installerOptions
                    .indexOfFirst { it.packageName == settings.preferredInstallerPackage }
                    .coerceAtLeast(0)
                OverlayDropdownPreference(
                    title = "APK 安装器",
                    summary = installerOptions[selectedInstallerIndex].displayTitle,
                    items = installerOptions.map { it.displayTitle },
                    selectedIndex = selectedInstallerIndex,
                    onSelectedIndexChange = { index ->
                        settings.updatePreferredInstallerPackage(installerOptions[index].packageName)
                    },
                    cardListPosition = CardListPosition.Head,
                )
                SwitchPreference(
                    title = "忽略签名验证",
                    summary = "下载的安装包签名与已安装版本不一致时仍直接调起安装器，不再删除安装包",
                    checked = settings.ignoreSignatureVerification,
                    onCheckedChange = settings::updateIgnoreSignatureVerification,
                    cardListPosition = CardListPosition.Middle,
                )
                val serviceName = if (isSui) "Sui" else "Shizuku"
                SwitchPreference(
                    title = "通过 Shizuku / Sui 静默安装",
                    summary = when {
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.N -> "Shizuku / Sui 静默安装需要 Android 7.0 及以上系统"
                        !shizukuAvailable -> "未检测到 Shizuku / Sui 服务运行；开启前需先启动 Shizuku 或在 Sui 中授权"
                        !shizukuGranted -> "$serviceName 已运行，开启时将申请授权"
                        settings.shizukuInstall -> "$serviceName 已授权，安装应用更新与下载的 APK 时优先静默安装"
                        else -> "$serviceName 已授权，开启后可免确认安装 APK"
                    },
                    checked = settings.shizukuInstall,
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            settings.updateShizukuInstall(false)
                            return@SwitchPreference
                        }
                        shizukuAvailable = ShizukuInstaller.isShizukuAvailable(context)
                        isSui = ShizukuInstaller.isSui()
                        if (!shizukuAvailable) {
                            context.toast("请先启动 Shizuku 或在 Sui 中为本应用授权")
                            return@SwitchPreference
                        }
                        if (ShizukuInstaller.hasShizukuPermission(context)) {
                            shizukuGranted = true
                            settings.updateShizukuInstall(true)
                        } else {
                            ShizukuInstaller.requestShizukuPermission(context) { granted ->
                                shizukuGranted = granted
                                isSui = ShizukuInstaller.isSui()
                                val grantedName = if (isSui) "Sui" else "Shizuku"
                                if (granted) {
                                    settings.updateShizukuInstall(true)
                                    context.toast("已授予 $grantedName 权限")
                                } else {
                                    settings.updateShizukuInstall(false)
                                    context.toast("未授予 $grantedName 权限")
                                }
                            }
                        }
                    },
                    cardListPosition = CardListPosition.Tail,
                )
            }
        }
        item {
            SmallTitle("应用页")
            SettingsGroupCard {
                SwitchPreference(
                    title = "检查已安装应用更新",
                    summary = "在应用页右下角显示已安装应用的更新入口，并在有更新时高亮图标",
                    checked = settings.checkUpdate,
                    onCheckedChange = settings::updateCheckUpdate,
                    cardListPosition = CardListPosition.Head,
                )
                SwitchPreference(
                    title = "应用更新角标",
                    summary = "检测到应用更新时在更新球右上角显示强调色角标；关闭后仅高亮图标",
                    checked = settings.appUpdateBadge,
                    onCheckedChange = settings::updateAppUpdateBadge,
                    cardListPosition = CardListPosition.Middle,
                    enabled = settings.checkUpdate,
                )
                SwitchPreference(
                    title = "角标显示更新数量",
                    summary = "开启后在更新球右上角显示实际可更新应用数量，关闭时显示圆点",
                    checked = settings.appUpdateBadgeCount,
                    onCheckedChange = settings::updateAppUpdateBadgeCount,
                    cardListPosition = CardListPosition.Tail,
                    enabled = settings.checkUpdate && settings.appUpdateBadge,
                )
            }
        }
        item {
            SmallTitle("商店更新源")
            SettingsGroupCard {
                val markets = StoreSource.MARKET_ENTRIES
                SwitchPreference(
                    title = "酷安",
                    summary = "从酷安检查已安装应用的更新",
                    checked = settings.coolapkUpdateSource,
                    onCheckedChange = settings::updateCoolapkUpdateSource,
                    cardListPosition = cardListPosition(0, 1 + markets.size),
                    enabled = settings.checkUpdate,
                )
                markets.forEachIndexed { index, source ->
                    SwitchPreference(
                        title = source.fullName,
                        summary = source.summary,
                        checked = source.id in settings.enabledStoreSources,
                        onCheckedChange = { settings.setStoreSourceEnabled(source, it) },
                        cardListPosition = cardListPosition(index + 1, 1 + markets.size),
                        enabled = settings.checkUpdate,
                    )
                }
            }
        }
        item {
            SmallTitle("开源应用商店")
            SettingsGroupCard {
                val openSources = StoreSource.OPEN_SOURCE_ENTRIES
                openSources.forEachIndexed { index, source ->
                    SwitchPreference(
                        title = source.fullName,
                        summary = source.summary,
                        checked = source.id in settings.enabledStoreSources,
                        onCheckedChange = { settings.setStoreSourceEnabled(source, it) },
                        cardListPosition = cardListPosition(index, openSources.size),
                        enabled = settings.checkUpdate,
                    )
                }
            }
        }
        item {
            SmallTitle("存储")
            SettingsGroupCard {
                val downloadEntries = ApkDownloadManager.allEntries()
                val activeCount = ApkDownloadManager.activeCount()
                val cachedBytes = ApkDownloadManager.totalCachedBytes()
                val downloadSummary = when {
                    activeCount > 0 -> "正在下载 $activeCount 个任务，共 ${downloadEntries.size} 项"
                    downloadEntries.isNotEmpty() -> {
                        val sizePart = if (cachedBytes > 0L) " · ${InAppUpdater.formatBytes(cachedBytes)}" else ""
                        "${downloadEntries.size} 个安装包$sizePart"
                    }
                    else -> "管理已下载的 APK 安装包与下载进度"
                }
                ArrowPreference(
                    title = "下载管理",
                    summary = downloadSummary,
                    cardListPosition = CardListPosition.Head,
                    onClick = rememberHapticClick { navigator.push(Route.DownloadManager) },
                )
                ArrowPreference(
                    title = "清理缓存",
                    summary = cacheSize?.let(::formatSize),
                    cardListPosition = CardListPosition.Tail,
                    onClick = rememberHapticClick {
                        scope.launch {
                            cacheSize = runCatching { cacheBytes(context) }.getOrNull()
                            askClearCache = true
                        }
                    },
                )
            }
        }
    }

    update?.let { AppUpdateDialog(it, onDismiss = { update = null }) }

    if (askClearCache) {
        ClearCacheDialog(
            cacheSize = cacheSize ?: 0L,
            onConfirm = {
                askClearCache = false
                scope.launch {
                    runCatching { clearCache(context) }
                        .onSuccess { context.toast("已清理缓存，释放 ${formatSize(it)}") }
                        .onFailure { context.toast("缓存清理失败，请稍后重试") }
                    cacheSize = runCatching { cacheBytes(context) }.getOrNull()
                }
            },
            onCancel = { askClearCache = false },
        )
    }
}

@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun ClearCacheDialog(cacheSize: Long, onConfirm: () -> Unit, onCancel: () -> Unit) {
    OverlayAlertDialog(
        buttonColors = appDialogButtonColors(),
        show = true,
        title = "清理缓存",
        summary = "当前缓存大小：${formatSize(cacheSize)}",
        confirmText = "确定",
        cancelText = "取消",
        onConfirm = onConfirm,
        onCancel = onCancel,
    )
}

private suspend fun cacheBytes(context: Context): Long = withContext(Dispatchers.IO) {
    val loader = SingletonImageLoader.get(context)
    (loader.diskCache?.size ?: 0L) + (loader.memoryCache?.size ?: 0L)
}

private suspend fun clearCache(context: Context): Long {
    val before = cacheBytes(context)
    withContext(Dispatchers.IO) {
        val loader = SingletonImageLoader.get(context)
        loader.diskCache?.clear()
        loader.memoryCache?.clear()
    }
    return (before - cacheBytes(context)).coerceAtLeast(0L)
}
