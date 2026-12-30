package app.awavenue.c001apk.data.stores

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Anonymous Xiaomi Market update checker & download resolver ported from
 * `HSSkyBoy/AppMarket` (Apache-2.0) `XiaomiApi.kt`, `UpdateInfoProtocol.kt`,
 * and `XiaomiClient.kt`.
 */
class XiaomiStoreClient(
    baseClient: OkHttpClient,
    private val instanceId: String = randomHex(16),
    private val oaId: String = randomHex(16),
    private val supportedAbis: () -> List<String> = ::deviceSupportedAbis,
) : StoreClient {
    override val source: StoreSource = StoreSource.XIAOMI

    private val http = baseClient.newBuilder()
        .callTimeout(12, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val userAgent = "Dalvik/2.1.0 (Linux; U; Android $ANDROID_VERSION; $MODEL Build/$BUILD_ID)"

    override suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate> =
        withContext(Dispatchers.IO) {
            val eligible = installed
                .filter { !it.isSystemApp && it.packageName.isNotBlank() && it.versionCode > 0L }
                .distinctBy { it.packageName }
            if (eligible.isEmpty()) return@withContext emptyList()

            val localByPkg = eligible.associateBy { it.packageName }
            eligible.chunked(MAX_BATCH_SIZE).flatMap { batch ->
                val bodyText = postUpdateInfo(batch)
                parseUpdateInfoResponse(bodyText, localByPkg, onlyNewer = true)
            }
        }

    override suspend fun lookupPackage(installed: StorePackage): StoreUpdate? =
        withContext(Dispatchers.IO) {
            if (installed.packageName.isBlank()) return@withContext null
            val queryPkg = installed.copy(versionCode = 0L)
            val bodyText = postUpdateInfo(listOf(queryPkg))
            parseUpdateInfoResponse(
                bodyText = bodyText,
                localByPackage = mapOf(installed.packageName to installed),
                onlyNewer = false,
            ).maxByOrNull { it.versionCode }
        }

    override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload =
        withContext(Dispatchers.IO) {
            val requestedTarget = update.versionCode.takeIf { it > 0L }
            var parseTarget = requestedTarget
            val installedCode = installed.versionCode.takeIf { it > 0L }
            val retryVersionCode = previousVersionCode(installedCode)
            var requestVersionCode = initialDownloadRequestVersionCode(installedCode, requestedTarget)
            if (requestVersionCode != null && requestVersionCode == retryVersionCode) {
                parseTarget = null
            }

            var root = downloadMetaJson(
                update = update,
                installed = installed,
                targetVersionCode = requestedTarget,
                requestVersionCode = requestVersionCode,
                scene = DownloadScene.UPDATE,
            )
            if (shouldRetryWithPreviousInstalledVersion(root, requestedTarget, requestVersionCode) &&
                requestVersionCode != retryVersionCode
            ) {
                requestVersionCode = retryVersionCode
                parseTarget = null
                root = downloadMetaJson(
                    update = update,
                    installed = installed,
                    targetVersionCode = requestedTarget,
                    requestVersionCode = requestVersionCode,
                    scene = DownloadScene.UPDATE,
                )
            }
            if (isAlreadyAtDownloadTarget(root) && installed.isSystemApp && installed.versionCode > 0L) {
                requestVersionCode = retryVersionCode ?: requestVersionCode
                parseTarget = null
                root = downloadMetaJson(
                    update = update,
                    installed = installed,
                    targetVersionCode = null,
                    requestVersionCode = requestVersionCode,
                    scene = DownloadScene.DETAIL,
                )
            }
            if (shouldRetryWithPreviousInstalledVersion(root, requestedTarget, requestVersionCode) &&
                requestVersionCode != retryVersionCode
            ) {
                requestVersionCode = retryVersionCode
                parseTarget = null
                root = downloadMetaJson(
                    update = update,
                    installed = installed,
                    targetVersionCode = null,
                    requestVersionCode = requestVersionCode,
                    scene = DownloadScene.DETAIL,
                )
            }

            parseDownloadMetaResponse(
                root = root,
                expectedVersionCode = parseTarget ?: update.versionCode,
                strictTargetVersion = parseTarget != null,
                downloadHeaders = mapOf(
                    "User-Agent" to userAgent,
                    "ref" to "upgrade",
                ),
            )
        }

    private fun postUpdateInfo(packages: List<StorePackage>): String {
        val ordered = packages.sortedBy { it.packageName }
        val zeros = List(ordered.size) { "0" }.joinToString(",")
        val fields = commonParams().toMutableMap().apply {
            put("androidVersion", ANDROID_VERSION)
            put("apkSource", zeros)
            put("autoUpdateEnabled", "false")
            put("background", "false")
            put("downloadRestriction", "1")
            put("downloadRestrictionMode", "0")
            put("invalidSystemPackageHash", "null")
            put("privacyCompliance", "true")
            put("rankTypeV2", "true")
            put("session_id", instanceId + System.currentTimeMillis())
            put("showUnfitnessApp", "true")
            put("splits", zeros)
            put("packageName", ordered.joinToString(",") { it.packageName })
            put("versionCode", ordered.joinToString(",") { it.versionCode.toString() })
            put("oldApkHash", zeros)
            put("installedByMarket", zeros)
            put("ref", "update")
        }
        XiaomiSigner.signFormForUrl(UPDATE_URL, fields)
        val body = XiaomiSigner.query(fields).toRequestBody(FORM_MEDIA_TYPE)
        val request = Request.Builder()
            .url(UPDATE_URL)
            .header("User-Agent", userAgent)
            .post(body)
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body.string()
            if (!response.isSuccessful) {
                throw IllegalStateException("小米更新接口异常 HTTP ${response.code}")
            }
            return text
        }
    }

    private fun downloadMetaJson(
        update: StoreUpdate,
        installed: StorePackage,
        targetVersionCode: Long?,
        requestVersionCode: Long?,
        scene: DownloadScene,
    ): JsonObject {
        val appId = update.appId
        if (appId <= 0L) throw IllegalStateException("小米未返回有效的应用 ID")
        val now = System.currentTimeMillis()
        val params = commonParams().toMutableMap()
        val sceneParams = when (scene) {
            DownloadScene.DETAIL -> mapOf(
                "ad" to "0", "appId" to appId.toString(), "bundleType" to "main",
                "callerPackage" to "com.xiaomi.market", "callerSignature" to "88daa889de21a80bca64464243c9ede6",
                "downloadGrantType" to "0", "downloadImmediately" to "false", "launchWhenInstalled" to "false",
                "entrance" to "detail", "pageTag" to "detail", "keyword" to update.displayName,
                "pName" to update.packageName, "packageName" to update.packageName,
                "pageRef" to "com.miui.home", "originalPageRef" to "com.miui.home",
                "pos" to "detailInstallBtn", "ref" to "detail", "refPosition" to "0",
                "refs" to "input-searchResult-detail/$appId", "releaseType" to "0",
                "sid" to "${instanceId}default", "senderPackageName" to "com.xiaomi.market",
                "sourcePackage" to "com.xiaomi.market", "supportCompressType" to "1",
                "supportModifyUrl" to "true", "supportSdm" to "true", "supportSpeedInstall" to "true",
                "supportCloudProfile" to "true", "supportCloudVerify" to "true",
                "isLightToFull" to "false", "useCache" to "false", "previousFromRef" to "detailInstallBtn",
            )
            DownloadScene.UPDATE -> mapOf(
                "ad" to "0", "appId" to appId.toString(), "autoUpdateEnabled" to "false",
                "bundleType" to "main", "downloadGrantType" to "0", "kcgsdk" to "false",
                "lastUseTime" to "0", "oldApkHash" to "0",
                "pName" to update.packageName, "pageRef" to "com.miui.home",
                "ref" to "upgrade", "refPosition" to "0", "sourcePackage" to "com.miui.home",
                "supportCloudProfile" to "true", "supportCloudVerify" to "true",
                "supportCompressType" to "1", "supportModifyUrl" to "true", "supportSdm" to "true",
                "supportSpeedInstall" to "true", "taskStartTime" to now.toString(),
                "useCache" to "false", "versionCode" to installed.versionCode.toString(),
                "versionName" to installed.versionName,
                "card_position" to "0", "item_position" to "0",
                "pre_rerank_card_position" to "0", "pre_rerank_item_position" to "0",
                "session_id" to "$instanceId$now",
            )
        }
        params.putAll(sceneParams)
        if (targetVersionCode != null) params["targetVersionCode"] = targetVersionCode.toString()
        if (requestVersionCode != null) params["versionCode"] = requestVersionCode.toString()
        val url = XiaomiSigner.signedUrl("$MARKET_BASE/download/$appId?${XiaomiSigner.query(params)}")
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body.string()
            if (!response.isSuccessful) {
                throw IllegalStateException("小米下载解析异常 HTTP ${response.code}")
            }
            return json.parseToJsonElement(text) as? JsonObject
                ?: throw IllegalStateException("小米下载响应格式异常")
        }
    }

    internal fun parseUpdateInfoResponse(
        bodyText: String,
        localByPackage: Map<String, StorePackage>,
        onlyNewer: Boolean,
    ): List<StoreUpdate> {
        val root = runCatching { json.parseToJsonElement(bodyText) as? JsonObject }.getOrNull()
            ?: return emptyList()
        val listApp = root["listApp"] as? JsonArray ?: return emptyList()
        val out = mutableListOf<StoreUpdate>()
        for (element in listApp) {
            val item = element as? JsonObject ?: continue
            val pkg = item.str("packageName")
            if (pkg.isBlank()) continue
            val local = localByPackage[pkg] ?: continue
            val variant = downloadableVariant(item, local.versionCode)
            val remoteVersionCode = variant?.long("versionCode")?.takeIf { it > 0L } ?: item.long("versionCode")
            if (remoteVersionCode <= 0L) continue
            if (onlyNewer && remoteVersionCode <= local.versionCode) continue
            if (downloadBlockReason(item).isNotBlank() || (variant != null && downloadBlockReason(variant).isNotBlank())) {
                continue
            }
            val appId = item.long("appId").takeIf { it > 0L } ?: item.long("id")
            val displayName = variant?.str("displayName").orEmpty().ifBlank { item.str("displayName").ifBlank { pkg } }
            val versionName = variant?.str("versionName").orEmpty().ifBlank { item.str("versionName") }
            val iconPath = variant?.str("icon").orEmpty().ifBlank { item.str("icon") }
            val sizeBytes = variant?.long("apkSize")?.takeIf { it > 0L }
                ?: item.long("apkSizeV2").takeIf { it > 0L }
                ?: item.long("apkSize")
            out += StoreUpdate(
                packageName = pkg,
                displayName = displayName,
                versionName = versionName,
                versionCode = remoteVersionCode,
                sizeBytes = sizeBytes,
                changeLog = item.str("changeLog"),
                iconUrl = imageUrl(iconPath, "l144q80"),
                source = StoreSource.XIAOMI,
                appId = appId,
            )
        }
        return out.groupBy { it.packageName }.values.mapNotNull { candidates ->
            candidates.maxByOrNull { it.versionCode }
        }
    }

    internal fun parseDownloadMetaResponse(
        root: JsonObject,
        expectedVersionCode: Long,
        strictTargetVersion: Boolean,
        downloadHeaders: Map<String, String>,
    ): StoreDownload {
        val responseVersionCode = root.long("versionCode").takeIf { it > 0L } ?: expectedVersionCode
        val responseVersionName = root.str("versionName")
        if (strictTargetVersion && expectedVersionCode > 0L && responseVersionCode > 0L && responseVersionCode != expectedVersionCode) {
            throw IllegalStateException("小米暂未开放该版本安装包: $responseVersionName($responseVersionCode)")
        }
        val apks = root["apks"] as? JsonArray ?: JsonArray(emptyList())
        if (apks.isEmpty()) {
            val reason = root.str("unfitnessDesc")
                .ifBlank { root.str("errorDesc") }
                .ifBlank { root.str("message") }
            throw IllegalStateException(if (reason.isBlank()) "无法获取安装包信息" else reason)
        }
        if (apks.size > 1) {
            throw IllegalStateException("小米应用商店返回拆分包（Split APK），暂不支持直接安装")
        }
        val apkObj = apks[0] as? JsonObject ?: throw IllegalStateException("小米安装包字段异常")
        val path = apkObj.str("url")
        if (path.isBlank()) throw IllegalStateException("小米未返回有效下载地址")
        val hosts = root["hosts"] as? JsonArray
        val host = (hosts?.firstOrNull() as? JsonPrimitive)?.contentOrNull.orEmpty()
            .ifBlank { root.str("host").ifBlank { DEFAULT_CDN_HOST } }
        val fullUrl = XiaomiSigner.resolvedUrl(host, path)
        val sizeBytes = apkObj.long("size").takeIf { it > 0L }
            ?: root.long("apkSizeV2").takeIf { it > 0L }
            ?: root.long("apkSize")
        return StoreDownload(
            url = fullUrl,
            headers = downloadHeaders,
            expectedDigest = apkObj.str("hash").lowercase(),
            sizeBytes = sizeBytes,
        )
    }

    internal fun commonParams(): Map<String, String> = mapOf(
        "activedTimeInterval" to "1",
        "co" to "CN",
        "cpuArchitecture" to primaryDeviceAbi(supportedAbis()),
        "device" to "popsicle",
        "deviceType" to "0",
        "installDay" to "1",
        "instance_id" to instanceId,
        "la" to "zh",
        "launchDay" to "1",
        "lo" to "CN",
        "marketVersion" to MARKET_VERSION,
        "miuiBigVersionCode" to "816",
        "miuiBigVersionName" to "V816",
        "model" to MODEL,
        "network" to "unknown",
        "newUser" to "false",
        "os" to "OS3.0.315.0.WPBCNXM",
        "osV2" to "OS3.0.315.0.WPBCNXM",
        "osBigVersionCode" to "3",
        "osBigVersionName" to "OS3.0",
        "androidVersion" to ANDROID_VERSION,
        "pageConfigVersion" to "18432101",
        "resolution" to "1200*2608",
        "densityDpi" to "480",
        "densityScaleFactor" to "3.0",
        "hybridFrameworkVersion" to "13170201",
        "supportedIslandVersion" to "3",
        "hasGMSCore" to "true",
        "ro" to "unknown",
        "sdk" to SDK_INT,
        "webResVersion" to "3193",
        "oaId" to oaId,
        "ARCoreApkVersion" to "-1",
        "childMode" to "0",
        "clientConfigVersion" to "447",
        "clientFlag" to "2",
        "debugMode" to "false",
        "downloadRestriction" to "1",
        "downloadRestrictionMode" to "0",
        "isMiuiLite" to "false",
        "isSupportIsland" to "true",
        "isSupportMessageBox" to "true",
        "isSupportQuickGameInstall" to "true",
        "isSupportUninstall" to "true",
        "isTangoEnabled" to "true",
        "minorsMode" to "false",
        "needBlockWelfare" to "true",
        "privacyCompliance" to "true",
        "rankTypeV2" to "true",
        "rustRuntimeVersion" to "1.6.0",
        "supportAgent" to "true",
        "supportBundle" to "1",
        "supportDownloaderUpdate" to "1",
        "supportOperateIcon" to "true",
        "supportPatchVer" to "0,1,2,3",
        "supportSmallApk" to "true",
        "useExpId" to DEFAULT_USE_EXP_ID,
    )

    private fun downloadableVariant(o: JsonObject, installedVersionCode: Long): JsonObject? {
        val fitnessApks = o["fitnessApks"] as? JsonObject ?: return null
        val variants = fitnessApks["apks"] as? JsonArray ?: return null
        val candidates = mutableListOf<JsonObject>()
        for (el in variants) {
            val variant = el as? JsonObject ?: continue
            val versionCode = variant.long("versionCode")
            if (variant.bool("downloadDisable") || versionCode <= 0L) continue
            candidates += variant
        }
        if (installedVersionCode > 0L) {
            candidates.filter { it.supportsInstalledVersion(installedVersionCode) }
                .maxByOrNull { it.long("versionCode") }
                ?.let { return it }
        }
        return candidates.filter { variant ->
            val min = variant.long("minAppVersion", Long.MIN_VALUE)
            val max = variant.long("maxAppVersion", Long.MAX_VALUE)
            min <= 0L && max >= Int.MAX_VALUE.toLong()
        }.maxByOrNull { it.long("versionCode") }
            ?: candidates.maxByOrNull { it.long("versionCode") }
    }

    private fun JsonObject.supportsInstalledVersion(installedVersionCode: Long): Boolean {
        val min = long("minAppVersion", Long.MIN_VALUE).let { if (it > 0L) it else Long.MIN_VALUE }
        val max = long("maxAppVersion", Long.MAX_VALUE).let { if (it > 0L) it else Long.MAX_VALUE }
        return installedVersionCode in min..max
    }

    private fun downloadBlockReason(value: JsonObject): String {
        val incompatible = value.int("fitness") != 0 || value.int("unfitnessType") > 0
        val disabled = value.bool("downloadDisable")
        if (!incompatible && !disabled) return ""
        val rawReason = value.str("unfitnessDesc")
            .ifBlank { value.str("downloadDisableDesc") }
            .ifBlank { value.str("errorDesc") }
        if (rawReason.isNotBlank()) return rawReason
        return if (incompatible) "当前设备不兼容" else "当前应用暂不可下载"
    }

    private fun shouldRetryWithPreviousInstalledVersion(
        jsonObj: JsonObject,
        targetVersionCode: Long?,
        requestVersionCode: Long?,
    ): Boolean {
        val target = targetVersionCode ?: return false
        val requestVersion = requestVersionCode ?: return false
        if (requestVersion <= 1L) return false
        val apks = jsonObj["apks"] as? JsonArray ?: return false
        if (apks.isEmpty()) return false
        val responseVersionCode = jsonObj.long("versionCode")
        return responseVersionCode in 1 until target
    }

    private fun previousVersionCode(versionCode: Long?): Long? =
        versionCode?.minus(1)?.takeIf { it > 0L }

    private fun initialDownloadRequestVersionCode(installedVersionCode: Long?, targetVersionCode: Long?): Long? =
        if (installedVersionCode != null && targetVersionCode != null && installedVersionCode >= targetVersionCode) {
            previousVersionCode(installedVersionCode) ?: installedVersionCode
        } else {
            installedVersionCode
        }

    private fun isAlreadyAtDownloadTarget(jsonObj: JsonObject): Boolean {
        val apks = jsonObj["apks"] as? JsonArray
        return (apks == null || apks.isEmpty()) &&
            jsonObj.int("unfitnessType") == 1 &&
            jsonObj.str("unfitnessDesc").contains("下载版本")
    }

    private fun imageUrl(path: String, spec: String): String {
        if (path.isBlank()) return ""
        if (path.startsWith("http")) return path
        if (path.startsWith("webp/") || path.startsWith("png/")) return THUMB_BASE + path
        return "${THUMB_BASE}webp/$spec/$path"
    }

    private enum class DownloadScene {
        DETAIL,
        UPDATE,
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.long(key: String, default: Long = 0L): Long =
        (this[key] as? JsonPrimitive)?.longOrNull
            ?: (this[key] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
            ?: default

    private fun JsonObject.int(key: String, default: Int = 0): Int =
        (this[key] as? JsonPrimitive)?.intOrNull
            ?: (this[key] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
            ?: default

    private fun JsonObject.bool(key: String, default: Boolean = false): Boolean =
        (this[key] as? JsonPrimitive)?.booleanOrNull ?: default

    private companion object {
        const val MARKET_BASE = "https://app.market.xiaomi.com/apm"
        const val UPDATE_URL = "https://updateinfo.market.xiaomi.com/apm/updateinfo/v2?lo=CN"
        const val THUMB_BASE = "https://sf0.market.xiaomi.com/thumbnail/"
        const val DEFAULT_CDN_HOST = "https://fgb0.market.xiaomi.com/download/"
        const val MODEL = "2509FPN0BC"
        const val BUILD_ID = "BP2A.250605.031.A3"
        const val ANDROID_VERSION = "16"
        const val SDK_INT = "36"
        const val MARKET_VERSION = "40007460"
        const val MAX_BATCH_SIZE = 150
        const val DEFAULT_USE_EXP_ID =
            "2023001,2311551,2398789,2398846,2346056,2075312,2362289,2378691,2403435,2263575,2404589,2333160,2286434,1411227,1978999,2368587,2362073,2059056"
        val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()

        fun randomHex(len: Int): String =
            UUID.randomUUID().toString().replace("-", "").take(len)
    }
}
