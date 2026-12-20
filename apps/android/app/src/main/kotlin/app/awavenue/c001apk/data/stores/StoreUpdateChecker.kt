package app.awavenue.c001apk.data.stores

import app.awavenue.c001apk.data.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Coordinates anonymous third-party store update checks and download resolution,
 * caching batch & per-package results for a short TTL so navigating between the
 * update list, app tab badge, and unlisted app pages does not repeat network calls.
 */
class StoreUpdateChecker internal constructor(
    private val enabledStoreIdsProvider: () -> Set<String>,
    private val clients: List<StoreClient>,
    private val signingCertsProvider: ((String) -> Set<String>)? = null,
) {
    constructor(
        settings: AppSettings,
        baseClient: OkHttpClient,
        cacheRoot: File? = null,
        signingCertsProvider: ((String) -> Set<String>)? = null,
        clients: List<StoreClient> = buildDefaultClients(
            settings = settings,
            baseClient = baseClient,
            cacheRoot = cacheRoot,
        ),
    ) : this(
        enabledStoreIdsProvider = { settings.enabledStoreSources },
        clients = clients,
        signingCertsProvider = signingCertsProvider,
    )

    private val batchLock = Any()
    private var cachedBatchAt = 0L
    private var cachedEnabledIds: Set<String> = emptySet()
    private var cachedBatch: Map<String, List<StoreUpdate>> = emptyMap()

    private val perPackageLookupCache = ConcurrentHashMap<String, CachedPackageLookup>()

    private data class CachedPackageLookup(
        val checkedAt: Long,
        val enabledIds: Set<String>,
        val items: List<StoreUpdate>,
    )

    data class StoreHistoryLookupResult(
        val versions: List<StoreHistoryVersion>,
        val queriedSources: List<StoreSource>,
        val failedSources: Map<StoreSource, String> = emptyMap(),
        val wandoujiaAppId: Long = 0L,
        val wandoujiaNextOffset: Int? = null,
    )

    fun enabledSources(): List<StoreClient> {
        val enabled = enabledStoreIdsProvider()
        return clients.filter { it.source.id in enabled }
    }

    /**
     * Checks all enabled stores for updates and returns candidates grouped by exact package name.
     * Failures in any single store are isolated so working stores still return results.
     */
    suspend fun checkAllCandidates(
        installed: List<StorePackage>,
        force: Boolean = false,
    ): Map<String, List<StoreUpdate>> {
        val activeClients = enabledSources()
        if (activeClients.isEmpty() || installed.isEmpty()) return emptyMap()
        val enabledIds = activeClients.mapTo(linkedSetOf()) { it.source.id }

        val now = System.currentTimeMillis()
        if (!force) {
            synchronized(batchLock) {
                if (cachedBatchAt > 0L &&
                    now - cachedBatchAt < CACHE_TTL_MILLIS &&
                    cachedEnabledIds == enabledIds
                ) {
                    return filterAgainstInstalled(cachedBatch, installed)
                }
            }
        }

        val installedByPkg = installed.associateBy { it.packageName }
        val results = supervisorScope {
            activeClients.map { client ->
                async {
                    try {
                        client.checkUpdates(installed)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
            }.awaitAll().flatten()
        }

        val installedCertCache = HashMap<String, Set<String>>()
        val grouped = results
            .filter { candidate ->
                val local = installedByPkg[candidate.packageName] ?: return@filter false
                if (candidate.versionCode <= local.versionCode) return@filter false
                isSignerCompatible(candidate, installedCertCache)
            }
            .groupBy { it.packageName }
            .mapValues { (_, list) ->
                list.distinctBy { it.source }
                    .sortedWith(
                        compareByDescending<StoreUpdate> { it.versionCode }
                            .thenBy { it.source.ordinal },
                    )
            }

        synchronized(batchLock) {
            cachedBatchAt = System.currentTimeMillis()
            cachedEnabledIds = enabledIds
            cachedBatch = grouped
        }
        return grouped
    }

    fun cachedForPackage(packageName: String): List<StoreUpdate> {
        val enabledIds = enabledStoreIdsProvider()
        val now = System.currentTimeMillis()
        val perPkg = perPackageLookupCache[packageName]
        if (perPkg != null && now - perPkg.checkedAt < CACHE_TTL_MILLIS && perPkg.enabledIds == enabledIds) {
            return perPkg.items
        }
        synchronized(batchLock) {
            if (cachedBatchAt > 0L && now - cachedBatchAt < CACHE_TTL_MILLIS && cachedEnabledIds == enabledIds) {
                return cachedBatch[packageName].orEmpty()
            }
        }
        return emptyList()
    }

    /**
     * Queries the user's enabled stores for a single package (including when already at latest),
     * used for the download source picker on app detail and history pages.
     */
    suspend fun lookupPackage(
        installed: StorePackage,
        force: Boolean = false,
    ): List<StoreUpdate> {
        val activeClients = enabledSources()
        if (activeClients.isEmpty() || installed.packageName.isBlank()) return emptyList()
        val enabledIds = activeClients.mapTo(linkedSetOf()) { it.source.id }
        val now = System.currentTimeMillis()
        if (!force) {
            perPackageLookupCache[installed.packageName]?.let { cached ->
                if (now - cached.checkedAt < CACHE_TTL_MILLIS && cached.enabledIds == enabledIds) {
                    return cached.items
                }
            }
        }

        val found = supervisorScope {
            activeClients.map { client ->
                async {
                    try {
                        client.lookupPackage(installed)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                }
            }.awaitAll().filterNotNull()
        }.distinctBy { it.source }
            .sortedWith(
                compareByDescending<StoreUpdate> { it.versionCode }
                    .thenBy { it.source.ordinal },
            )

        perPackageLookupCache[installed.packageName] = CachedPackageLookup(
            checkedAt = System.currentTimeMillis(),
            enabledIds = enabledIds,
            items = found,
        )
        return found
    }

    suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload {
        val client = clients.firstOrNull { it.source == update.source }
            ?: throw IllegalStateException("未找到商店源: ${update.source.label}")
        return client.resolveDownload(update, installed)
    }

    /**
     * Collects historical versions from archive-capable sources (`Wandoujia`, `F-Droid`, `IzzyOnDroid`)
     * along with current versions advertised by other enabled store sources for comparison and source
     * selection.
     */
    suspend fun lookupHistory(
        packageName: String,
        wandoujiaAppId: Long = 0L,
        installedVersionCode: Long = 1L,
        installedVersionName: String = "",
    ): StoreHistoryLookupResult {
        if (packageName.isBlank()) {
            return StoreHistoryLookupResult(emptyList(), emptyList())
        }
        val activeClients = enabledSources().distinctBy { it.source }
        if (activeClients.isEmpty()) {
            return StoreHistoryLookupResult(emptyList(), emptyList())
        }

        val probePackage = StorePackage(
            packageName = packageName,
            versionCode = installedVersionCode.coerceAtLeast(1L),
            versionName = installedVersionName,
        )
        val cachedLatest = cachedForPackage(packageName).associateBy { it.source }

        val failed = LinkedHashMap<StoreSource, String>()
        var resolvedWdjAppId = wandoujiaAppId
        var nextOffset: Int? = null
        val versions = mutableListOf<StoreHistoryVersion>()

        supervisorScope {
            val jobs = activeClients.map { client ->
                async {
                    when (client) {
                        is WandoujiaStoreClient -> {
                            try {
                                val page = client.lookupHistory(packageName, appId = wandoujiaAppId, offset = 0)
                                Triple(client.source, page, null as StoreUpdate?)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Triple(client.source, e.message ?: "查询失败", null)
                            }
                        }

                        is FDroidRepoClient -> {
                            try {
                                val items = client.lookupHistory(packageName)
                                Triple(client.source, items, null as StoreUpdate?)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Triple(client.source, e.message ?: "索引读取失败", null)
                            }
                        }

                        else -> {
                            val latest = cachedLatest[client.source] ?: try {
                                client.lookupPackage(probePackage)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                null
                            }
                            Triple(client.source, null, latest)
                        }
                    }
                }
            }.awaitAll()

            jobs.forEach { (source, payload, latest) ->
                when (payload) {
                    is StoreHistoryPage -> {
                        if (payload.appId > 0L) resolvedWdjAppId = payload.appId
                        nextOffset = payload.nextOffset
                        versions += payload.items
                    }

                    is List<*> -> {
                        @Suppress("UNCHECKED_CAST")
                        versions += payload as List<StoreHistoryVersion>
                    }

                    is String -> {
                        failed[source] = payload
                    }

                    null -> {
                        latest?.let { update ->
                            versions += StoreHistoryVersion(
                                packageName = update.packageName,
                                displayName = update.displayName,
                                versionName = update.versionName,
                                versionCode = update.versionCode,
                                sizeBytes = update.sizeBytes,
                                source = update.source,
                                changeLog = update.changeLog,
                                iconUrl = update.iconUrl,
                                appId = update.appId,
                                downloadUrl = update.downloadUrl,
                                requiredSigners = update.requiredSigners,
                                metadata = update.metadata,
                            )
                        }
                    }
                }
            }
        }

        return StoreHistoryLookupResult(
            versions = versions.sortedWith(
                compareByDescending<StoreHistoryVersion> { it.versionCode }
                    .thenBy { it.source.ordinal },
            ),
            queriedSources = activeClients.map { it.source },
            failedSources = failed,
            wandoujiaAppId = resolvedWdjAppId,
            wandoujiaNextOffset = nextOffset,
        )
    }

    suspend fun loadMoreWandoujiaHistory(
        packageName: String,
        wandoujiaAppId: Long,
        offset: Int,
    ): StoreHistoryPage {
        val wdj = clients.filterIsInstance<WandoujiaStoreClient>().firstOrNull()
            ?: return StoreHistoryPage(emptyList())
        return wdj.lookupHistory(packageName = packageName, appId = wandoujiaAppId, offset = offset)
    }

    private fun filterAgainstInstalled(
        source: Map<String, List<StoreUpdate>>,
        installed: List<StorePackage>,
    ): Map<String, List<StoreUpdate>> {
        val byPkg = installed.associateBy { it.packageName }
        return buildMap {
            for ((pkg, candidates) in source) {
                val local = byPkg[pkg] ?: continue
                val valid = candidates.filter { it.versionCode > local.versionCode }
                if (valid.isNotEmpty()) put(pkg, valid)
            }
        }
    }

    private fun isSignerCompatible(
        candidate: StoreUpdate,
        certCache: MutableMap<String, Set<String>>,
    ): Boolean {
        if (candidate.requiredSigners.isEmpty() || signingCertsProvider == null) return true
        val installedCerts = certCache.getOrPut(candidate.packageName) {
            signingCertsProvider.invoke(candidate.packageName)
        }
        if (installedCerts.isEmpty()) return true
        return candidate.requiredSigners.any { required ->
            installedCerts.any { it.equals(required, ignoreCase = true) }
        }
    }

    private companion object {
        const val CACHE_TTL_MILLIS = 3 * 60 * 1000L

        fun buildDefaultClients(
            settings: AppSettings,
            baseClient: OkHttpClient,
            cacheRoot: File?,
        ): List<StoreClient> {
            val anonSeed = settings.installTime.ifBlank { "c001apk-anonymous" }
            return buildList {
                if (cacheRoot != null) {
                    add(FDroidRepoClient(FDroidRepoClient.FDROID_CONFIG, baseClient, cacheRoot))
                    add(FDroidRepoClient(FDroidRepoClient.IZZYONDROID_CONFIG, baseClient, cacheRoot))
                }
                add(XiaomiStoreClient(baseClient))
                add(WandoujiaStoreClient(baseClient))
                add(VivoStoreClient(baseClient))
                add(OppoStoreClient(baseClient, instanceId = anonSeed))
                add(HuaweiStoreClient(baseClient, installSeed = anonSeed))
                add(HonorStoreClient(baseClient, instanceId = anonSeed))
                add(TapTapStoreClient(baseClient, uidSeed = anonSeed))
                add(SamsungStoreClient(baseClient, installationId = anonSeed))
                add(TencentStoreClient(baseClient))
            }
        }
    }
}
