package app.awavenue.c001apk.mcp

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.Inet4Address
import java.net.ServerSocket

class McpServerTest {
    private val key = "a".repeat(43)

    private fun rpc(method: String, params: JsonObject? = null): JsonObject = buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", 1)
        put("method", method)
        if (params != null) put("params", params)
    }

    private fun call(tool: String, args: JsonObject): JsonObject = rpc(
        "tools/call",
        buildJsonObject {
            put("name", tool)
            put("arguments", args)
        },
    )

    private val httpClient = OkHttpClient()

    private fun sendHttp(
        port: Int,
        body: String,
        method: String = "POST",
        path: String = "/mcp",
        auth: String? = key,
        origin: String? = null,
        version: String? = null,
        contentType: String = "application/json",
    ): Pair<Int, String> {
        val builder = Request.Builder().url("http://127.0.0.1:$port$path")
        if (auth != null) builder.header("Authorization", "Bearer $auth")
        if (origin != null) builder.header("Origin", origin)
        if (version != null) builder.header("MCP-Protocol-Version", version)
        if (method == "POST") {
            builder.post(body.toRequestBody(contentType.toMediaType()))
        } else {
            builder.method(method, null)
        }
        httpClient.newCall(builder.build()).execute().use { response ->
            return response.code to response.body.string()
        }
    }

    @Test
    fun authenticatedHttpLifecycleOriginRotationAndSizeLimits() {
        val server = McpServer(
            reader = McpReader { _, _ -> McpToolResult("好", failed = false) },
            token = key,
        )
        server.start(0)
        try {
            val port = server.port!!
            assertEquals(401, sendHttp(port, "{}", auth = "bad").first)
            assertEquals(403, sendHttp(port, "{}", origin = "http://localhost").first)
            assertEquals(404, sendHttp(port, "{}", path = "/other").first)
            assertEquals(405, sendHttp(port, "", method = "GET").first)
            assertEquals(400, sendHttp(port, "{}", version = "invalid").first)
            assertEquals(415, sendHttp(port, "{}", contentType = "text/plain").first)
            assertEquals(413, sendHttp(port, "\"${"a".repeat(17000)}\"").first)

            val init = sendHttp(
                port,
                rpc("initialize", buildJsonObject { put("protocolVersion", "2025-06-18") }).toString(),
            )
            assertEquals(200, init.first)
            val initJson = Json.parseToJsonElement(init.second).jsonObject
            assertEquals("2025-06-18", initJson["result"]!!.jsonObject["protocolVersion"]!!.jsonPrimitive.content)

            val notif = sendHttp(
                port,
                """{"jsonrpc":"2.0","method":"notifications/initialized"}""",
            )
            assertEquals(202, notif.first)

            val tools = sendHttp(port, rpc("tools/list").toString())
            assertEquals(200, tools.first)
            val toolsArr = Json.parseToJsonElement(tools.second).jsonObject["result"]!!.jsonObject["tools"]!!.jsonArray
            assertEquals(5, toolsArr.size)

            val callRes = sendHttp(port, call("get_feed", buildJsonObject { put("id", "1") }).toString())
            assertEquals(200, callRes.first)
            assertTrue(callRes.second.contains("好"))

            server.token = "b".repeat(43)
            assertEquals(401, sendHttp(port, rpc("ping").toString()).first)
            assertEquals(200, sendHttp(port, rpc("ping").toString(), auth = server.token).first)
        } finally {
            server.stop()
        }
    }

    @Test
    fun rejectsInvalidInputWritesConcurrentCallsAndBursts() = runBlocking {
        var count = 0
        val pending = CompletableDeferred<McpToolResult>()
        val server = McpServer(
            reader = McpReader { _, _ ->
                count++
                pending.await()
            },
            token = key,
        )

        val invalidInputs = listOf(
            call("write", buildJsonObject {}),
            call("get_feed", buildJsonObject { put("id", "1&x") }),
            call("search", buildJsonObject { put("query", " ") }),
            call("search", buildJsonObject { put("query", "ok"); put("page", 51) }),
            call("get_user", buildJsonObject { put("uid", "1"); put("url", "https://example.com") }),
        )
        for (input in invalidInputs) {
            val res = server.dispatch(input)!!
            assertEquals(-32602, res["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)
        }
        assertEquals(0, count)

        val valid = call("get_topic", buildJsonObject { put("tag", "测试") })
        val first = async(start = CoroutineStart.UNDISPATCHED) { server.dispatch(valid) }
        val second = server.dispatch(valid)!!
        assertTrue(second["result"]!!.jsonObject["isError"]!!.jsonPrimitive.boolean)
        pending.complete(McpToolResult("ok", failed = false))
        val firstRes = first.await()!!
        assertFalse(firstRes["result"]!!.jsonObject["isError"]!!.jsonPrimitive.boolean)
        val third = server.dispatch(valid)!!
        assertTrue(third["result"]!!.jsonObject["isError"]!!.jsonPrimitive.boolean)
        assertEquals(1, count)
    }

    @Test
    fun validatesPrivateAddressesAndConfigFormatting() {
        assertTrue(privateAddress("10.0.0.1"))
        assertTrue(privateAddress("192.168.31.165"))
        assertTrue(privateAddress("172.16.0.1"))
        assertTrue(privateAddress("172.31.255.254"))
        assertFalse(privateAddress("172.15.0.1"))
        assertFalse(privateAddress("172.32.0.1"))
        assertFalse(privateAddress("8.8.8.8"))

        val token = generateMcpToken()
        assertTrue(token.length >= 43)
        assertFalse(token.contains("="))

        val configJson = buildMcpClientConfigJson("http://127.0.0.1:18765/mcp", token)
        val parsed = Json.parseToJsonElement(configJson).jsonObject["mcpServers"]!!.jsonObject["c001apk"]!!.jsonObject
        assertEquals("http", parsed["type"]!!.jsonPrimitive.content)
        assertEquals("http://127.0.0.1:18765/mcp", parsed["url"]!!.jsonPrimitive.content)
        assertEquals("Bearer $token", parsed["headers"]!!.jsonObject["Authorization"]!!.jsonPrimitive.content)
    }

    @Test
    fun portConflictFailsCleanlyAndLeavesSocketClosed() {
        val occupied = ServerSocket(0, 50, Inet4Address.getByAddress(byteArrayOf(127, 0, 0, 1)))
        val conflictPort = occupied.localPort
        val server = McpServer(reader = McpReader { _, _ -> McpToolResult("ok", false) }, token = key)
        var failed = false
        try {
            server.start(conflictPort)
        } catch (_: Exception) {
            failed = true
        } finally {
            server.stop()
            occupied.close()
        }
        assertTrue(failed)
        assertNull(server.port)
    }
}
