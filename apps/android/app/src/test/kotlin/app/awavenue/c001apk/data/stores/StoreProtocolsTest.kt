package app.awavenue.c001apk.data.stores

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class StoreProtocolsTest {

    @Test
    fun xiaomiSignerMatchesFourHmacModes() {
        val url = "https://updateinfo.market.xiaomi.com/apm/updateinfo/v2?lo=CN&packageName=com.example.app&versionCode=1"
        assertEquals("0dY7fM_2kPsZaLh4ErYL83", XiaomiSigner.signature(url, "1700000000000_123"))
        assertEquals("fhI2bnAHX8-ggurmNMLYPLVD4aMisBD4LsYyeWhsjru", XiaomiSigner.signature(url, "1700000000001_123"))
        assertEquals("67kFcfbTtwBjgszcfUPsKGhf3xK", XiaomiSigner.signature(url, "1700000000002_123"))
        assertEquals(
            "HETTJ7brSfc7xviqoYp6iAqP3IM1Bejsmzz03Gp_2GkR4Ae-Oe114Eb2bZEEan_l",
            XiaomiSigner.signature(url, "1700000000003_123"),
        )
    }

    @Test
    fun xiaomiArrangeHandlesReversalsSurrogatesAndUnsignedKeys() {
        val nonce = "1700000000000_1"
        assertTrue(XiaomiSigner.arrange("https://a.b/c?keyword=abc", nonce).contains("keyword&cba"))
        assertTrue(XiaomiSigner.arrange("https://a.b/c?keyword=a=bc", nonce).contains("keyword&a&cb"))
        assertTrue(XiaomiSigner.arrange("https://a.b/c?keyword=", nonce).contains("keyword&"))
        val surrogate = XiaomiSigner.arrange("https://a.b/c?keyword=😀a", nonce)
        assertTrue(surrogate.contains("keyword&a\uDE00\uD83D"))
        val filtered = XiaomiSigner.arrange("https://a.b/c?notSigned=xyz&keyword=abc", nonce)
        assertTrue(filtered.contains("keyword&cba"))
        assertTrue(!filtered.contains("xyz"))
    }

    @Test
    fun xiaomiResolvedUrlHandlesRelativeAndAbsoluteUrls() {
        assertEquals(
            "https://cdn.example/base.apk",
            XiaomiSigner.resolvedUrl("https://fgb0.market.xiaomi.com/download/", "https://cdn.example/base.apk"),
        )
        assertEquals(
            "https://fgb0.market.xiaomi.com/download/AppStore/abc",
            XiaomiSigner.resolvedUrl("https://fgb0.market.xiaomi.com/download/", "AppStore/abc"),
        )
    }

    @Test
    fun xiaomiParseUpdateInfoAndDownloadMeta() {
        val client = XiaomiStoreClient(OkHttpClient())
        val body = """
            {
              "listApp": [
                {
                  "appId": 1001,
                  "packageName": "com.example.a",
                  "displayName": "App A",
                  "versionName": "2.0.0",
                  "versionCode": 200,
                  "apkSizeV2": 2048000,
                  "icon": "AppStore/icon",
                  "changeLog": "Fix bugs"
                },
                {
                  "appId": 1002,
                  "packageName": "com.example.b",
                  "displayName": "App B",
                  "versionName": "1.0.0",
                  "versionCode": 100
                }
              ]
            }
        """.trimIndent()
        val local = mapOf(
            "com.example.a" to StorePackage("com.example.a", 150L, "1.5.0"),
            "com.example.b" to StorePackage("com.example.b", 100L, "1.0.0"),
        )
        val updates = client.parseUpdateInfoResponse(body, local, onlyNewer = true)
        assertEquals(1, updates.size)
        assertEquals("com.example.a", updates[0].packageName)
        assertEquals(1001L, updates[0].appId)
        assertEquals(2048000L, updates[0].sizeBytes)

        val lookupAll = client.parseUpdateInfoResponse(body, local, onlyNewer = false)
        assertEquals(2, lookupAll.size)

        val singleApkJson = Json.parseToJsonElement(
            """
            {
              "versionCode": 200,
              "versionName": "2.0.0",
              "hosts": ["https://cdn.mi.com/dl/"],
              "apks": [{"url": "app/a.apk", "size": 2048000, "hash": "0123456789abcdef0123456789abcdef"}]
            }
            """.trimIndent(),
        ).jsonObject
        val dl = client.parseDownloadMetaResponse(
            root = singleApkJson,
            expectedVersionCode = 200L,
            strictTargetVersion = true,
            downloadHeaders = mapOf("User-Agent" to "Dalvik"),
        )
        assertEquals("https://cdn.mi.com/dl/app/a.apk", dl.url)
        assertEquals("0123456789abcdef0123456789abcdef", dl.expectedDigest)

        val splitJson = Json.parseToJsonElement(
            """
            {
              "versionCode": 200,
              "hosts": ["https://cdn.mi.com/dl/"],
              "apks": [
                {"url": "base.apk", "size": 1000},
                {"url": "split.apk", "size": 500}
              ]
            }
            """.trimIndent(),
        ).jsonObject
        try {
            client.parseDownloadMetaResponse(splitJson, 200L, true, emptyMap())
            fail("Expected split APK rejection")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("Split APK"))
        }
    }

    @Test
    fun wandoujiaM90RoundTripsAndRejectsTamperedData() {
        val payload = """{"hello":"wandoujia"}""".encodeToByteArray()
        val key = "0123456789abcdef".encodeToByteArray()
        val encoded = WandoujiaM90.encode(type = 31, data = payload, key = key, seed = 123456)
        val decoded = WandoujiaM90.decode(encoded, key)
        assertEquals(payload.decodeToString(), decoded.decodeToString())

        val tampered = encoded.copyOf().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }
        try {
            WandoujiaM90.decode(tampered, key)
            fail("Expected checksum mismatch")
        } catch (expected: IllegalStateException) {
            assertNotNull(expected.message)
        }
    }

    @Test
    fun wandoujiaParseCheckUpdatePrefersByteParamOverKibSize() {
        val client = WandoujiaStoreClient(OkHttpClient())
        val body = """
            {
              "state": {"code": 2000000, "msg": "Ok"},
              "data": {
                "content": [
                  {
                    "id": 99,
                    "packageName": "com.tencent.mm",
                    "name": "微信",
                    "versionName": "8.0.80",
                    "versionCode": 3220,
                    "size": 279608,
                    "verDesc": "修复问题<br/>优化体验",
                    "iconUrl": "https://img.pp.cn/mm.png",
                    "downloadUrl": "https://android-apps.pp.cn/mm.apk?size=286319384&md5=9ed2fbdd906f02e11a2d626086122786"
                  },
                  {
                    "id": 100,
                    "packageName": "com.example.kib",
                    "name": "KibApp",
                    "versionName": "2.0",
                    "versionCode": 20,
                    "size": 100,
                    "downloadUrl": "https://android-apps.pp.cn/kib.apk"
                  }
                ]
              }
            }
        """.trimIndent()
        val local = mapOf(
            "com.tencent.mm" to StorePackage("com.tencent.mm", 3200L, "8.0.70"),
            "com.example.kib" to StorePackage("com.example.kib", 10L, "1.0"),
        )
        val updates = client.parseCheckUpdateResponse(body, local, onlyNewer = true)
        assertEquals(2, updates.size)
        assertEquals(286319384L, updates[0].sizeBytes)
        assertEquals("修复问题\n优化体验", updates[0].changeLog)
        assertEquals(102400L, updates[1].sizeBytes)

        val dl = client.buildStoreDownload(updates[0].downloadUrl, updates[0].sizeBytes)
        assertTrue(dl.url.contains("seq="))
        assertEquals("9ed2fbdd906f02e11a2d626086122786", dl.expectedDigest)
        assertTrue(dl.headers.containsKey("User-Agent"))
    }
}
