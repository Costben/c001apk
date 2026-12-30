package app.awavenue.c001apk.data.stores

import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.Reader
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

internal data class FDroidLocalizedText(
    val locale: String,
    val name: String,
    val summary: String,
    val whatsNew: String,
    val icon: String,
)

internal data class FDroidPackageVersion(
    val versionName: String,
    val versionCode: Long,
    val apkName: String,
    val apkSize: Long,
    val apkHash: String = "",
    val signer: String = "",
    val added: Long = 0L,
    val nativeCode: List<String> = emptyList(),
    val minSdkVersion: Int = 0,
    val maxSdkVersion: Int = 0,
) {
    fun isCompatibleWith(supportedAbis: List<String>, sdkInt: Int = 0): Boolean {
        if (sdkInt > 0) {
            if (minSdkVersion > 0 && sdkInt < minSdkVersion) return false
            if (maxSdkVersion > 0 && sdkInt > maxSdkVersion) return false
        }
        if (nativeCode.isEmpty() || supportedAbis.isEmpty()) return true
        return nativeCode.any { abi -> abi in supportedAbis }
    }
}

internal data class FDroidIndexApp(
    val packageName: String,
    val icon: String,
    val versionName: String,
    val versionCode: Long,
    val apkName: String,
    val apkSize: Long,
    val lastUpdated: Long,
    val zh: FDroidLocalizedText?,
    val en: FDroidLocalizedText?,
    val apkHash: String = "",
    val signer: String = "",
    val versions: List<FDroidPackageVersion> = emptyList(),
    val suggestedVersionCode: Long = 0L,
) {
    private fun text(pick: (FDroidLocalizedText) -> String): String =
        zh?.let(pick)?.takeIf { it.isNotBlank() } ?: en?.let(pick).orEmpty()

    val displayName: String get() = text { it.name }.ifBlank { packageName }
    val summary: String get() = text { it.summary }
    val whatsNew: String get() = text { it.whatsNew }

    private fun effectiveVersions(): List<FDroidPackageVersion> = versions.ifEmpty {
        if (apkName.isNotBlank() && versionCode > 0L) {
            listOf(
                FDroidPackageVersion(
                    versionName = versionName,
                    versionCode = versionCode,
                    apkName = apkName,
                    apkSize = apkSize,
                    apkHash = apkHash,
                    signer = signer,
                    added = lastUpdated,
                ),
            )
        } else {
            emptyList()
        }
    }

    /**
     * Picks the best compatible package for [supportedAbis] and [sdkInt], respecting
     * [suggestedVersionCode] as an upper bound when present so incompatible ABIs
     * (e.g. `x86_64` with a higher versionCode than `arm64-v8a`) and pre-releases are skipped.
     */
    fun pickBestVersion(supportedAbis: List<String>, sdkInt: Int = 0): FDroidPackageVersion? {
        val candidates = effectiveVersions()
            .filter { it.apkName.isNotBlank() && it.versionCode > 0L }
            .filter { it.isCompatibleWith(supportedAbis, sdkInt) }
            .let { compatible ->
                if (suggestedVersionCode > 0L) {
                    compatible.filter { it.versionCode <= suggestedVersionCode }
                } else {
                    compatible
                }
            }
        if (candidates.isEmpty()) return null
        val top = candidates.maxByOrNull { it.versionCode } ?: return null
        if (supportedAbis.isEmpty() || top.versionName.isBlank()) return top
        return candidates
            .filter { it.versionName == top.versionName }
            .minWithOrNull(
                compareBy<FDroidPackageVersion> { abiRank(it.nativeCode, supportedAbis) }
                    .thenByDescending { it.versionCode },
            )
            ?: top
    }

    /**
     * Picks the best compatible version per `versionName` for history display so multi-ABI
     * releases do not appear as duplicate entries or expose incompatible architectures.
     */
    fun compatibleHistoryVersions(supportedAbis: List<String>, sdkInt: Int = 0): List<FDroidPackageVersion> {
        val compatible = effectiveVersions()
            .filter { it.apkName.isNotBlank() && it.versionCode > 0L }
            .filter { it.isCompatibleWith(supportedAbis, sdkInt) }
        if (compatible.isEmpty()) return emptyList()
        if (supportedAbis.isEmpty()) return compatible.sortedByDescending { it.versionCode }
        val grouped = LinkedHashMap<String, MutableList<FDroidPackageVersion>>()
        compatible.forEach { v ->
            val key = v.versionName.takeIf { it.isNotBlank() }?.let { "vn:$it" } ?: "vc:${v.versionCode}"
            grouped.getOrPut(key) { mutableListOf() }.add(v)
        }
        return grouped.values
            .map { group ->
                group.minWith(
                    compareBy<FDroidPackageVersion> { abiRank(it.nativeCode, supportedAbis) }
                        .thenByDescending { it.versionCode },
                )
            }
            .sortedByDescending { it.versionCode }
    }

    private companion object {
        /**
         * Primary device ABI = 0, universal (empty `nativecode`) = 1, secondary device ABIs = 2, 4, ...
         * so a universal APK ranks between primary 64-bit ABI and 32-bit fallback ABI.
         */
        fun abiRank(nativeCode: List<String>, supportedAbis: List<String>): Int {
            if (nativeCode.isEmpty()) return 1
            val bestIndex = nativeCode
                .mapNotNull { abi -> supportedAbis.indexOf(abi).takeIf { it >= 0 } }
                .minOrNull()
                ?: return Int.MAX_VALUE
            return bestIndex * 2
        }
    }
}

internal class FDroidIndex(
    val apps: List<FDroidIndexApp>,
    val activeBaseUrl: String,
) {
    private val byPackage: Map<String, FDroidIndexApp> = apps.associateBy { it.packageName }

    fun find(packageName: String): FDroidIndexApp? = byPackage[packageName]
}

/**
 * Streaming parser for F-Droid `index-v1.json` ported from `HSSkyBoy/AppMarket` (Apache-2.0)
 * `FDroidIndexParser.kt`, extracting only installed-app update, icon, changelog and verification metadata.
 */
internal object FDroidIndexParser {
    private const val ZH_LOCALE = "zh-CN"
    private val EN_LOCALES = listOf("en-US", "en")
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(reader: Reader, baseUrl: String): FDroidIndex {
        val scanner = JsonStreamScanner(reader)
        val apps = LinkedHashMap<String, AppDraft>()

        scanner.expect('{')
        while (true) {
            val next = scanner.skipWs()
            if (next == -1 || next == '}'.code) break
            if (next == ','.code) {
                scanner.next()
                continue
            }
            when (scanner.readKey()) {
                "apps" -> scanner.forEachArrayElement { raw ->
                    val draft = draftOf(json.parseToJsonElement(raw) as JsonObject) ?: return@forEachArrayElement
                    apps[draft.packageName] = draft
                }
                "packages" -> scanner.forEachObjectEntry { pkg, raw ->
                    val draft = apps[pkg] ?: return@forEachObjectEntry
                    applyVersion(draft, json.parseToJsonElement(raw) as? JsonArray)
                }
                else -> scanner.skipValue()
            }
        }
        return FDroidIndex(apps.values.map { it.toApp() }, baseUrl)
    }

    fun encode(app: FDroidIndexApp): String = buildJsonObject {
        put("p", app.packageName)
        put("i", app.icon)
        put("vn", app.versionName)
        put("vc", app.versionCode)
        put("a", app.apkName)
        put("s", app.apkSize)
        put("t", app.lastUpdated)
        put("h", app.apkHash)
        put("sg", app.signer)
        if (app.suggestedVersionCode > 0L) put("svc", app.suggestedVersionCode)
        if (app.versions.isNotEmpty()) {
            put(
                "vs",
                buildJsonArray {
                    app.versions.forEach { v -> add(encodeVersion(v)) }
                },
            )
        }
        app.zh?.let { put("zh", encodeText(it)) }
        app.en?.let { put("en", encodeText(it)) }
    }.toString()

    fun decode(line: String): FDroidIndexApp {
        val o = json.parseToJsonElement(line) as JsonObject
        val pkgName = o.str("p")
        val vn = o.str("vn")
        val vc = o.long("vc")
        val apkName = o.str("a")
        val apkSize = o.long("s")
        val lastUpdated = o.long("t")
        val apkHash = o.str("h")
        val signer = o.str("sg")
        val suggestedVersionCode = o.long("svc")
        val decodedVersions = (o["vs"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.let(::decodeVersion) }
            .orEmpty()
            .ifEmpty {
                if (apkName.isNotBlank() && vc > 0L) {
                    listOf(
                        FDroidPackageVersion(
                            versionName = vn,
                            versionCode = vc,
                            apkName = apkName,
                            apkSize = apkSize,
                            apkHash = apkHash,
                            signer = signer,
                            added = lastUpdated,
                        ),
                    )
                } else {
                    emptyList()
                }
            }
        return FDroidIndexApp(
            packageName = pkgName,
            icon = o.str("i"),
            versionName = vn,
            versionCode = vc,
            apkName = apkName,
            apkSize = apkSize,
            lastUpdated = lastUpdated,
            apkHash = apkHash,
            signer = signer,
            versions = decodedVersions,
            suggestedVersionCode = suggestedVersionCode,
            zh = (o["zh"] as? JsonObject)?.let(::decodeText),
            en = (o["en"] as? JsonObject)?.let(::decodeText),
        )
    }

    private fun encodeVersion(v: FDroidPackageVersion) = buildJsonObject {
        put("vn", v.versionName)
        put("vc", v.versionCode)
        put("a", v.apkName)
        put("s", v.apkSize)
        if (v.apkHash.isNotEmpty()) put("h", v.apkHash)
        if (v.signer.isNotEmpty()) put("sg", v.signer)
        if (v.added > 0L) put("t", v.added)
        if (v.nativeCode.isNotEmpty()) {
            put(
                "nc",
                buildJsonArray {
                    v.nativeCode.forEach { abi -> add(JsonPrimitive(abi)) }
                },
            )
        }
        if (v.minSdkVersion > 0) put("min", v.minSdkVersion)
        if (v.maxSdkVersion > 0) put("max", v.maxSdkVersion)
    }

    private fun decodeVersion(o: JsonObject): FDroidPackageVersion? {
        val apkName = o.str("a")
        val vc = o.long("vc")
        if (apkName.isBlank() || vc <= 0L) return null
        return FDroidPackageVersion(
            versionName = o.str("vn"),
            versionCode = vc,
            apkName = apkName,
            apkSize = o.long("s"),
            apkHash = o.str("h"),
            signer = o.str("sg"),
            added = o.long("t"),
            nativeCode = o.arr("nc").strings(),
            minSdkVersion = o.int("min"),
            maxSdkVersion = o.int("max"),
        )
    }

    private fun encodeText(t: FDroidLocalizedText) = buildJsonObject {
        put("l", t.locale)
        put("n", t.name)
        put("s", t.summary)
        put("w", t.whatsNew)
        put("i", t.icon)
    }

    private fun decodeText(o: JsonObject) = FDroidLocalizedText(
        locale = o.str("l"),
        name = o.str("n"),
        summary = o.str("s"),
        whatsNew = o.str("w"),
        icon = o.str("i"),
    )

    private class AppDraft(
        val packageName: String,
        val icon: String,
        val lastUpdated: Long,
        val suggestedVersionCode: Long,
        val zh: FDroidLocalizedText?,
        val en: FDroidLocalizedText?,
    ) {
        var versionName: String = ""
        var versionCode: Long = 0L
        var apkName: String = ""
        var apkSize: Long = 0L
        var apkHash: String = ""
        var signer: String = ""
        var versions: List<FDroidPackageVersion> = emptyList()

        fun toApp() = FDroidIndexApp(
            apkHash = apkHash,
            signer = signer,
            packageName = packageName,
            icon = icon,
            versionName = versionName,
            versionCode = versionCode,
            apkName = apkName,
            apkSize = apkSize,
            lastUpdated = lastUpdated,
            zh = zh,
            en = en,
            versions = versions,
            suggestedVersionCode = suggestedVersionCode,
        )
    }

    private fun draftOf(app: JsonObject): AppDraft? {
        val pkg = app.str("packageName").ifBlank { return null }
        val localized = app["localized"] as? JsonObject
        val zh = localizedText(localized, listOf(ZH_LOCALE))
        val en = localizedText(localized, EN_LOCALES)
            ?: localized?.keys?.firstOrNull { it != ZH_LOCALE }?.let { localizedText(localized, listOf(it)) }
        return AppDraft(
            packageName = pkg,
            icon = app.str("icon"),
            lastUpdated = app.long("lastUpdated"),
            suggestedVersionCode = app.long("suggestedVersionCode"),
            zh = zh,
            en = en,
        )
    }

    private fun localizedText(localized: JsonObject?, locales: List<String>): FDroidLocalizedText? {
        localized ?: return null
        for (locale in locales) {
            val o = localized[locale] as? JsonObject ?: continue
            return FDroidLocalizedText(
                locale = locale,
                name = o.str("name"),
                summary = o.str("summary"),
                whatsNew = o.str("whatsNew"),
                icon = o.str("icon"),
            )
        }
        return null
    }

    private fun applyVersion(draft: AppDraft, versions: JsonArray?) {
        val list = versions?.mapNotNull { it as? JsonObject }.orEmpty()
        val parsedVersions = list.mapNotNull { v ->
            val apkName = v.str("apkName")
            val vc = v.long("versionCode")
            if (apkName.isBlank() || vc <= 0L) return@mapNotNull null
            val hash = if (v.str("hashType").equals("sha256", ignoreCase = true)) {
                v.str("hash").lowercase()
            } else {
                ""
            }
            FDroidPackageVersion(
                versionName = v.str("versionName"),
                versionCode = vc,
                apkName = apkName,
                apkSize = v.long("size"),
                apkHash = hash,
                signer = v.str("signer").lowercase(),
                added = v.long("added"),
                nativeCode = v.arr("nativecode").strings(),
                minSdkVersion = v.int("minSdkVersion"),
                maxSdkVersion = v.int("maxSdkVersion"),
            )
        }
            .distinctBy { it.versionCode to it.apkName }
            .sortedByDescending { it.versionCode }
        draft.versions = parsedVersions

        val picked = list.firstOrNull { it.long("versionCode") == draft.suggestedVersionCode }
            ?: list.firstOrNull()
            ?: return
        draft.versionName = picked.str("versionName")
        draft.versionCode = picked.long("versionCode")
        draft.apkName = picked.str("apkName")
        draft.apkSize = picked.long("size")
        if (picked.str("hashType").equals("sha256", ignoreCase = true)) {
            draft.apkHash = picked.str("hash").lowercase()
        }
        draft.signer = picked.str("signer").lowercase()
    }
}

private class JsonStreamScanner(private val reader: Reader) {
    private var peeked = NONE

    fun peek(): Int {
        if (peeked == NONE) peeked = reader.read()
        return peeked
    }

    fun next(): Int = peek().also { peeked = NONE }

    fun skipWs(): Int {
        while (true) {
            val c = peek()
            if (c == -1 || !c.toChar().isWhitespace()) return c
            next()
        }
    }

    fun expect(ch: Char) {
        val c = skipWs()
        check(c == ch.code) { "Malformed index: expected '$ch' but found ${if (c == -1) "EOF" else "'${c.toChar()}'"}" }
        next()
    }

    fun readKey(): String {
        val raw = StringBuilder()
        readValue(raw)
        expect(':')
        return Json.parseToJsonElement(raw.toString()).jsonPrimitive.content
    }

    fun skipValue() = readValue(null)

    fun forEachArrayElement(block: (raw: String) -> Unit) {
        expect('[')
        while (true) {
            when (skipWs()) {
                -1 -> error("Malformed index: unterminated array")
                ']'.code -> { next(); return }
                ','.code -> next()
                else -> block(StringBuilder().also(::readValue).toString())
            }
        }
    }

    fun forEachObjectEntry(block: (key: String, raw: String) -> Unit) {
        expect('{')
        while (true) {
            when (skipWs()) {
                -1 -> error("Malformed index: unterminated object")
                '}'.code -> { next(); return }
                ','.code -> next()
                else -> {
                    val key = readKey()
                    block(key, StringBuilder().also(::readValue).toString())
                }
            }
        }
    }

    fun readValue(sink: StringBuilder?) {
        when (skipWs()) {
            '"'.code -> readString(sink)
            '{'.code, '['.code -> readContainer(sink)
            else -> readLiteral(sink)
        }
    }

    private fun readString(sink: StringBuilder?) {
        sink?.append(next().toChar())
        while (true) {
            val c = next()
            check(c != -1) { "Malformed index: unterminated string" }
            sink?.append(c.toChar())
            when (c) {
                '\\'.code -> {
                    val escaped = next()
                    check(escaped != -1) { "Malformed index: unterminated string" }
                    sink?.append(escaped.toChar())
                }
                '"'.code -> return
            }
        }
    }

    private fun readContainer(sink: StringBuilder?) {
        var depth = 0
        while (true) {
            val c = peek()
            check(c != -1) { "Malformed index: unterminated container" }
            if (c == '"'.code) {
                readString(sink)
                continue
            }
            next()
            sink?.append(c.toChar())
            if (c == '{'.code || c == '['.code) depth++
            else if (c == '}'.code || c == ']'.code) {
                depth--
                if (depth == 0) return
            }
        }
    }

    private fun readLiteral(sink: StringBuilder?) {
        while (true) {
            val c = peek()
            if (c == -1 || c == ','.code || c == '}'.code || c == ']'.code || c.toChar().isWhitespace()) return
            sink?.append(next().toChar())
        }
    }

    private companion object {
        const val NONE = -2
    }
}

internal data class FDroidRepoConfig(
    val source: StoreSource,
    val baseUrls: List<String>,
    val cacheSubdir: String,
)

/**
 * Shared client for F-Droid-compatible open-source repositories (`F-Droid` with domestic mirrors
 * and `IzzyOnDroid`). Downloads and caches the compressed repository index locally with 12-hour
 * `entry.json` timestamp revalidation.
 */
internal class FDroidRepoClient(
    private val config: FDroidRepoConfig,
    baseClient: OkHttpClient,
    cacheRoot: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val supportedAbis: () -> List<String> = { Build.SUPPORTED_ABIS?.toList().orEmpty() },
    private val sdkInt: () -> Int = { Build.VERSION.SDK_INT },
) : StoreClient {
    override val source: StoreSource = config.source

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    private val dir = File(cacheRoot, "store_indexes/${config.cacheSubdir}")
    private val cacheFile = File(dir, CACHE_FILE_NAME)
    private val metaFile = File(dir, META_FILE_NAME)
    private val mutex = Mutex()

    @Volatile
    private var memory: FDroidIndex? = null

    override suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate> {
        if (installed.isEmpty()) return emptyList()
        val index = loadIndex() ?: return emptyList()
        val abis = supportedAbis()
        val sdk = sdkInt()
        return installed.mapNotNull { local ->
            val remote = index.find(local.packageName) ?: return@mapNotNull null
            val picked = remote.pickBestVersion(abis, sdk) ?: return@mapNotNull null
            if (picked.versionCode <= local.versionCode) return@mapNotNull null
            if (picked.apkName.isBlank() || picked.signer.isBlank()) return@mapNotNull null
            remote.toStoreUpdate(picked, index.activeBaseUrl)
        }
    }

    override suspend fun lookupPackage(installed: StorePackage): StoreUpdate? {
        if (installed.packageName.isBlank()) return null
        val index = loadIndex() ?: return null
        val remote = index.find(installed.packageName) ?: return null
        val picked = remote.pickBestVersion(supportedAbis(), sdkInt()) ?: return null
        if (picked.apkName.isBlank()) return null
        return remote.toStoreUpdate(picked, index.activeBaseUrl)
    }

    override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload {
        val index = loadIndex() ?: throw IllegalStateException("${source.label} 索引加载失败")
        val entry = index.find(update.packageName)
            ?: throw IllegalStateException("${source.label} 未收录该应用的有效安装包")
        val abis = supportedAbis()
        val sdk = sdkInt()
        val requestedApkName = update.metadata["apkName"].orEmpty()
        val matchedVersion = entry.versions.firstOrNull { v ->
            requestedApkName.isNotBlank() && v.apkName == requestedApkName
        } ?: entry.versions.firstOrNull { v ->
            update.versionCode > 0L && v.versionCode == update.versionCode && v.isCompatibleWith(abis, sdk)
        } ?: entry.pickBestVersion(abis, sdk)
        val apkName = matchedVersion?.apkName?.ifBlank { entry.apkName }
            ?: requestedApkName.ifBlank { entry.apkName }
        if (apkName.isBlank()) {
            throw IllegalStateException("${source.label} 未收录该应用的有效安装包")
        }
        val expectedDigest = matchedVersion?.apkHash?.ifBlank { entry.apkHash }
            ?: update.metadata["sha256"].orEmpty().ifBlank { entry.apkHash }
        val sizeBytes = (matchedVersion?.apkSize ?: entry.apkSize).takeIf { it > 0L } ?: update.sizeBytes
        val url = "${index.activeBaseUrl}/$apkName"
        return StoreDownload(
            url = url,
            expectedDigest = expectedDigest,
            sizeBytes = sizeBytes,
        )
    }

    suspend fun lookupHistory(packageName: String): List<StoreHistoryVersion> {
        if (packageName.isBlank()) return emptyList()
        val index = loadIndex() ?: return emptyList()
        val entry = index.find(packageName) ?: return emptyList()
        val icon = iconUrl(entry, index.activeBaseUrl)
        val versions = entry.compatibleHistoryVersions(supportedAbis(), sdkInt())
        val latestCompatibleCode = entry.pickBestVersion(supportedAbis(), sdkInt())?.versionCode ?: entry.versionCode
        return versions.map { v ->
            StoreHistoryVersion(
                packageName = entry.packageName,
                displayName = entry.displayName,
                versionName = v.versionName,
                versionCode = v.versionCode,
                sizeBytes = v.apkSize,
                source = source,
                updatedAt = v.added.takeIf { it > 0L } ?: entry.lastUpdated,
                minSdkVersion = v.minSdkVersion,
                changeLog = if (v.versionCode == latestCompatibleCode) entry.whatsNew.ifBlank { entry.summary } else "",
                iconUrl = icon,
                downloadUrl = "${index.activeBaseUrl}/${v.apkName}",
                requiredSigners = listOfNotNull(v.signer.takeIf { it.isNotBlank() }),
                metadata = buildMap {
                    put("sha256", v.apkHash)
                    put("apkName", v.apkName)
                    if (v.nativeCode.isNotEmpty()) put("nativeCode", v.nativeCode.joinToString(","))
                },
            )
        }
    }

    private suspend fun loadIndex(): FDroidIndex? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val cached = memory ?: readCache()?.also { memory = it }
            if (cached != null && !needsRecheck()) return@withLock cached

            val (mirrorBase, remoteTimestamp) = resolveMirrorTimestamp() ?: return@withLock cached
            if (cached != null && remoteTimestamp == cachedTimestamp()) {
                val updated = FDroidIndex(cached.apps, mirrorBase).also { memory = it }
                writeMeta(remoteTimestamp, mirrorBase)
                return@withLock updated
            }

            try {
                downloadAndBuild(mirrorBase, remoteTimestamp).also { memory = it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                cached
            }
        }
    }

    private fun resolveMirrorTimestamp(): Pair<String, Long>? {
        for (baseUrl in config.baseUrls) {
            val ts = runCatching { fetchRemoteTimestamp(baseUrl) }.getOrNull()
            if (ts != null) return baseUrl to ts
        }
        return null
    }

    private fun fetchRemoteTimestamp(baseUrl: String): Long? {
        val req = Request.Builder().url("$baseUrl/entry.json").get().build()
        val (code, text) = client.executeText(req)
        if (code !in 200..299) return null
        return StoreJson.parseToJsonElement(text).jsonObject["timestamp"]?.jsonPrimitive?.longOrNull
    }

    private fun downloadAndBuild(baseUrl: String, timestamp: Long): FDroidIndex {
        dir.mkdirs()
        val jar = File(dir, "$INDEX_JAR_NAME.part")
        val tmpCache = File(dir, "$CACHE_FILE_NAME.part")
        try {
            val req = Request.Builder().url("$baseUrl/$INDEX_JAR_NAME").get().build()
            client.newCall(req).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code}" }
                FileOutputStream(jar).buffered().use { out ->
                    response.body.byteStream().copyTo(out)
                }
            }
            val index = ZipFile(jar).use { zip ->
                val entry = zip.getEntry(INDEX_JSON_ENTRY) ?: error("索引包缺少 $INDEX_JSON_ENTRY")
                zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { reader ->
                    FDroidIndexParser.parse(reader, baseUrl)
                }
            }
            tmpCache.bufferedWriter(Charsets.UTF_8).use { out ->
                index.apps.forEach { out.appendLine(FDroidIndexParser.encode(it)) }
            }
            check(tmpCache.renameTo(cacheFile) || (cacheFile.delete() && tmpCache.renameTo(cacheFile))) {
                "Failed to replace index cache"
            }
            File(dir, LEGACY_CACHE_FILE_NAME).delete()
            writeMeta(timestamp, baseUrl)
            return index
        } finally {
            jar.delete()
            tmpCache.delete()
        }
    }

    private fun needsRecheck(): Boolean {
        if (!metaFile.exists()) return true
        return clock() - metaFile.lastModified() >= RECHECK_INTERVAL_MILLIS
    }

    private fun cachedTimestamp(): Long = runCatching {
        metaFile.readText().lineSequence().firstOrNull()?.trim()?.toLong() ?: -1L
    }.getOrDefault(-1L)

    private fun cachedBaseUrl(): String = runCatching {
        metaFile.readText().lineSequence().drop(1).firstOrNull()?.trim().orEmpty()
    }.getOrDefault("").ifBlank { config.baseUrls.first() }

    private fun writeMeta(timestamp: Long, baseUrl: String) {
        dir.mkdirs()
        metaFile.writeText("$timestamp\n$baseUrl")
        metaFile.setLastModified(clock())
    }

    private fun readCache(): FDroidIndex? {
        if (!cacheFile.exists()) return null
        return runCatching {
            val apps = cacheFile.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.filter { it.isNotBlank() }.map(FDroidIndexParser::decode).toList()
            }
            FDroidIndex(apps, cachedBaseUrl()).takeIf { apps.isNotEmpty() }
        }.getOrNull()
    }

    private fun FDroidIndexApp.toStoreUpdate(version: FDroidPackageVersion, baseUrl: String): StoreUpdate = StoreUpdate(
        packageName = packageName,
        displayName = displayName,
        versionName = version.versionName,
        versionCode = version.versionCode,
        sizeBytes = version.apkSize,
        changeLog = whatsNew.ifBlank { summary },
        iconUrl = iconUrl(this, baseUrl),
        source = source,
        downloadUrl = "$baseUrl/${version.apkName}",
        requiredSigners = listOfNotNull(version.signer.takeIf { it.isNotBlank() }),
        metadata = buildMap {
            put("sha256", version.apkHash)
            put("apkName", version.apkName)
            if (version.nativeCode.isNotEmpty()) put("nativeCode", version.nativeCode.joinToString(","))
        },
    )

    private fun iconUrl(app: FDroidIndexApp, baseUrl: String): String {
        if (app.icon.isNotBlank()) return "$baseUrl/icons-640/${app.icon}"
        val text = listOfNotNull(app.zh, app.en).firstOrNull { it.icon.isNotBlank() } ?: return ""
        return "$baseUrl/${app.packageName}/${text.locale}/${text.icon}"
    }

    companion object {
        val FDROID_CONFIG = FDroidRepoConfig(
            source = StoreSource.FDROID,
            baseUrls = listOf(
                "https://mirror.nju.edu.cn/fdroid/repo",
                "https://mirrors.tuna.tsinghua.edu.cn/fdroid/repo",
                "https://f-droid.org/repo",
            ),
            cacheSubdir = "fdroid",
        )

        val IZZYONDROID_CONFIG = FDroidRepoConfig(
            source = StoreSource.IZZYONDROID,
            baseUrls = listOf("https://apt.izzysoft.de/fdroid/repo"),
            cacheSubdir = "izzyondroid",
        )

        private const val INDEX_JAR_NAME = "index-v1.jar"
        private const val INDEX_JSON_ENTRY = "index-v1.json"
        private const val LEGACY_CACHE_FILE_NAME = "index-v3.jsonl"
        private const val CACHE_FILE_NAME = "index-v4.jsonl"
        private const val META_FILE_NAME = "index.meta"
        private const val RECHECK_INTERVAL_MILLIS = 12L * 60 * 60 * 1000L
    }
}
