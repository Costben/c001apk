package app.awavenue.c001apk.data.stores

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.security.MessageDigest
import kotlin.random.Random

/**
 * Wandoujia M90 transport cipher and combine/direct signers ported from
 * `HSSkyBoy/AppMarket` (Apache-2.0) `WandoujiaM90.kt` and `WandoujiaSigner.kt`.
 */
internal object WandoujiaM90 {
    const val CALLER = "secret.wdj.client"
    private const val SALT = "LVJd97AbRtikeYRRhi3ocdwSD"
    private val REQUEST_KEY = "d861a5214f1849a1".encodeToByteArray()
    private val RESPONSE_KEY = "c84b3226ce0673d4".encodeToByteArray()

    fun encodeRequest(data: ByteArray, seed: Int = Random.nextInt()): ByteArray =
        encode(type = 31, data = data, key = REQUEST_KEY, seed = seed)

    fun decodeResponse(data: ByteArray): ByteArray =
        decode(data = data, key = RESPONSE_KEY)

    fun encode(type: Int, data: ByteArray, key: ByteArray, seed: Int): ByteArray {
        require(key.size == 16)
        val state = IntArray(8) { key[it].toInt() and 0xff }
        val increment = IntArray(8) { key[it + 8].toInt() and 0xff }
        val random = intArrayOf(
            (seed ushr 24) and 0xff,
            (seed ushr 16) and 0xff,
            (seed ushr 8) and 0xff,
            seed and 0xff,
            ((seed ushr 24) and 0xff) + 87 and 0xff,
            ((seed ushr 16) and 0xff) + 29 and 0xff,
            ((seed ushr 8) and 0xff) + 171 and 0xff,
            (seed and 0xff) + 148 and 0xff,
        )
        val output = ByteArray(data.size + 10)
        output[0] = 'm'.code.toByte()
        output[1] = '9'.code.toByte()
        output[2] = '0'.code.toByte()
        output[3] = type.toByte()
        for (index in 0 until 4) output[index + 4] = random[index].toByte()
        var checksum = 0
        data.forEachIndexed { index, byte ->
            val position = index % 8
            if (position == 0) advanceState(state, increment, random)
            val plain = byte.toInt() and 0xff
            output[index + 8] = (plain xor state[position]).toByte()
            checksum = checksum xor plain
        }
        output[data.size + 8] = (checksum xor state[0]).toByte()
        output[data.size + 9] = (checksum xor state[1]).toByte()
        return output
    }

    fun decode(data: ByteArray, key: ByteArray): ByteArray {
        if (data.size < 10 || data[0] != 'm'.code.toByte() || data[1] != '9'.code.toByte() ||
            data[2] != '0'.code.toByte()
        ) {
            throw IllegalStateException("豌豆荚更新接口返回了未知的加密格式")
        }
        require(key.size == 16)
        val state = IntArray(8) { key[it].toInt() and 0xff }
        val increment = IntArray(8) { key[it + 8].toInt() and 0xff }
        val random = intArrayOf(
            data[4].toInt() and 0xff,
            data[5].toInt() and 0xff,
            data[6].toInt() and 0xff,
            data[7].toInt() and 0xff,
            ((data[4].toInt() and 0xff) + 87) and 0xff,
            ((data[5].toInt() and 0xff) + 29) and 0xff,
            ((data[6].toInt() and 0xff) + 171) and 0xff,
            ((data[7].toInt() and 0xff) + 148) and 0xff,
        )
        val output = ByteArray(data.size - 10)
        var checksum = 0
        output.indices.forEach { index ->
            val position = index % 8
            if (position == 0) advanceState(state, increment, random)
            val plain = (data[index + 8].toInt() and 0xff) xor state[position]
            output[index] = plain.toByte()
            checksum = checksum xor plain
        }
        val expected0 = (checksum xor state[0]) and 0xff
        val expected1 = (checksum xor state[1]) and 0xff
        if ((data[data.lastIndex - 1].toInt() and 0xff) != expected0 ||
            (data[data.lastIndex].toInt() and 0xff) != expected1
        ) {
            throw IllegalStateException("豌豆荚更新响应校验失败")
        }
        return output
    }

    fun combineSign(requestId: Long, data: JsonArray): String {
        val canonical = requestId.toString() + CALLER + data.toString().replace("\\", "")
        return saltedMd5(canonical)
    }

    fun directSign(data: JsonObject): String {
        val canonical = buildString {
            append(CALLER)
            data.entries.sortedBy { it.key }.forEach { (key, value) ->
                append(key)
                append('=')
                append(signValue(value))
            }
        }
        return saltedMd5(canonical)
    }

    private fun signValue(value: JsonElement): String = when (value) {
        JsonNull -> "null"
        is JsonPrimitive -> value.contentOrNull ?: value.toString()
        is JsonArray -> value.joinToString(",") { signValue(it) }
        is JsonObject -> value.toString()
    }

    private fun saltedMd5(value: String): String =
        MessageDigest.getInstance("MD5")
            .digest((value + SALT).encodeToByteArray())
            .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }

    private fun advanceState(state: IntArray, increment: IntArray, random: IntArray) {
        for (index in 0 until 8) {
            state[index] = (state[index] + increment[index] + random[index]) and 0xff
        }
    }
}
