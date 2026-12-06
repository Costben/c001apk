package app.awavenue.c001apk.data.stores

enum class StoreSource(val id: String, val label: String) {
    XIAOMI("xiaomi", "小米"),
    WANDOUJIA("wandoujia", "豌豆荚"),
    ;

    companion object {
        val DEFAULT_IDS: Set<String> = entries.mapTo(linkedSetOf()) { it.id }

        fun fromId(id: String): StoreSource? = entries.firstOrNull { it.id == id }
    }
}

data class StorePackage(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val isSystemApp: Boolean = false,
)

data class StoreUpdate(
    val packageName: String,
    val displayName: String,
    val versionName: String,
    val versionCode: Long,
    val sizeBytes: Long,
    val changeLog: String,
    val iconUrl: String,
    val source: StoreSource,
    val appId: Long = 0L,
    val downloadUrl: String = "",
)

data class StoreDownload(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val expectedDigest: String = "",
    val sizeBytes: Long = 0L,
)

interface StoreClient {
    val source: StoreSource

    suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate>

    suspend fun lookupPackage(installed: StorePackage): StoreUpdate?

    suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload
}
