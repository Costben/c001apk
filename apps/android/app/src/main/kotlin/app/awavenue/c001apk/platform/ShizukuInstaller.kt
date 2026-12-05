package app.awavenue.c001apk.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import app.awavenue.c001apk.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku
import rikka.sui.Sui
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

data class InstallerAppOption(
    val packageName: String,
    val label: String,
) {
    val displayTitle: String
        get() = if (packageName.isEmpty()) label else "$label ($packageName)"
}

/**
 * Discovers compatible APK installer activities and runs silent package installation through
 * Shizuku / Sui's UserService when authorized.
 */
object ShizukuInstaller {
    private const val PERMISSION_REQUEST_CODE = 0x5348
    private const val BIND_TIMEOUT_MS = 15_000L
    internal const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    private const val ACTION_CONFIRM_INSTALL = "android.content.pm.action.CONFIRM_INSTALL"

    /** Well-known system and third-party installers checked even when OEMs hide implicit queries. */
    private val KNOWN_INSTALLER_PACKAGES = listOf(
        "com.rosan.installer.x.revived",
        "com.rosan.installer.x",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.oplus.appdetail",
        "com.coloros.appdetail",
        "com.samsung.android.packageinstaller",
        "com.aefyr.sai",
        "io.github.muntashirakon.AppManager",
        "io.github.muntashirakon.AppManager.debug",
    )

    fun queryAvailableInstallers(context: Context): List<InstallerAppOption> {
        val pm = context.packageManager
        val probeUri = Uri.parse("content://${context.packageName}.fileprovider/probe.apk")
        @Suppress("DEPRECATION")
        val typedInstallIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(probeUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        @Suppress("DEPRECATION")
        val untypedInstallIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            data = probeUri
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val confirmIntent = Intent(ACTION_CONFIRM_INSTALL)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(probeUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val discovered = LinkedHashMap<String, InstallerAppOption>()

        fun collect(intent: Intent, requireExplicitApkFilter: Boolean) {
            for (info in queryActivitiesCompat(pm, intent)) {
                val activity = info.activityInfo ?: continue
                if (!activity.exported || !isComponentEnabled(pm, activity.packageName, activity.name, activity.enabled)) {
                    continue
                }
                val pkg = activity.packageName.takeIf { it.isNotEmpty() } ?: continue
                if (pkg == context.packageName || pkg in discovered) continue
                if (requireExplicitApkFilter && !isExplicitApkHandler(info, pkg)) continue
                val label = resolveAppOrActivityLabel(pm, info, pkg)
                discovered[pkg] = InstallerAppOption(packageName = pkg, label = label)
            }
        }

        // Prefer dedicated package installer actions first, then explicit APK viewers.
        collect(typedInstallIntent, requireExplicitApkFilter = false)
        collect(untypedInstallIntent, requireExplicitApkFilter = false)
        collect(confirmIntent, requireExplicitApkFilter = false)
        collect(viewIntent, requireExplicitApkFilter = true)

        // Fallback explicit probe for well-known installers in case an OEM restricts implicit queries.
        for (pkg in KNOWN_INSTALLER_PACKAGES) {
            if (pkg == context.packageName || pkg in discovered) continue
            val candidateIntents = listOf(
                Intent(typedInstallIntent).setPackage(pkg),
                Intent(viewIntent).setPackage(pkg),
                Intent(confirmIntent).setPackage(pkg),
            )
            for (intent in candidateIntents) {
                val match = queryActivitiesCompat(pm, intent).firstOrNull {
                    val act = it.activityInfo ?: return@firstOrNull false
                    act.exported && isComponentEnabled(pm, act.packageName, act.name, act.enabled)
                }
                if (match != null) {
                    discovered[pkg] = InstallerAppOption(
                        packageName = pkg,
                        label = resolveAppOrActivityLabel(pm, match, pkg),
                    )
                    break
                }
            }
        }

        return discovered.values.sortedBy { it.label.lowercase() }
    }

    private fun queryActivitiesCompat(pm: PackageManager, intent: Intent): List<ResolveInfo> {
        val baseFlags = PackageManager.MATCH_DEFAULT_ONLY or PackageManager.GET_RESOLVED_FILTER
        val primary = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(baseFlags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, baseFlags)
            }
        }.getOrDefault(emptyList())
        val allFlags = PackageManager.MATCH_ALL or PackageManager.GET_RESOLVED_FILTER
        val all = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(allFlags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, allFlags)
            }
        }.getOrDefault(emptyList())
        return (primary + all).distinctBy { "${it.activityInfo?.packageName}/${it.activityInfo?.name}" }
    }

    private fun isExplicitApkHandler(info: ResolveInfo, packageName: String): Boolean {
        if (packageName in KNOWN_INSTALLER_PACKAGES) return true
        val filter = info.filter ?: return false
        val iterator = filter.typesIterator() ?: return false
        while (iterator.hasNext()) {
            if (iterator.next().equals(APK_MIME_TYPE, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    private fun isComponentEnabled(
        pm: PackageManager,
        packageName: String,
        className: String,
        defaultEnabled: Boolean,
    ): Boolean {
        val state = runCatching {
            pm.getComponentEnabledSetting(ComponentName(packageName, className))
        }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        return when (state) {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED,
            -> false
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            else -> defaultEnabled
        }
    }

    private fun resolveAppOrActivityLabel(pm: PackageManager, info: ResolveInfo, pkg: String): String {
        val appLabel = info.activityInfo?.applicationInfo?.let { appInfo ->
            runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrNull()?.trim()
        }?.takeIf { it.isNotEmpty() }
        if (appLabel != null) return appLabel
        return runCatching { info.loadLabel(pm).toString() }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: pkg
    }

    /**
     * Re-attempts Sui binder discovery when Shizuku is not currently bound (for example when the
     * user enables Sui permission for this app while the process is already running).
     */
    fun refreshBinder(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        if (runCatching { Shizuku.pingBinder() }.getOrDefault(false)) return
        runCatching { Sui.init(context.applicationContext.packageName) }
    }

    fun isSui(): Boolean = runCatching { Sui.isSui() }.getOrDefault(false)

    fun isShizukuAvailable(context: Context? = null): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        if (context != null) refreshBinder(context)
        return runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    }

    fun hasShizukuPermission(context: Context? = null): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        if (context != null) refreshBinder(context)
        return runCatching {
            if (!Shizuku.pingBinder()) false
            else if (Shizuku.isPreV11()) false
            else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun requestShizukuPermission(context: Context? = null, onResult: (Boolean) -> Unit) {
        if (!isShizukuAvailable(context)) {
            onResult(false)
            return
        }
        if (hasShizukuPermission()) {
            onResult(true)
            return
        }
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != PERMISSION_REQUEST_CODE) return
                Shizuku.removeRequestPermissionResultListener(this)
                onResult(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        runCatching {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        }.onFailure {
            Shizuku.removeRequestPermissionResultListener(listener)
            onResult(false)
        }
    }

    suspend fun installApkSilently(appContext: Context, apkFile: File): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isShizukuAvailable()) {
            return@withContext Result.failure(IllegalStateException("Shizuku 服务未运行"))
        }
        if (!hasShizukuPermission()) {
            return@withContext Result.failure(IllegalStateException("尚未授予 Shizuku 权限"))
        }
        val args = Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, ShizukuInstallUserService::class.java.name),
        )
            .daemon(false)
            .processNameSuffix("shizuku_installer")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)

        val deferred = CompletableDeferred<IShizukuInstallService>()
        val unbound = AtomicBoolean(false)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val iface = service?.let { IShizukuInstallService.Stub.asInterface(it) }
                if (iface != null) {
                    deferred.complete(iface)
                } else {
                    deferred.completeExceptionally(IllegalStateException("无法连接 Shizuku 安装服务"))
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                if (!deferred.isCompleted) {
                    deferred.completeExceptionally(IllegalStateException("Shizuku 安装服务已断开"))
                }
            }
        }

        try {
            Shizuku.bindUserService(args, connection)
            val service = withTimeout(BIND_TIMEOUT_MS) { deferred.await() }
            val result = ParcelFileDescriptor.open(apkFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                service.installApk(pfd, apkFile.length())
            }
            if (result == "SUCCESS") {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException(result.ifEmpty { "未知安装错误" }))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            if (unbound.compareAndSet(false, true)) {
                runCatching { Shizuku.unbindUserService(args, connection, true) }
            }
        }
    }
}
