package app.awavenue.c001apk.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.awavenue.c001apk.data.CoolapkRepository
import app.awavenue.c001apk.data.InAppUpdater
import app.awavenue.c001apk.ui.common.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Resolving(val versionCode: Long) : ApkDownloadState
    data class Downloading(
        val versionCode: Long,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long = 0L,
    ) : ApkDownloadState

    data class ReadyToInstall(
        val versionCode: Long,
        val file: File,
    ) : ApkDownloadState

    data class Failed(
        val versionCode: Long,
        val message: String,
    ) : ApkDownloadState
}

private data class ApkDownloadMeta(
    val packageName: String,
    val appId: Int = 0,
    val appName: String = "",
    val versionName: String = "",
    val versionCode: Long = 0L,
    val apkVersionCode: Long = 0L,
    val logo: String = "",
    val fileName: String = "",
    val directUrl: String = "",
    val sourceLabel: String = "",
    val totalBytes: Long = 0L,
    val updatedAt: Long = 0L,
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("packageName", JsonPrimitive(packageName))
        put("appId", JsonPrimitive(appId))
        put("appName", JsonPrimitive(appName))
        put("versionName", JsonPrimitive(versionName))
        put("versionCode", JsonPrimitive(versionCode))
        put("apkVersionCode", JsonPrimitive(apkVersionCode))
        put("logo", JsonPrimitive(logo))
        put("fileName", JsonPrimitive(fileName))
        put("directUrl", JsonPrimitive(directUrl))
        put("sourceLabel", JsonPrimitive(sourceLabel))
        put("totalBytes", JsonPrimitive(totalBytes))
        put("updatedAt", JsonPrimitive(updatedAt))
    }

    companion object {
        fun fromJson(obj: JsonObject): ApkDownloadMeta? {
            val pkg = (obj["packageName"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
            if (pkg.isEmpty()) return null
            return ApkDownloadMeta(
                packageName = pkg,
                appId = (obj["appId"] as? JsonPrimitive)?.intOrNull ?: 0,
                appName = (obj["appName"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                versionName = (obj["versionName"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                versionCode = (obj["versionCode"] as? JsonPrimitive)?.longOrNull ?: 0L,
                apkVersionCode = (obj["apkVersionCode"] as? JsonPrimitive)?.longOrNull ?: 0L,
                logo = (obj["logo"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                fileName = (obj["fileName"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                directUrl = (obj["directUrl"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                sourceLabel = (obj["sourceLabel"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                totalBytes = (obj["totalBytes"] as? JsonPrimitive)?.longOrNull ?: 0L,
                updatedAt = (obj["updatedAt"] as? JsonPrimitive)?.longOrNull ?: 0L,
            )
        }

        fun encodeList(items: List<ApkDownloadMeta>): String =
            buildJsonArray { items.forEach { add(it.toJson()) } }.toString()

        fun decodeList(raw: String): List<ApkDownloadMeta> =
            (Json.parseToJsonElement(raw) as? JsonArray)
                ?.mapNotNull { (it as? JsonObject)?.let(::fromJson) }
                .orEmpty()
    }
}

data class ApkDownloadEntry(
    val packageName: String,
    val appId: Int,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val apkVersionCode: Long,
    val logo: String,
    val directUrl: String,
    val sourceLabel: String,
    val file: File?,
    val fileSizeBytes: Long,
    val updatedAt: Long,
    val state: ApkDownloadState,
) {
    val isActive: Boolean
        get() = state is ApkDownloadState.Resolving || state is ApkDownloadState.Downloading

    val sortBucket: Int
        get() = when (state) {
            is ApkDownloadState.Downloading -> 0
            is ApkDownloadState.Resolving -> 1
            is ApkDownloadState.Failed -> 2
            is ApkDownloadState.ReadyToInstall -> 3
            ApkDownloadState.Idle -> 4
        }
}

/**
 * In-app APK downloader and installer for Coolapk apps.
 *
 * Keeps transfers alive across LazyColumn recycling and screen transitions, persists downloaded
 * APK metadata under `filesDir/apk_downloads.json`, reconciles APKs under `cacheDir/updates/`
 * (already exposed by FileProvider), reports throttled progress back on the main dispatcher, and
 * triggers the package installer once verification passes.
 */
object ApkDownloadManager {
    private const val META_FILE_NAME = "apk_downloads.json"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val resolvedUrls = ConcurrentHashMap<String, String>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val states = mutableStateMapOf<String, ApkDownloadState>()
    private val metas = mutableStateMapOf<String, ApkDownloadMeta>()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        refreshFromDisk(context)
    }

    fun refreshFromDisk(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                loadAndReconcile(appContext)
            }
            applyReconciled(appContext, loaded)
        }
    }

    private fun loadAndReconcile(appContext: Context): Map<String, Pair<ApkDownloadMeta, File?>> {
        val persisted = readMetaFile(appContext).associateBy { it.packageName }.toMutableMap()
        val updatesDir = File(appContext.cacheDir, "updates")
        val diskApks = updatesDir.listFiles { f -> f.isFile && f.name.endsWith(".apk", ignoreCase = true) }
            .orEmpty()
            .sortedByDescending { it.lastModified() }

        val result = LinkedHashMap<String, Pair<ApkDownloadMeta, File?>>()

        // Index known metadata that still has a valid APK on disk or represents an active/failed entry.
        val fileByName = diskApks.associateBy { it.name }
        for ((pkg, meta) in persisted) {
            val existingFile = meta.fileName.takeIf { it.isNotEmpty() }?.let { fileByName[it] }
                ?: diskApks.firstOrNull { it.name == expectedApkFileName(pkg, meta.versionCode) }
            if (existingFile != null && existingFile.length() > 0L) {
                result[pkg] = meta.copy(
                    fileName = existingFile.name,
                    totalBytes = existingFile.length(),
                ) to existingFile
            }
        }

        // Discover any APKs in cacheDir/updates/ without a metadata entry (e.g. self-updates or older cache).
        for (file in diskApks) {
            if (file.length() <= 0L) continue
            val alreadyTracked = result.values.any { it.second?.name == file.name }
            if (alreadyTracked) continue
            val archive = parseArchiveInfo(appContext, file) ?: continue
            val pkg = archive.packageName.orEmpty().ifEmpty { archive.applicationInfo?.packageName.orEmpty() }
            if (pkg.isEmpty()) continue
            val verCode = packageVersionCode(archive)
            val prev = result[pkg]
            if (prev != null && prev.first.versionCode >= verCode) continue
            val label = runCatching {
                archive.applicationInfo?.apply {
                    sourceDir = file.absolutePath
                    publicSourceDir = file.absolutePath
                }?.loadLabel(appContext.packageManager)?.toString()
            }.getOrNull()?.trim().orEmpty()
            val prevMeta = persisted[pkg]
            val meta = ApkDownloadMeta(
                packageName = pkg,
                appId = prevMeta?.appId ?: 0,
                appName = prevMeta?.appName?.ifEmpty { label } ?: label,
                versionName = archive.versionName.orEmpty().ifEmpty { prevMeta?.versionName.orEmpty() },
                versionCode = verCode,
                logo = prevMeta?.logo.orEmpty(),
                fileName = file.name,
                totalBytes = file.length(),
                updatedAt = file.lastModified(),
            )
            result[pkg] = meta to file
        }
        return result
    }

    private fun applyReconciled(
        appContext: Context,
        reconciled: Map<String, Pair<ApkDownloadMeta, File?>>,
    ) {
        var changed = false
        val validPackages = HashSet<String>(reconciled.keys)

        // Keep active transfers intact and remove stale ReadyToInstall entries whose files disappeared.
        for ((pkg, state) in states.toMap()) {
            when (state) {
                is ApkDownloadState.Resolving,
                is ApkDownloadState.Downloading,
                is ApkDownloadState.Failed,
                -> validPackages += pkg

                is ApkDownloadState.ReadyToInstall -> {
                    if (!state.file.exists()) {
                        states.remove(pkg)
                        metas.remove(pkg)
                        changed = true
                    }
                }

                ApkDownloadState.Idle -> Unit
            }
        }

        for ((pkg, pair) in reconciled) {
            val (meta, file) = pair
            val current = states[pkg]
            if (current is ApkDownloadState.Resolving || current is ApkDownloadState.Downloading) {
                continue
            }
            if (file != null && file.exists()) {
                if (current !is ApkDownloadState.ReadyToInstall || current.file != file) {
                    states[pkg] = ApkDownloadState.ReadyToInstall(meta.versionCode, file)
                }
                if (metas[pkg] != meta) {
                    metas[pkg] = meta
                    changed = true
                }
            }
        }

        for (pkg in metas.keys.toList()) {
            if (pkg !in validPackages) {
                metas.remove(pkg)
                changed = true
            }
        }

        if (changed) {
            persistMetas(appContext)
        }
    }

    fun allEntries(): List<ApkDownloadEntry> {
        val packages = LinkedHashSet<String>().apply {
            addAll(states.keys)
            addAll(metas.keys)
        }
        return packages.mapNotNull { pkg ->
            val state = states[pkg]
            val meta = metas[pkg]
            val effectiveState = when (state) {
                is ApkDownloadState.ReadyToInstall -> if (state.file.exists()) state else null
                ApkDownloadState.Idle, null -> null
                else -> state
            } ?: return@mapNotNull null

            val file = (effectiveState as? ApkDownloadState.ReadyToInstall)?.file
            val fileSize = when (effectiveState) {
                is ApkDownloadState.ReadyToInstall -> effectiveState.file.length()
                is ApkDownloadState.Downloading -> effectiveState.totalBytes.takeIf { it > 0L }
                    ?: meta?.totalBytes
                    ?: 0L
                else -> meta?.totalBytes ?: 0L
            }
            val versionCode = when (effectiveState) {
                is ApkDownloadState.Resolving -> effectiveState.versionCode
                is ApkDownloadState.Downloading -> effectiveState.versionCode
                is ApkDownloadState.ReadyToInstall -> effectiveState.versionCode
                is ApkDownloadState.Failed -> effectiveState.versionCode
                ApkDownloadState.Idle -> meta?.versionCode ?: 0L
            }

            ApkDownloadEntry(
                packageName = pkg,
                appId = meta?.appId ?: 0,
                appName = meta?.appName?.ifEmpty { pkg } ?: pkg,
                versionName = meta?.versionName.orEmpty(),
                versionCode = versionCode,
                apkVersionCode = meta?.apkVersionCode?.takeIf { it > 0L } ?: versionCode,
                logo = meta?.logo.orEmpty(),
                directUrl = meta?.directUrl.orEmpty(),
                sourceLabel = meta?.sourceLabel.orEmpty(),
                file = file,
                fileSizeBytes = fileSize,
                updatedAt = meta?.updatedAt ?: file?.lastModified() ?: 0L,
                state = effectiveState,
            )
        }.sortedWith(
            compareBy<ApkDownloadEntry> { it.sortBucket }
                .thenByDescending { it.updatedAt },
        )
    }

    fun activeCount(): Int = states.values.count {
        it is ApkDownloadState.Resolving || it is ApkDownloadState.Downloading
    }

    fun totalCachedBytes(): Long = states.values.sumOf { state ->
        (state as? ApkDownloadState.ReadyToInstall)?.file?.takeIf { it.exists() }?.length() ?: 0L
    }

    fun stateOf(packageName: String, versionCode: Long): ApkDownloadState {
        val current = states[packageName] ?: return ApkDownloadState.Idle
        return when (current) {
            is ApkDownloadState.Resolving -> if (current.versionCode == versionCode) current else ApkDownloadState.Idle
            is ApkDownloadState.Downloading -> if (current.versionCode == versionCode) current else ApkDownloadState.Idle
            is ApkDownloadState.ReadyToInstall -> {
                if (current.versionCode == versionCode && current.file.exists()) current else ApkDownloadState.Idle
            }
            is ApkDownloadState.Failed -> if (current.versionCode == versionCode) current else ApkDownloadState.Idle
            ApkDownloadState.Idle -> ApkDownloadState.Idle
        }
    }

    fun startOrToggle(
        context: Context,
        repository: CoolapkRepository,
        userAgent: String,
        packageName: String,
        appId: Int,
        versionCode: Long,
        appName: String = "",
        versionName: String = "",
        logo: String = "",
        directUrl: String = "",
        sourceLabel: String = "",
    ) {
        val appContext = context.applicationContext
        val current = stateOf(packageName, versionCode)
        when (current) {
            is ApkDownloadState.Resolving,
            is ApkDownloadState.Downloading,
            -> {
                cancel(packageName)
                appContext.toast("已取消下载")
                return
            }

            is ApkDownloadState.ReadyToInstall -> {
                launchInstaller(context, current.file)
                return
            }

            ApkDownloadState.Idle,
            is ApkDownloadState.Failed,
            -> Unit
        }

        jobs.remove(packageName)?.cancel()
        val now = System.currentTimeMillis()
        val prevMeta = metas[packageName]
        val apkFile = cachedApkFile(appContext, packageName, versionCode)
        val resolvedDirectUrl = directUrl.ifBlank { prevMeta?.directUrl.orEmpty() }
        val resolvedSource = sourceLabel.ifBlank { prevMeta?.sourceLabel.orEmpty() }
        val updatedMeta = ApkDownloadMeta(
            packageName = packageName,
            appId = if (appId > 0) appId else (prevMeta?.appId ?: 0),
            appName = appName.ifBlank { prevMeta?.appName.orEmpty() },
            versionName = versionName.ifBlank { prevMeta?.versionName.orEmpty() },
            versionCode = versionCode,
            apkVersionCode = prevMeta?.apkVersionCode ?: 0L,
            logo = logo.ifBlank { prevMeta?.logo.orEmpty() },
            fileName = apkFile.name,
            directUrl = resolvedDirectUrl,
            sourceLabel = resolvedSource,
            totalBytes = prevMeta?.totalBytes ?: 0L,
            updatedAt = now,
        )
        metas[packageName] = updatedMeta
        states[packageName] = ApkDownloadState.Resolving(versionCode)
        persistMetas(appContext)

        val job = scope.launch {
            val cacheKey = "$packageName:$versionCode"
            val tmpFile = File(apkFile.parentFile, "${apkFile.name}.tmp")
            try {
                // Reuse an already downloaded, verified APK of the exact same package & version.
                val cachedArchive = withContext(Dispatchers.IO) {
                    if (apkFile.exists() && apkFile.length() > 0L) parseAndVerifyApk(appContext, apkFile, packageName) else null
                }
                if (cachedArchive != null) {
                    val realVerCode = packageVersionCode(cachedArchive)
                    metas[packageName] = (metas[packageName] ?: updatedMeta).copy(
                        apkVersionCode = realVerCode,
                        fileName = apkFile.name,
                        totalBytes = apkFile.length(),
                        updatedAt = System.currentTimeMillis(),
                    )
                    states[packageName] = ApkDownloadState.ReadyToInstall(versionCode, apkFile)
                    persistMetas(appContext)
                    launchInstaller(context, apkFile)
                    return@launch
                }

                val targetUrl = resolvedDirectUrl.ifBlank { null }
                    ?: resolvedUrls[cacheKey]
                    ?: repository.appDownloadUrl(
                        packageName = packageName,
                        id = appId,
                        versionCode = versionCode.toInt(),
                    )?.also { resolvedUrls[cacheKey] = it }

                if (targetUrl.isNullOrBlank()) {
                    states[packageName] = ApkDownloadState.Failed(versionCode, "无法获取下载链接")
                    appContext.toast("无法获取下载链接，请稍后重试")
                    return@launch
                }

                states[packageName] = ApkDownloadState.Downloading(
                    versionCode = versionCode,
                    progress = -1f,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    speedBytesPerSec = 0L,
                )

                val downloaded = withContext(Dispatchers.IO) {
                    streamDownload(
                        url = targetUrl,
                        userAgent = userAgent,
                        tmpFile = tmpFile,
                        destFile = apkFile,
                        onProgress = { progress, readBytes, totalBytes, speedBytesPerSec ->
                            scope.launch {
                                if (states[packageName] is ApkDownloadState.Downloading) {
                                    states[packageName] = ApkDownloadState.Downloading(
                                        versionCode = versionCode,
                                        progress = progress,
                                        downloadedBytes = readBytes,
                                        totalBytes = totalBytes,
                                        speedBytesPerSec = speedBytesPerSec,
                                    )
                                    val curMeta = metas[packageName]
                                    if (curMeta != null && totalBytes > 0L && curMeta.totalBytes != totalBytes) {
                                        metas[packageName] = curMeta.copy(totalBytes = totalBytes)
                                    }
                                }
                            }
                        },
                    )
                }

                if (!downloaded) {
                    states[packageName] = ApkDownloadState.Failed(versionCode, "下载未完成")
                    appContext.toast("下载未完成，请重试")
                    return@launch
                }

                val archive = withContext(Dispatchers.IO) { parseAndVerifyApk(appContext, apkFile, packageName) }
                if (archive == null) {
                    withContext(Dispatchers.IO) { apkFile.delete() }
                    states[packageName] = ApkDownloadState.Failed(versionCode, "安装包校验失败")
                    appContext.toast("安装包校验失败，请重试")
                    return@launch
                }

                val realVerCode = packageVersionCode(archive)
                metas[packageName] = (metas[packageName] ?: updatedMeta).copy(
                    apkVersionCode = realVerCode,
                    fileName = apkFile.name,
                    totalBytes = apkFile.length(),
                    updatedAt = System.currentTimeMillis(),
                )
                states[packageName] = ApkDownloadState.ReadyToInstall(versionCode, apkFile)
                persistMetas(appContext)
                launchInstaller(context, apkFile)
            } catch (e: CancellationException) {
                withContext(Dispatchers.IO) { tmpFile.delete() }
                if (states[packageName] !is ApkDownloadState.ReadyToInstall) {
                    states.remove(packageName)
                }
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.IO) { tmpFile.delete() }
                resolvedUrls.remove(cacheKey)
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "网络异常"
                states[packageName] = ApkDownloadState.Failed(versionCode, msg)
                appContext.toast("下载失败：$msg")
            } finally {
                jobs.remove(packageName)
            }
        }
        jobs[packageName] = job
    }

    fun cancel(packageName: String) {
        jobs.remove(packageName)?.cancel()
        states.remove(packageName)
    }

    fun install(context: Context, entry: ApkDownloadEntry) {
        val file = entry.file ?: return
        if (!file.exists()) {
            states.remove(entry.packageName)
            metas.remove(entry.packageName)
            persistMetas(context.applicationContext)
            context.applicationContext.toast("安装包文件已失效")
            return
        }
        launchInstaller(context, file)
    }

    fun remove(context: Context, packageName: String) {
        val appContext = context.applicationContext
        jobs.remove(packageName)?.cancel()
        val currentState = states.remove(packageName)
        val removedMeta = metas.remove(packageName)
        persistMetas(appContext)

        val updatesDir = File(appContext.cacheDir, "updates")
        val targetFiles = buildList {
            (currentState as? ApkDownloadState.ReadyToInstall)?.file?.let(::add)
            removedMeta?.fileName?.takeIf { it.isNotEmpty() }?.let { add(File(updatesDir, it)) }
            val ver = removedMeta?.versionCode ?: 0L
            if (ver > 0L) add(cachedApkFile(appContext, packageName, ver))
        }.distinctBy { it.absolutePath }

        scope.launch(Dispatchers.IO) {
            for (file in targetFiles) {
                file.delete()
                File(file.parentFile, "${file.name}.tmp").delete()
            }
        }
    }

    fun clearInstalled(context: Context, installedVersions: Map<String, Long>): Int {
        val targets = allEntries().filter { entry ->
            val compareVer = entry.apkVersionCode.takeIf { it > 0L } ?: entry.versionCode
            entry.state is ApkDownloadState.ReadyToInstall &&
                compareVer > 0L &&
                (installedVersions[entry.packageName] ?: -1L) >= compareVer
        }
        targets.forEach { remove(context, it.packageName) }
        return targets.size
    }

    fun clearAll(context: Context) {
        val appContext = context.applicationContext
        for (pkg in jobs.keys.toList()) {
            jobs.remove(pkg)?.cancel()
        }
        states.clear()
        metas.clear()
        persistMetas(appContext)
        scope.launch(Dispatchers.IO) {
            File(appContext.cacheDir, "updates")
                .listFiles()
                ?.forEach { if (it.isFile) it.delete() }
        }
    }

    /** Clears state and removes the cached APK once [packageName] is installed at >= target version. */
    fun onPackageInstalled(context: Context, packageName: String, installedVersionCode: Long) {
        val current = states[packageName]
        val meta = metas[packageName]
        val stateVersion = when (current) {
            is ApkDownloadState.ReadyToInstall -> current.versionCode
            is ApkDownloadState.Failed -> current.versionCode
            is ApkDownloadState.Downloading -> current.versionCode
            is ApkDownloadState.Resolving -> current.versionCode
            else -> null
        }
        val compareVersion = meta?.apkVersionCode?.takeIf { it > 0L } ?: stateVersion
        if (compareVersion != null && compareVersion > 0L && installedVersionCode >= compareVersion) {
            jobs.remove(packageName)?.cancel()
            states.remove(packageName)
            metas.remove(packageName)
            persistMetas(context.applicationContext)
            val file = (current as? ApkDownloadState.ReadyToInstall)?.file
                ?: stateVersion?.let { cachedApkFile(context.applicationContext, packageName, it) }
            if (file != null) scope.launch(Dispatchers.IO) { file.delete() }
        }
    }

    /** Loads the embedded app icon from a downloaded APK file for offline fallback rendering. */
    fun loadApkIcon(context: Context, file: File): Drawable? = runCatching {
        val info = parseArchiveInfo(context, file) ?: return@runCatching null
        val appInfo = info.applicationInfo ?: return@runCatching null
        appInfo.sourceDir = file.absolutePath
        appInfo.publicSourceDir = file.absolutePath
        appInfo.loadIcon(context.packageManager)
    }.getOrNull()

    private suspend fun streamDownload(
        url: String,
        userAgent: String,
        tmpFile: File,
        destFile: File,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit,
    ): Boolean {
        val request = Request.Builder()
            .url(url)
            .apply {
                if (userAgent.isNotBlank()) header("User-Agent", userAgent)
            }
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val body = response.body
            val totalBytes = body.contentLength()
            var downloadedBytes = 0L

            destFile.parentFile?.mkdirs()
            tmpFile.delete()
            body.byteStream().use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var lastEmit = 0L
                    var speedWindowStart = System.currentTimeMillis()
                    var speedWindowBytes = 0L
                    var smoothedSpeed = 0L
                    while (true) {
                        if (!kotlinx.coroutines.currentCoroutineContext().isActive) {
                            throw CancellationException()
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        speedWindowBytes += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - speedWindowStart
                        if (elapsed >= 400L) {
                            val instantSpeed = (speedWindowBytes * 1000L) / elapsed
                            smoothedSpeed = if (smoothedSpeed == 0L) {
                                instantSpeed
                            } else {
                                (smoothedSpeed * 3L + instantSpeed * 2L) / 5L
                            }
                            speedWindowStart = now
                            speedWindowBytes = 0L
                        }
                        if (now - lastEmit >= 120L || (totalBytes > 0 && downloadedBytes == totalBytes)) {
                            lastEmit = now
                            val currentSpeed = if (smoothedSpeed > 0L) {
                                smoothedSpeed
                            } else if (elapsed > 0L) {
                                (speedWindowBytes * 1000L) / elapsed
                            } else {
                                0L
                            }
                            val progress = if (totalBytes > 0) {
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                -1f
                            }
                            onProgress(progress, downloadedBytes, totalBytes, currentSpeed)
                        }
                    }
                    output.flush()
                }
            }

            if (totalBytes > 0 && downloadedBytes < totalBytes) {
                tmpFile.delete()
                return false
            }

            destFile.delete()
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }
            return true
        }
    }

    private fun expectedApkFileName(packageName: String, versionCode: Long): String {
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return "apk-$safePkg-$versionCode.apk"
    }

    private fun cachedApkFile(context: Context, packageName: String, versionCode: Long): File {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        return File(updatesDir, expectedApkFileName(packageName, versionCode))
    }

    private fun parseArchiveInfo(context: Context, file: File): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }
    }.getOrNull()

    private fun packageVersionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()

    private fun parseAndVerifyApk(context: Context, file: File, expectedPackage: String): PackageInfo? {
        val archive = parseArchiveInfo(context, file) ?: return null
        val archivePackage = archive.packageName.ifEmpty { archive.applicationInfo?.packageName.orEmpty() }
        return if (archivePackage.isEmpty() || expectedPackage.isEmpty() || archivePackage == expectedPackage) {
            archive
        } else {
            null
        }
    }

    private fun readMetaFile(appContext: Context): List<ApkDownloadMeta> {
        val file = File(appContext.filesDir, META_FILE_NAME)
        if (!file.isFile) return emptyList()
        return runCatching {
            ApkDownloadMeta.decodeList(file.readText())
        }.getOrDefault(emptyList())
    }

    private fun persistMetas(appContext: Context) {
        val snapshot = metas.values.toList()
        scope.launch(Dispatchers.IO) {
            runCatching {
                val target = File(appContext.filesDir, META_FILE_NAME)
                val tmp = File(appContext.filesDir, "$META_FILE_NAME.tmp")
                tmp.writeText(ApkDownloadMeta.encodeList(snapshot))
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
            }
        }
    }

    private fun launchInstaller(context: Context, file: File) {
        runCatching {
            InAppUpdater.installApk(context, file)
        }.onFailure {
            context.applicationContext.toast("无法调起系统安装器：${it.message ?: "请检查安装权限"}")
        }
    }
}

/**
 * Listens for package install/replace broadcasts and lifecycle ON_RESUME so app update screens
 * immediately detect completed installs and hide/refresh the updated app.
 */
@Composable
fun ObservePackageInstallEvents(
    context: Context,
    onPackageChanged: (packageName: String?) -> Unit,
) {
    val currentCallback = rememberUpdatedState(onPackageChanged)
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val pkg = intent?.data?.schemeSpecificPart
                currentCallback.value(pkg)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    DisposableEffect(lifecycleOwner) {
        var sawPause = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> sawPause = true
                Lifecycle.Event.ON_RESUME -> if (sawPause) {
                    sawPause = false
                    currentCallback.value(null)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
