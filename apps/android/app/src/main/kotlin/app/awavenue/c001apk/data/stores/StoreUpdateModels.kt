package app.awavenue.c001apk.data.stores

enum class StoreSource(
    val id: String,
    val label: String,
    val fullName: String,
    val summary: String,
    val isOpenSource: Boolean = false,
    val defaultEnabled: Boolean = true,
) {
    FDROID(
        id = "fdroid",
        label = "F-Droid",
        fullName = "F-Droid",
        summary = "开源应用仓库（优先国内镜像与签名匹配）",
        isOpenSource = true,
    ),
    IZZYONDROID(
        id = "izzyondroid",
        label = "IzzyOnDroid",
        fullName = "IzzyOnDroid",
        summary = "开源社区仓库（保留上游开发者原签名）",
        isOpenSource = true,
    ),
    XIAOMI(
        id = "xiaomi",
        label = "小米",
        fullName = "小米应用商店",
        summary = "匿名批量查询（上传已安装应用包名与版本号）",
    ),
    WANDOUJIA(
        id = "wandoujia",
        label = "豌豆荚",
        fullName = "豌豆荚",
        summary = "匿名批量查询（上传已安装应用包名与版本号）",
    ),
    VIVO(
        id = "vivo",
        label = "vivo",
        fullName = "vivo 应用商店",
        summary = "匿名批量查询（上传已安装应用包名与版本号）",
    ),
    OPPO(
        id = "oppo",
        label = "OPPO",
        fullName = "OPPO 软件商店",
        summary = "匿名批量查询（上传已安装应用包名与版本号）",
    ),
    HUAWEI(
        id = "huawei",
        label = "华为",
        fullName = "华为应用市场",
        summary = "匿名批量查询（上传已安装应用包名与版本号）",
    ),
    HONOR(
        id = "honor",
        label = "荣耀",
        fullName = "荣耀应用市场",
        summary = "匿名批量查询（上传已安装应用包名与版本号）",
    ),
    TAPTAP(
        id = "taptap",
        label = "TapTap",
        fullName = "TapTap",
        summary = "匿名批量查询游戏应用（上传包名与版本号）",
    ),
    SAMSUNG(
        id = "samsung",
        label = "三星",
        fullName = "三星应用商店",
        summary = "匿名批量查询（上传已安装应用包名与版本号）",
    ),
    TENCENT(
        id = "tencent",
        label = "应用宝",
        fullName = "应用宝",
        summary = "逐包查询（开启后可能略微增加检查耗时）",
        defaultEnabled = false,
    ),
    ;

    companion object {
        val DEFAULT_IDS: Set<String> = entries
            .filter { it.defaultEnabled }
            .mapTo(linkedSetOf()) { it.id }

        val OPEN_SOURCE_ENTRIES: List<StoreSource> = entries.filter { it.isOpenSource }

        val MARKET_ENTRIES: List<StoreSource> = entries.filterNot { it.isOpenSource }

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
    val requiredSigners: List<String> = emptyList(),
    val metadata: Map<String, String> = emptyMap(),
)

data class StoreDownload(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val expectedDigest: String = "",
    val sizeBytes: Long = 0L,
)

data class StoreHistoryVersion(
    val packageName: String,
    val displayName: String,
    val versionName: String,
    val versionCode: Long,
    val sizeBytes: Long,
    val source: StoreSource,
    val updatedAt: Long = 0L,
    val minSdkVersion: Int = 0,
    val changeLog: String = "",
    val iconUrl: String = "",
    val appId: Long = 0L,
    val downloadUrl: String = "",
    val requiredSigners: List<String> = emptyList(),
    val metadata: Map<String, String> = emptyMap(),
) {
    fun toStoreUpdate(): StoreUpdate = StoreUpdate(
        packageName = packageName,
        displayName = displayName,
        versionName = versionName,
        versionCode = versionCode,
        sizeBytes = sizeBytes,
        changeLog = changeLog,
        iconUrl = iconUrl,
        source = source,
        appId = appId,
        downloadUrl = downloadUrl,
        requiredSigners = requiredSigners,
        metadata = metadata,
    )
}

data class StoreHistoryPage(
    val items: List<StoreHistoryVersion>,
    val appId: Long = 0L,
    val nextOffset: Int? = null,
) {
    val hasMore: Boolean get() = nextOffset != null && items.isNotEmpty()
}

interface StoreClient {
    val source: StoreSource

    suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate>

    suspend fun lookupPackage(installed: StorePackage): StoreUpdate?

    suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload
}
