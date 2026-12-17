package app.awavenue.c001apk.mcp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.awavenue.c001apk.platform.McpForegroundService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Base64

internal fun generateMcpToken(random: SecureRandom = SecureRandom()): String {
    val bytes = ByteArray(32)
    random.nextBytes(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}

internal fun buildMcpClientConfigJson(url: String, token: String): String {
    val root = buildJsonObject {
        put(
            "mcpServers",
            buildJsonObject {
                put(
                    "c001apk",
                    buildJsonObject {
                        put("type", "http")
                        put("url", url)
                        put(
                            "headers",
                            buildJsonObject {
                                put("Authorization", "Bearer $token")
                            },
                        )
                    },
                )
            },
        )
    }
    return PRETTY_JSON.encodeToString(root)
}

private val PRETTY_JSON = Json { prettyPrint = true }
private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss")

/**
 * Owns the lifecycle, persisted settings, bearer token rotation, and call log of the local MCP service.
 */
class McpService(
    private val context: Context,
    private val reader: McpReader,
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("mcp", Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var server: McpServer? = null

    var running by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var port by mutableIntStateOf(prefs.getInt(KEY_PORT, DEFAULT_PORT).takeIf { it in 1024..65535 } ?: DEFAULT_PORT)
        private set
    var lan by mutableStateOf(prefs.getBoolean(KEY_LAN, false))
        private set
    var addresses by mutableStateOf<List<String>>(emptyList())
        private set
    var history by mutableStateOf<List<String>>(emptyList())
        private set

    val url: String
        get() = "http://127.0.0.1:$port/mcp"

    private var token: String
        get() = prefs.getString(KEY_TOKEN, null).orEmpty()
        set(value) {
            prefs.edit().putString(KEY_TOKEN, value).apply()
        }

    suspend fun restore() {
        if (prefs.getBoolean(KEY_ENABLED, false)) {
            enable(true)
        }
    }

    suspend fun enable(value: Boolean) {
        if (busy || running == value) return
        busy = true
        error = null
        var candidate: McpServer? = null
        try {
            if (value) {
                val activePort = port
                if (activePort !in 1024..65535) throw IOException("端口无效")
                if (token.length < 32) rotate()
                val activeToken = token
                candidate = McpServer(
                    reader = reader,
                    token = activeToken,
                    onCall = { name, ok ->
                        val time = LocalTime.now().format(TIME_FORMAT)
                        val entry = "$time   $name   ${if (ok) "成功" else "失败"}"
                        mainHandler.post {
                            history = (listOf(entry) + history).take(MAX_HISTORY)
                        }
                    },
                )
                val lanHosts = if (lan) {
                    withContext(Dispatchers.IO) { discoverPrivateIpv4Addresses() }
                } else {
                    emptyList()
                }
                withContext(Dispatchers.IO) {
                    candidate.start(activePort, lan = lan)
                }
                McpForegroundService.start(context)
                addresses = lanHosts
                server = candidate
                running = true
            } else {
                val active = server
                server = null
                running = false
                addresses = emptyList()
                withContext(Dispatchers.IO) { active?.stop() }
                McpForegroundService.stop(context)
            }
            prefs.edit().putBoolean(KEY_ENABLED, value).apply()
        } catch (e: CancellationException) {
            withContext(Dispatchers.IO) { candidate?.stop() }
            throw e
        } catch (e: Exception) {
            withContext(Dispatchers.IO) { candidate?.stop() }
            server = null
            running = false
            addresses = emptyList()
            prefs.edit().putBoolean(KEY_ENABLED, false).apply()
            runCatching { McpForegroundService.stop(context) }
            error = if (e is IOException) {
                "无法监听端口，请更换端口后重试"
            } else {
                "服务设置失败，请重新打开应用后重试"
            }
        } finally {
            busy = false
        }
    }

    fun configure(newPort: Int? = null, allowLan: Boolean? = null) {
        if (running || busy) return
        val editor = prefs.edit()
        if (newPort != null && newPort in 1024..65535) {
            port = newPort
            editor.putInt(KEY_PORT, newPort)
        }
        if (allowLan != null) {
            lan = allowLan
            editor.putBoolean(KEY_LAN, allowLan)
        }
        editor.apply()
        error = null
    }

    fun rotate() {
        val next = generateMcpToken()
        token = next
        server?.token = next
    }

    fun copy(tokenOnly: Boolean = false, host: String? = null): Boolean {
        if (!running) return false
        val activeToken = token
        if (activeToken.length < 32) return false
        val targetUrl = if (host == null) url else "http://$host:$port/mcp"
        val payload = if (tokenOnly) activeToken else buildMcpClientConfigJson(targetUrl, activeToken)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("c001apk_mcp", payload))
        return true
    }

    fun clearHistory() {
        history = emptyList()
    }

    private fun discoverPrivateIpv4Addresses(): List<String> = runCatching {
        buildList {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@buildList
            while (interfaces.hasMoreElements()) {
                val nic = interfaces.nextElement()
                val addrs = nic.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (privateAddress(ip) && ip !in this) add(ip)
                    }
                }
            }
        }
    }.getOrDefault(emptyList())

    private companion object {
        const val KEY_ENABLED = "mcpEnabled"
        const val KEY_PORT = "mcpPort"
        const val KEY_LAN = "mcpLan"
        const val KEY_TOKEN = "mcpToken"
        const val DEFAULT_PORT = 18765
        const val MAX_HISTORY = 30
    }
}
