package app.awavenue.c001apk.data.stores

import android.os.Build
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal val StoreJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

internal object StoreCrypto {
    fun md5(bytes: ByteArray): ByteArray = MessageDigest.getInstance("MD5").digest(bytes)

    fun sha1(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-1").digest(bytes)

    fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

    fun sha256Hex(value: String): String = sha256(value.encodeToByteArray()).toHex()

    fun md5Hex(value: String): String = md5(value.encodeToByteArray()).toHex()

    fun hmacSha256(key: ByteArray, message: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(message)
    }

    fun gzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(bytes.size)
        GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    fun gunzip(bytes: ByteArray): ByteArray {
        if (bytes.size < 2 || bytes[0] != 0x1f.toByte() || bytes[1] != 0x8b.toByte()) return bytes
        return GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
    }

    fun urlEncodeParameters(params: Map<String, String>): String =
        params.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }

    fun String.isHexSha256(): Boolean =
        length == 64 && all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }

    fun String.isHexMd5(): Boolean =
        length == 32 && all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }

    fun String.upgradeHttps(): String = when {
        startsWith("https://", ignoreCase = true) -> this
        startsWith("http://", ignoreCase = true) -> "https://${substring(7)}"
        startsWith("//") -> "https:$this"
        else -> this
    }
}

internal fun ByteArray.toHex(): String = joinToString("") { byte ->
    (byte.toInt() and 0xff).toString(16).padStart(2, '0')
}

internal fun JsonElement?.prim(key: String): JsonPrimitive? =
    (this as? JsonObject)?.get(key) as? JsonPrimitive

internal fun JsonElement?.str(key: String, default: String = ""): String =
    prim(key)?.contentOrNull ?: default

internal fun JsonElement?.long(key: String, default: Long = 0L): Long =
    prim(key)?.let { it.longOrNull ?: it.contentOrNull?.toLongOrNull() } ?: default

internal fun JsonElement?.int(key: String, default: Int = 0): Int =
    prim(key)?.let { it.intOrNull ?: it.contentOrNull?.toIntOrNull() } ?: default

internal fun JsonElement?.double(key: String, default: Double = 0.0): Double =
    prim(key)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() } ?: default

internal fun JsonElement?.bool(key: String, default: Boolean = false): Boolean =
    prim(key)?.let {
        it.booleanOrNull ?: when (it.contentOrNull?.trim()?.lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> null
        }
    } ?: default

internal fun JsonElement?.obj(key: String): JsonObject? =
    (this as? JsonObject)?.get(key) as? JsonObject

internal fun JsonElement?.arr(key: String): JsonArray? =
    (this as? JsonObject)?.get(key) as? JsonArray

internal fun JsonArray?.objAt(index: Int): JsonObject? =
    this?.getOrNull(index) as? JsonObject

internal fun JsonArray?.strAt(index: Int): String =
    (this?.getOrNull(index) as? JsonPrimitive)?.contentOrNull.orEmpty()

internal fun JsonArray?.strings(): List<String> =
    this?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }?.filter { it.isNotBlank() }.orEmpty()

internal fun OkHttpClient.executeText(request: Request): Pair<Int, String> =
    newCall(request).execute().use { response ->
        response.code to response.body.string()
    }

internal fun OkHttpClient.executeBytes(request: Request): Pair<Int, ByteArray> =
    newCall(request).execute().use { response ->
        response.code to response.body.bytes()
    }

internal fun deviceSupportedAbis(): List<String> =
    Build.SUPPORTED_ABIS?.toList()?.filter { it.isNotBlank() }.orEmpty().ifEmpty { listOf("arm64-v8a") }

internal fun primaryDeviceAbi(abis: List<String> = deviceSupportedAbis()): String =
    abis.firstOrNull { it.isNotBlank() } ?: "arm64-v8a"

internal fun is64BitAbiList(abis: List<String> = deviceSupportedAbis()): Boolean =
    abis.any { it == "arm64-v8a" || it == "x86_64" }
