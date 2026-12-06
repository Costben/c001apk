package app.awavenue.c001apk.data.stores

import app.awavenue.c001apk.data.GitHubApkAsset
import app.awavenue.c001apk.data.GitHubAppRelease
import java.util.Locale

sealed interface HistoricalSourceTarget {
    data class Coolapk(
        val appId: Int,
        val versionCode: Long,
    ) : HistoricalSourceTarget

    data class Store(
        val version: StoreHistoryVersion,
    ) : HistoricalSourceTarget

    data class GitHub(
        val release: GitHubAppRelease,
        val asset: GitHubApkAsset?,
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
    val prerelease: Boolean = false,
)

internal const val GITHUB_SOURCE_ID = "github"

/**
 * Merges Coolapk's current version (if any), third-party store versions, and bound GitHub releases
 * into unified version groups ordered newest-first while preserving distinct selectable download
 * sources per version.
 */
internal fun mergeHistoricalVersions(
    coolapkOffer: HistoricalSourceOffer?,
    storeVersions: List<StoreHistoryVersion>,
    githubReleases: List<GitHubAppRelease> = emptyList(),
    deviceAbis: List<String> = emptyList(),
): List<HistoricalVersionGroup> {
    val storeOffers = buildList {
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

    val groupedByStoreKey = LinkedHashMap<String, MutableList<HistoricalSourceOffer>>()
    storeOffers.forEach { offer ->
        val key = if (offer.versionCode > 0L) {
            "vc:${offer.versionCode}"
        } else {
            "vn:${offer.versionName.trim()}"
        }
        groupedByStoreKey.getOrPut(key) { mutableListOf() }.add(offer)
    }

    val mergedGroups = groupedByStoreKey.entries.map { (key, rawOffers) ->
        val dedupedOffers = rawOffers
            .groupBy { it.sourceId }
            .values
            .map { sameSource ->
                sameSource.firstOrNull { it.sizeBytes > 0L } ?: sameSource.first()
            }
            .sortedBy { it.sortOrder }
            .toMutableList()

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
    }.toMutableList()

    val ghSortOrder = 1 + StoreSource.entries.size
    githubReleases.distinctBy { it.tagName }.forEach { release ->
        val asset = release.pickApkAsset(deviceAbis)
        val publishedMillis = (release.publishedAt ?: 0L) * 1000L
        val ghOffer = HistoricalSourceOffer(
            sourceId = GITHUB_SOURCE_ID,
            sourceLabel = "GitHub",
            sortOrder = ghSortOrder,
            versionName = release.displayVersion,
            versionCode = 0L,
            sizeBytes = asset?.sizeBytes ?: 0L,
            updatedAt = publishedMillis,
            changeLog = release.notes,
            target = HistoricalSourceTarget.GitHub(release = release, asset = asset),
        )
        val tagNorm = normalizeVersionTag(release.tagName)
        val nameNorm = normalizeVersionTag(release.releaseName)
        val matchIndex = mergedGroups.indexOfFirst { group ->
            val groupNorm = normalizeVersionTag(group.versionName)
            groupNorm.isNotEmpty() &&
                group.offers.none { it.sourceId == GITHUB_SOURCE_ID } &&
                (groupNorm == tagNorm || (nameNorm.isNotEmpty() && groupNorm == nameNorm))
        }
        if (matchIndex >= 0) {
            val existing = mergedGroups[matchIndex]
            mergedGroups[matchIndex] = existing.copy(
                offers = (existing.offers + ghOffer).sortedBy { it.sortOrder },
                updatedAt = maxOf(existing.updatedAt, publishedMillis),
                changeLog = existing.changeLog.ifBlank { release.notes },
                prerelease = existing.prerelease || release.prerelease,
            )
        } else {
            mergedGroups += HistoricalVersionGroup(
                key = "gh:${release.tagName}",
                versionName = release.displayVersion,
                versionCode = 0L,
                offers = listOf(ghOffer),
                updatedAt = publishedMillis,
                changeLog = release.notes,
                prerelease = release.prerelease,
            )
        }
    }

    return mergedGroups
        .withIndex()
        .sortedWith { (idxA, a), (idxB, b) ->
            compareGroupsNewestFirst(a, idxA, b, idxB)
        }
        .map { it.value }
}

private fun compareGroupsNewestFirst(
    a: HistoricalVersionGroup,
    indexA: Int,
    b: HistoricalVersionGroup,
    indexB: Int,
): Int {
    if (a.versionCode > 0L && b.versionCode > 0L && a.versionCode != b.versionCode) {
        return b.versionCode.compareTo(a.versionCode)
    }
    if (a.versionCode == 0L && b.versionCode == 0L) {
        if (a.updatedAt != b.updatedAt) return b.updatedAt.compareTo(a.updatedAt)
        return indexA.compareTo(indexB)
    }
    if (a.updatedAt > 0L && b.updatedAt > 0L && a.updatedAt != b.updatedAt) {
        return b.updatedAt.compareTo(a.updatedAt)
    }
    val numsA = numericVersionParts(a.versionName)
    val numsB = numericVersionParts(b.versionName)
    if (numsA.isNotEmpty() && numsB.isNotEmpty()) {
        val len = maxOf(numsA.size, numsB.size)
        for (i in 0 until len) {
            val partA = numsA.getOrElse(i) { 0L }
            val partB = numsB.getOrElse(i) { 0L }
            if (partA != partB) return partB.compareTo(partA)
        }
    }
    return indexA.compareTo(indexB)
}

internal fun normalizeVersionTag(raw: String): String =
    raw.trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('+')
        .lowercase(Locale.ROOT)

private fun numericVersionParts(versionName: String): List<Long> =
    Regex("""\d+""")
        .findAll(normalizeVersionTag(versionName).substringBefore('-'))
        .mapNotNull { it.value.toLongOrNull() }
        .toList()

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
