package app.awavenue.c001apk.data.stores

sealed interface HistoricalSourceTarget {
    data class Coolapk(
        val appId: Int,
        val versionCode: Long,
    ) : HistoricalSourceTarget

    data class Store(
        val version: StoreHistoryVersion,
    ) : HistoricalSourceTarget
}

data class HistoricalSourceOffer(
    val sourceId: String,
    val sourceLabel: String,
    val sortOrder: Int,
    val versionName: String,
    val versionCode: Long,
    val sizeBytes: Long = 0L,
    val sizeLabel: String = "",
    val updatedAt: Long = 0L,
    val minSdkVersion: Int = 0,
    val changeLog: String = "",
    val iconUrl: String = "",
    val target: HistoricalSourceTarget,
)

data class HistoricalVersionGroup(
    val key: String,
    val versionName: String,
    val versionCode: Long,
    val offers: List<HistoricalSourceOffer>,
    val updatedAt: Long = 0L,
    val minSdkVersion: Int = 0,
    val changeLog: String = "",
)

/**
 * Merges Coolapk's current version (if any) with historical and store versions from third-party
 * stores into unified version groups keyed by `versionCode` (or `versionName` when `versionCode <= 0`),
 * ordered newest-first while preserving distinct selectable download sources per version.
 */
internal fun mergeHistoricalVersions(
    coolapkOffer: HistoricalSourceOffer?,
    storeVersions: List<StoreHistoryVersion>,
): List<HistoricalVersionGroup> {
    val allOffers = buildList {
        if (coolapkOffer != null) add(coolapkOffer)
        storeVersions.forEach { version ->
            add(
                HistoricalSourceOffer(
                    sourceId = version.source.id,
                    sourceLabel = version.source.label,
                    sortOrder = 1 + version.source.ordinal,
                    versionName = version.versionName,
                    versionCode = version.versionCode,
                    sizeBytes = version.sizeBytes,
                    updatedAt = version.updatedAt,
                    minSdkVersion = version.minSdkVersion,
                    changeLog = version.changeLog,
                    iconUrl = version.iconUrl,
                    target = HistoricalSourceTarget.Store(version),
                ),
            )
        }
    }
    if (allOffers.isEmpty()) return emptyList()

    val grouped = LinkedHashMap<String, MutableList<HistoricalSourceOffer>>()
    allOffers.forEach { offer ->
        val key = if (offer.versionCode > 0L) {
            "vc:${offer.versionCode}"
        } else {
            "vn:${offer.versionName.trim()}"
        }
        grouped.getOrPut(key) { mutableListOf() }.add(offer)
    }

    return grouped.entries.map { (key, rawOffers) ->
        val dedupedOffers = rawOffers
            .groupBy { it.sourceId }
            .values
            .map { sameSource ->
                sameSource.firstOrNull { it.sizeBytes > 0L } ?: sameSource.first()
            }
            .sortedBy { it.sortOrder }

        val bestName = dedupedOffers.firstNotNullOfOrNull { it.versionName.takeIf(String::isNotBlank) }.orEmpty()
        val bestCode = dedupedOffers.maxOf { it.versionCode }
        val bestUpdatedAt = dedupedOffers.maxOf { it.updatedAt }
        val bestMinSdk = dedupedOffers.firstNotNullOfOrNull { it.minSdkVersion.takeIf { sdk -> sdk > 0 } } ?: 0
        val bestChangelog = dedupedOffers.firstNotNullOfOrNull { it.changeLog.takeIf(String::isNotBlank) }.orEmpty()

        HistoricalVersionGroup(
            key = key,
            versionName = bestName,
            versionCode = bestCode,
            offers = dedupedOffers,
            updatedAt = bestUpdatedAt,
            minSdkVersion = bestMinSdk,
            changeLog = bestChangelog,
        )
    }.sortedWith(
        compareByDescending<HistoricalVersionGroup> { it.versionCode }
            .thenByDescending { it.updatedAt },
    )
}

internal fun availableHistorySources(groups: List<HistoricalVersionGroup>): List<Pair<String, String>> =
    groups
        .flatMap { it.offers }
        .distinctBy { it.sourceId }
        .sortedBy { it.sortOrder }
        .map { it.sourceId to it.sourceLabel }

internal fun filterHistoricalGroups(
    groups: List<HistoricalVersionGroup>,
    selectedSourceId: String?,
): List<HistoricalVersionGroup> {
    if (selectedSourceId.isNullOrBlank()) return groups
    return groups.filter { group -> group.offers.any { it.sourceId == selectedSourceId } }
}
