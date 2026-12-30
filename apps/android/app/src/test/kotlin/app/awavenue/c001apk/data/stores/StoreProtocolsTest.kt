package app.awavenue.c001apk.data.stores

import java.io.StringReader
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun fdroidIndexParserStreamsSuggestedVersionAndEncodesRoundTrip() {
        val rawIndex = """
            {
              "repo": {"timestamp": 1700000000000},
              "apps": [
                {
                  "packageName": "org.example.foss",
                  "icon": "org.example.foss.png",
                  "lastUpdated": 1700000000000,
                  "suggestedVersionCode": "205",
                  "localized": {
                    "en-US": {"name": "FOSS App", "summary": "Open tool", "whatsNew": "EN notes"},
                    "zh-CN": {"name": "开源应用", "whatsNew": "修复同步问题"}
                  }
                }
              ],
              "packages": {
                "org.example.foss": [
                  {
                    "versionName": "2.1.0-beta",
                    "versionCode": 210,
                    "apkName": "org.example.foss_210.apk",
                    "size": 1234,
                    "hashType": "sha256",
                    "hash": "BBBB",
                    "signer": "SIG1"
                  },
                  {
                    "versionName": "2.0.5",
                    "versionCode": 205,
                    "apkName": "org.example.foss_205.apk",
                    "size": 5678,
                    "hashType": "sha256",
                    "hash": "ABCD1234",
                    "signer": "CAFEBABE"
                  }
                ]
              }
            }
        """.trimIndent()
        val parsed = FDroidIndexParser.parse(StringReader(rawIndex), "https://mirror.nju.edu.cn/fdroid/repo")
        val entry = parsed.find("org.example.foss")
        assertNotNull(entry)
        assertEquals("开源应用", entry!!.displayName)
        assertEquals("Open tool", entry.summary)
        assertEquals("修复同步问题", entry.whatsNew)
        assertEquals(205L, entry.versionCode)
        assertEquals("2.0.5", entry.versionName)
        assertEquals("org.example.foss_205.apk", entry.apkName)
        assertEquals("abcd1234", entry.apkHash)
        assertEquals("cafebabe", entry.signer)

        val decoded = FDroidIndexParser.decode(FDroidIndexParser.encode(entry))
        assertEquals(entry, decoded)
    }

    @Test
    fun vivoParsesSnapshotAndUpgradesHttpsHosts() {
        assertEquals(
            "https://imgwsdl.vivo.com.cn/appstore/a.apk",
            VivoStoreClient.vivoHttpsUrl("http://img.wsdl.vivo.com.cn/appstore/a.apk"),
        )
        assertEquals(
            "https://cdn.vivo.com.cn/app.apk",
            VivoStoreClient.secureVivoDownloadUrl("http://cdn.vivo.com.cn/app.apk"),
        )
        assertEquals(null, VivoStoreClient.secureVivoDownloadUrl("https://evil.example.com/a.apk"))

        val xml = """
            <Package info="1">
              <id><![CDATA[12345]]></id>
              <package_name><![CDATA[com.vivo.demo]]></package_name>
              <title_zh><![CDATA[示例应用]]></title_zh>
              <version_name><![CDATA[3.1.0]]></version_name>
              <version_code><![CDATA[310]]></version_code>
              <size><![CDATA[1024]]></size>
              <icon_url><![CDATA[http://img.wsdl.vivo.com.cn/icon.png]]></icon_url>
              <download_url><![CDATA[http://appstore.vivo.com.cn/dl?id=12345]]></download_url>
              <introduction><![CDATA[第一行<br/>第二行]]></introduction>
            </Package>
        """.trimIndent()
        val update = VivoStoreClient.parsePackageSnapshotXml(xml, "com.vivo.demo")
        assertNotNull(update)
        assertEquals(StoreSource.VIVO, update!!.source)
        assertEquals(12345L, update.appId)
        assertEquals(310L, update.versionCode)
        assertEquals(1024L * 1024L, update.sizeBytes)
        assertEquals("https://imgwsdl.vivo.com.cn/icon.png", update.iconUrl)
        assertEquals("第一行\n第二行", update.changeLog)
    }

    @Test
    fun oppoSignerAndRequestEncodingAreDeterministic() {
        val openId = OppoSigner.openId("test-seed")
        assertEquals(3, openId.trimStart('/').split('/').size)
        val headersA = OppoSigner.headers("POST", "https://api-cn.store.heytapmobi.com/update/global/v1/check", "seed-1")
        assertEquals("realme#20171#CN", headersA["appid"])
        assertTrue(headersA["sign"].orEmpty().length == 32)
        assertTrue(headersA["sg"].orEmpty().length in 32..40)

        val encoded = OppoStoreClient.encodeUpdateRequest(
            listOf(StorePackage("com.oppo.demo", 100L, "1.0.0")),
        )
        assertTrue(encoded.isNotEmpty())
        assertTrue(encoded.decodeToString().contains("com.oppo.demo"))
    }

    @Test
    fun honorTapTapSamsungAndTencentParsersAndSignersWork() {
        val honorSig = HonorStoreClient.sign("/api/system/updater/v1/check/app/update", 1700000000000L, "trace1", "{}")
        assertEquals(64, honorSig.length)

        val tapSig1 = TapTapStoreClient.tapTapFormSignature(
            mapOf("identifiers" to "com.game.a", "time" to "1700000000", "nonce" to "abcde"),
            "V=1&PN=TapTap",
        )
        val tapSig2 = TapTapStoreClient.tapTapFormSignature(
            mapOf("nonce" to "abcde", "time" to "1700000000", "identifiers" to "com.game.a"),
            "V=1&PN=TapTap",
        )
        assertEquals(32, tapSig1.length)
        assertEquals(tapSig1, tapSig2)

        val samsungXml = """
            <?xml version="1.0" encoding="UTF-8" ?>
            <SamsungProtocol version="7.8">
              <response returnCode="0">
                <list>
                  <value name="GUID">com.sec.demo</value>
                  <value name="productName"><![CDATA[三星示例 &amp; 工具]]></value>
                  <value name="versionCode">42</value>
                </list>
              </response>
            </SamsungProtocol>
        """.trimIndent()
        val parsedXml = SamsungStoreClient.parseResponseXml(samsungXml)
        assertEquals(0, parsedXml.returnCode)
        assertEquals(1, parsedXml.lists.size)
        assertEquals("com.sec.demo", parsedXml.lists[0]["GUID"])
        assertEquals("三星示例 & 工具", parsedXml.lists[0]["productName"])

        val tencentJson = """
            {
              "ret": "0",
              "app_detail_records": {
                "com.qq.demo": {
                  "apk_all_data": {
                    "package_name": "com.qq.demo",
                    "app_id": "555",
                    "name": "腾讯示例",
                    "version_name": "5.0.0",
                    "version_code": "500",
                    "size_byte": "1048576",
                    "url": "http://imtt.dd.qq.com/demo.apk",
                    "sha256": "${"a".repeat(64)}",
                    "signatureSha256": "${"b".repeat(64)}",
                    "feature": "新功能上线"
                  },
                  "app_info": {
                    "online_status": "1"
                  }
                }
              }
            }
        """.trimIndent()
        val tencentUpdate = TencentStoreClient.parseDetail("com.qq.demo", tencentJson)
        assertNotNull(tencentUpdate)
        assertEquals(StoreSource.TENCENT, tencentUpdate!!.source)
        assertEquals("https://imtt.dd.qq.com/demo.apk", tencentUpdate.downloadUrl)
        assertEquals(listOf("b".repeat(64)), tencentUpdate.requiredSigners)
        assertEquals("a".repeat(64), tencentUpdate.metadata["sha256"])

        assertTrue(StoreSource.FDROID in StoreSource.OPEN_SOURCE_ENTRIES)
        assertTrue(StoreSource.IZZYONDROID in StoreSource.OPEN_SOURCE_ENTRIES)
        assertTrue(StoreSource.VIVO in StoreSource.MARKET_ENTRIES)
        assertFalse(StoreSource.TENCENT.id in StoreSource.DEFAULT_IDS)
        assertTrue(StoreSource.FDROID.id in StoreSource.DEFAULT_IDS)
        assertTrue(StoreSource.VIVO.id in StoreSource.DEFAULT_IDS)
    }

    @Test
    fun wandoujiaParsesHistoryVersionsAndResolvesHistoricalDownload() {
        val client = WandoujiaStoreClient(OkHttpClient())
        val body = """
            {
              "state": {"code": 2000000, "msg": "Ok"},
              "data": {
                "appId": 98765,
                "packageName": "com.example.hist",
                "appName": "历史应用",
                "icon": "https://img.example/icon.png",
                "nextOffset": 20,
                "previousVersions": [
                  {
                    "versionId": 102,
                    "versionName": "2.0.0",
                    "versionCode": 200,
                    "minSdkVersion": 26,
                    "size": 1500,
                    "createTime": 1700000000,
                    "updateTime": 1700000100,
                    "downloadUrl": "https://dl.wandoujia.com/app200.apk?size=2048000&md5=deadbeef"
                  },
                  {
                    "versionId": 101,
                    "versionName": "1.9.0",
                    "versionCode": 190,
                    "minSdkVersion": 24,
                    "size": 1000,
                    "createTime": 1690000000,
                    "downloadUrl": "https://dl.wandoujia.com/app190.apk"
                  },
                  {
                    "versionId": 100,
                    "versionName": "1.0.0",
                    "versionCode": 100,
                    "downloadUrl": ""
                  }
                ]
              }
            }
        """.trimIndent()

        val page = client.parseHistoryResponse(body, fallbackAppId = 0L, fallbackPackageName = "com.example.hist")
        assertEquals(98765L, page.appId)
        assertEquals(20, page.nextOffset)
        assertTrue(page.hasMore)
        assertEquals(2, page.items.size)

        val newest = page.items[0]
        assertEquals("2.0.0", newest.versionName)
        assertEquals(200L, newest.versionCode)
        assertEquals(2048000L, newest.sizeBytes)
        assertEquals(26, newest.minSdkVersion)
        assertEquals(1700000100000L, newest.updatedAt)
        assertEquals("1", newest.metadata["historical"])

        val older = page.items[1]
        assertEquals(1000L * 1024L, older.sizeBytes)
        assertEquals(1690000000000L, older.updatedAt)

        val resolved = kotlinx.coroutines.runBlocking {
            client.resolveDownload(older.toStoreUpdate(), StorePackage("com.example.hist", 200L, "2.0.0"))
        }
        assertTrue(resolved.url.startsWith("https://dl.wandoujia.com/app190.apk?seq="))
    }

    @Test
    fun fdroidParserPreservesAllVersionsAcrossJsonlRoundTrip() {
        val rawIndex = """
            {
              "apps": [
                {
                  "packageName": "org.example.oss",
                  "suggestedVersionCode": "30",
                  "lastUpdated": 1700005000000,
                  "localized": {
                    "zh-CN": {"name": "开源工具", "whatsNew": "最新更新"}
                  }
                }
              ],
              "packages": {
                "org.example.oss": [
                  {
                    "versionName": "1.0",
                    "versionCode": 10,
                    "apkName": "org.example.oss_10.apk",
                    "size": 100000,
                    "hashType": "sha256",
                    "hash": "${"1".repeat(64)}",
                    "signer": "${"a".repeat(64)}",
                    "added": 1680000000000
                  },
                  {
                    "versionName": "3.0",
                    "versionCode": 30,
                    "apkName": "org.example.oss_30.apk",
                    "size": 300000,
                    "hashType": "sha256",
                    "hash": "${"3".repeat(64)}",
                    "signer": "${"a".repeat(64)}",
                    "added": 1700005000000
                  },
                  {
                    "versionName": "2.0",
                    "versionCode": 20,
                    "apkName": "org.example.oss_20.apk",
                    "size": 200000,
                    "hashType": "sha256",
                    "hash": "${"2".repeat(64)}",
                    "signer": "${"a".repeat(64)}",
                    "added": 1690000000000
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = FDroidIndexParser.parse(StringReader(rawIndex), "https://mirror.nju.edu.cn/fdroid/repo")
        val app = parsed.find("org.example.oss")
        assertNotNull(app)
        assertEquals(30L, app!!.versionCode)
        assertEquals(listOf(30L, 20L, 10L), app.versions.map { it.versionCode })

        val encoded = FDroidIndexParser.encode(app)
        val decoded = FDroidIndexParser.decode(encoded)
        assertEquals(listOf(30L, 20L, 10L), decoded.versions.map { it.versionCode })
        assertEquals("org.example.oss_20.apk", decoded.versions[1].apkName)
        assertEquals("2".repeat(64), decoded.versions[1].apkHash)
        assertEquals(1690000000000L, decoded.versions[1].added)
    }

    @Test
    fun fdroidPicksCompatibleArm64VersionAndFiltersIncompatibleAbisAndSdk() {
        val rawIndex = """
            {
              "apps": [
                {
                  "packageName": "com.carriez.flutter_hbb",
                  "suggestedVersionCode": "105050003",
                  "lastUpdated": 1700005000000,
                  "localized": {
                    "en-US": {"name": "RustDesk"}
                  }
                },
                {
                  "packageName": "org.example.reversed",
                  "suggestedVersionCode": "102",
                  "lastUpdated": 1700005000000,
                  "localized": {
                    "en-US": {"name": "Reversed"}
                  }
                },
                {
                  "packageName": "org.example.sdk",
                  "suggestedVersionCode": "30",
                  "lastUpdated": 1700005000000,
                  "localized": {
                    "en-US": {"name": "SdkApp"}
                  }
                },
                {
                  "packageName": "org.example.samecode",
                  "suggestedVersionCode": "50",
                  "lastUpdated": 1700005000000,
                  "localized": {
                    "en-US": {"name": "SameCode"}
                  }
                }
              ],
              "packages": {
                "com.carriez.flutter_hbb": [
                  {
                    "versionName": "1.6.0-beta",
                    "versionCode": 106000002,
                    "apkName": "rustdesk_106000002_arm64.apk",
                    "size": 30000000,
                    "nativecode": ["arm64-v8a"],
                    "signer": "SIG"
                  },
                  {
                    "versionName": "1.5.5",
                    "versionCode": 105050003,
                    "apkName": "rustdesk_105050003_x86_64.apk",
                    "size": 28800000,
                    "nativecode": ["x86_64"],
                    "signer": "SIG"
                  },
                  {
                    "versionName": "1.5.5",
                    "versionCode": 105050002,
                    "apkName": "rustdesk_105050002_arm64.apk",
                    "size": 29000000,
                    "nativecode": ["arm64-v8a"],
                    "minSdkVersion": 21,
                    "signer": "SIG"
                  },
                  {
                    "versionName": "1.5.5",
                    "versionCode": 105050001,
                    "apkName": "rustdesk_105050001_armv7.apk",
                    "size": 25000000,
                    "nativecode": ["armeabi-v7a"],
                    "minSdkVersion": 21,
                    "signer": "SIG"
                  },
                  {
                    "versionName": "1.5.4",
                    "versionCode": 105040003,
                    "apkName": "rustdesk_105040003_x86_64.apk",
                    "size": 28000000,
                    "nativecode": ["x86_64"],
                    "signer": "SIG"
                  },
                  {
                    "versionName": "1.5.4",
                    "versionCode": 105040001,
                    "apkName": "rustdesk_105040001_armv7.apk",
                    "size": 24500000,
                    "nativecode": ["armeabi-v7a"],
                    "signer": "SIG"
                  }
                ],
                "org.example.reversed": [
                  {
                    "versionName": "1.0.0",
                    "versionCode": 102,
                    "apkName": "rev_v7a.apk",
                    "nativecode": ["armeabi-v7a"],
                    "signer": "SIG"
                  },
                  {
                    "versionName": "1.0.0",
                    "versionCode": 101,
                    "apkName": "rev_arm64.apk",
                    "nativecode": ["arm64-v8a"],
                    "signer": "SIG"
                  }
                ],
                "org.example.sdk": [
                  {
                    "versionName": "3.0",
                    "versionCode": 30,
                    "apkName": "sdk30.apk",
                    "minSdkVersion": 36,
                    "signer": "SIG"
                  },
                  {
                    "versionName": "2.0",
                    "versionCode": 20,
                    "apkName": "sdk20.apk",
                    "minSdkVersion": 24,
                    "maxSdkVersion": 35,
                    "signer": "SIG"
                  }
                ],
                "org.example.samecode": [
                  {
                    "versionName": "5.0",
                    "versionCode": 50,
                    "apkName": "same_x86_64.apk",
                    "nativecode": ["x86_64"],
                    "signer": "SIG"
                  },
                  {
                    "versionName": "5.0",
                    "versionCode": 50,
                    "apkName": "same_arm64.apk",
                    "nativecode": ["arm64-v8a"],
                    "signer": "SIG"
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = FDroidIndexParser.parse(StringReader(rawIndex), "https://mirror.nju.edu.cn/fdroid/repo")
        val rustdesk = FDroidIndexParser.decode(FDroidIndexParser.encode(parsed.find("com.carriez.flutter_hbb")!!))
        assertEquals(105050003L, rustdesk.suggestedVersionCode)
        assertEquals(105050002L, rustdesk.pickBestVersion(listOf("arm64-v8a", "armeabi-v7a"), sdkInt = 35)?.versionCode)
        assertEquals(105050001L, rustdesk.pickBestVersion(listOf("armeabi-v7a"), sdkInt = 35)?.versionCode)
        assertEquals(105050003L, rustdesk.pickBestVersion(listOf("x86_64"), sdkInt = 35)?.versionCode)
        assertEquals(null, rustdesk.pickBestVersion(listOf("mips"), sdkInt = 35))

        val history = rustdesk.compatibleHistoryVersions(listOf("arm64-v8a", "armeabi-v7a"), sdkInt = 35)
        assertEquals(listOf(106000002L, 105050002L, 105040001L), history.map { it.versionCode })

        val reversed = FDroidIndexParser.decode(FDroidIndexParser.encode(parsed.find("org.example.reversed")!!))
        assertEquals("rev_arm64.apk", reversed.pickBestVersion(listOf("arm64-v8a", "armeabi-v7a"))?.apkName)

        val sdkApp = FDroidIndexParser.decode(FDroidIndexParser.encode(parsed.find("org.example.sdk")!!))
        assertEquals(20L, sdkApp.pickBestVersion(listOf("arm64-v8a"), sdkInt = 34)?.versionCode)
        assertEquals(30L, sdkApp.pickBestVersion(listOf("arm64-v8a"), sdkInt = 36)?.versionCode)

        val sameCode = FDroidIndexParser.decode(FDroidIndexParser.encode(parsed.find("org.example.samecode")!!))
        assertEquals(2, sameCode.versions.size)
        assertEquals("same_arm64.apk", sameCode.pickBestVersion(listOf("arm64-v8a"))?.apkName)
    }

    @Test
    fun fdroidRepoClientUsesDeviceAbisForCheckLookupAndResolve() {
        val tempRoot = java.nio.file.Files.createTempDirectory("fdroid-abi-test").toFile()
        try {
            val baseUrl = "https://mirror.nju.edu.cn/fdroid/repo"
            val rawIndex = """
                {
                  "apps": [
                    {
                      "packageName": "com.carriez.flutter_hbb",
                      "suggestedVersionCode": "105050003",
                      "lastUpdated": 1700005000000,
                      "localized": {"en-US": {"name": "RustDesk"}}
                    }
                  ],
                  "packages": {
                    "com.carriez.flutter_hbb": [
                      {
                        "versionName": "1.5.5",
                        "versionCode": 105050003,
                        "apkName": "rustdesk_x86_64.apk",
                        "size": 28800000,
                        "hashType": "sha256",
                        "hash": "${"c".repeat(64)}",
                        "signer": "${"s".repeat(64)}",
                        "nativecode": ["x86_64"]
                      },
                      {
                        "versionName": "1.5.5",
                        "versionCode": 105050002,
                        "apkName": "rustdesk_arm64.apk",
                        "size": 29000000,
                        "hashType": "sha256",
                        "hash": "${"a".repeat(64)}",
                        "signer": "${"s".repeat(64)}",
                        "nativecode": ["arm64-v8a"]
                      }
                    ]
                  }
                }
            """.trimIndent()
            val index = FDroidIndexParser.parse(StringReader(rawIndex), baseUrl)
            val cacheDir = java.io.File(tempRoot, "store_indexes/fdroid").apply { mkdirs() }
            java.io.File(cacheDir, "index-v4.jsonl").writeText(
                index.apps.joinToString("\n", postfix = "\n") { FDroidIndexParser.encode(it) },
            )
            val now = 1_700_000_000_000L
            java.io.File(cacheDir, "index.meta").apply {
                writeText("1700000000000\n$baseUrl")
                setLastModified(now)
            }

            val client = FDroidRepoClient(
                config = FDroidRepoClient.FDROID_CONFIG,
                baseClient = OkHttpClient(),
                cacheRoot = tempRoot,
                clock = { now },
                supportedAbis = { listOf("arm64-v8a", "armeabi-v7a") },
                sdkInt = { 35 },
            )

            // Installed GitHub arm64 build (2073): must pick arm64 (105050002), not x86_64 (105050003).
            val updates = kotlinx.coroutines.runBlocking {
                client.checkUpdates(listOf(StorePackage("com.carriez.flutter_hbb", 2073L, "1.5.5")))
            }
            assertEquals(1, updates.size)
            assertEquals(105050002L, updates[0].versionCode)
            assertEquals("$baseUrl/rustdesk_arm64.apk", updates[0].downloadUrl)
            assertEquals("arm64-v8a", updates[0].metadata["nativeCode"])

            // Already on F-Droid arm64 (105050002): must NOT prompt upgrading to x86_64 (105050003).
            val none = kotlinx.coroutines.runBlocking {
                client.checkUpdates(listOf(StorePackage("com.carriez.flutter_hbb", 105050002L, "1.5.5")))
            }
            assertTrue(none.isEmpty())

            val download = kotlinx.coroutines.runBlocking {
                client.resolveDownload(updates[0], StorePackage("com.carriez.flutter_hbb", 2073L, "1.5.5"))
            }
            assertEquals("$baseUrl/rustdesk_arm64.apk", download.url)
            assertEquals("a".repeat(64), download.expectedDigest)

            val history = kotlinx.coroutines.runBlocking { client.lookupHistory("com.carriez.flutter_hbb") }
            assertEquals(listOf(105050002L), history.map { it.versionCode })
            assertEquals("arm64-v8a", history[0].metadata["nativeCode"])
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun storeClientsUseDynamicDeviceAbis() {
        assertEquals("arm64-v8a", primaryDeviceAbi(listOf("arm64-v8a", "armeabi-v7a")))
        assertEquals("armeabi-v7a", primaryDeviceAbi(listOf("armeabi-v7a")))
        assertTrue(is64BitAbiList(listOf("arm64-v8a", "armeabi-v7a")))
        assertTrue(is64BitAbiList(listOf("x86_64")))
        assertFalse(is64BitAbiList(listOf("armeabi-v7a")))

        val arm32 = { listOf("armeabi-v7a", "armeabi") }
        val arm64 = { listOf("arm64-v8a", "armeabi-v7a") }

        assertEquals("armeabi-v7a", XiaomiStoreClient(OkHttpClient(), supportedAbis = arm32).commonParams()["cpuArchitecture"])
        assertEquals("arm64-v8a", XiaomiStoreClient(OkHttpClient(), supportedAbis = arm64).commonParams()["cpuArchitecture"])

        val vivo32 = VivoStoreClient(OkHttpClient(), supportedAbis = arm32).abiParams()
        assertEquals("0", vivo32["suggest64Bit"])
        assertEquals("armeabi-v7a", vivo32["cpuInfo"])
        val vivo64 = VivoStoreClient(OkHttpClient(), supportedAbis = arm64).abiParams()
        assertEquals("1", vivo64["suggest64Bit"])
        assertEquals("arm64-v8a", vivo64["cpuInfo"])

        val honor64 = HonorStoreClient(OkHttpClient(), supportedAbis = arm64).terminalInfo(1_700_000_000_000L)
        assertEquals("arm64-v8a", honor64["cpu"]?.toString()?.trim('"'))
        val honorCompat = honor64["compatibilityVar"] as kotlinx.serialization.json.JsonObject
        assertEquals("arm64-v8a", honorCompat["cpuAbi"]?.toString()?.trim('"'))
        assertEquals("arm64-v8a,armeabi-v7a", honorCompat["cpuAbilist"]?.toString()?.trim('"'))

        val samsung64 = SamsungStoreClient(OkHttpClient(), supportedAbis = arm64).buildRequestXml("2389", "getUpdateList", emptyMap())
        assertTrue(samsung64.contains("abi64=arm64-v8a"))
        val samsung32 = SamsungStoreClient(OkHttpClient(), supportedAbis = arm32).buildRequestXml("2389", "getUpdateList", emptyMap())
        assertTrue(samsung32.contains("abi32=armeabi-v7a"))
    }

    @Test
    fun mergeHistoricalVersionsGroupsByVersionCodeAndFiltersBySource() {
        val coolapk = HistoricalSourceOffer(
            sourceId = "coolapk",
            sourceLabel = "酷安",
            sortOrder = 0,
            versionName = "3.0.0",
            versionCode = 300L,
            sizeLabel = "15 MB",
            target = HistoricalSourceTarget.Coolapk(appId = 123, versionCode = 300L),
        )
        val wdj300 = StoreHistoryVersion(
            packageName = "com.demo",
            displayName = "Demo",
            versionName = "3.0.0",
            versionCode = 300L,
            sizeBytes = 15_000_000L,
            source = StoreSource.WANDOUJIA,
            updatedAt = 3000L,
            downloadUrl = "https://wdj/300.apk",
        )
        val wdj200 = StoreHistoryVersion(
            packageName = "com.demo",
            displayName = "Demo",
            versionName = "2.0.0",
            versionCode = 200L,
            sizeBytes = 12_000_000L,
            source = StoreSource.WANDOUJIA,
            updatedAt = 2000L,
            downloadUrl = "https://wdj/200.apk",
        )
        val fdroid200 = StoreHistoryVersion(
            packageName = "com.demo",
            displayName = "Demo",
            versionName = "2.0.0",
            versionCode = 200L,
            sizeBytes = 12_000_100L,
            source = StoreSource.FDROID,
            updatedAt = 2100L,
            downloadUrl = "https://fdroid/200.apk",
        )

        val groups = mergeHistoricalVersions(coolapk, listOf(wdj200, wdj300, fdroid200))
        assertEquals(listOf(300L, 200L), groups.map { it.versionCode })
        assertEquals(listOf("coolapk", "wandoujia"), groups[0].offers.map { it.sourceId })
        assertEquals(listOf("fdroid", "wandoujia"), groups[1].offers.map { it.sourceId })

        val sources = availableHistorySources(groups)
        assertEquals(listOf("coolapk", "fdroid", "wandoujia"), sources.map { it.first })
        assertEquals(listOf(200L), filterHistoricalGroups(groups, "fdroid").map { it.versionCode })
        assertEquals(listOf(300L, 200L), filterHistoricalGroups(groups, "wandoujia").map { it.versionCode })
    }

    @Test
    fun mergeHistoricalVersionsIntegratesAndOrdersGitHubReleases() {
        val store200 = StoreHistoryVersion(
            packageName = "com.oss",
            displayName = "OSS",
            versionName = "2.0.0",
            versionCode = 200L,
            sizeBytes = 10_000L,
            source = StoreSource.FDROID,
            updatedAt = 2_000_000L,
            downloadUrl = "https://fdroid/200.apk",
        )
        val gh210Pre = app.awavenue.c001apk.data.GitHubAppRelease(
            repo = "o/r",
            tagName = "v2.1.0-pre",
            releaseName = "2.1.0-pre",
            htmlUrl = "https://github.com/o/r/releases/tag/v2.1.0-pre",
            notes = "pre notes",
            prerelease = true,
            publishedAt = 3_000L,
            assets = listOf(
                app.awavenue.c001apk.data.GitHubApkAsset("app-arm64-v8a.apk", "https://github.com/o/r/210.apk", 12_000L),
            ),
        )
        val gh200 = app.awavenue.c001apk.data.GitHubAppRelease(
            repo = "o/r",
            tagName = "v2.0.0",
            releaseName = "2.0.0",
            htmlUrl = "https://github.com/o/r/releases/tag/v2.0.0",
            notes = "release 2.0",
            prerelease = false,
            publishedAt = 2_000L,
            assets = listOf(
                app.awavenue.c001apk.data.GitHubApkAsset("app-universal.apk", "https://github.com/o/r/200.apk", 10_500L),
            ),
        )
        val gh150NoApk = app.awavenue.c001apk.data.GitHubAppRelease(
            repo = "o/r",
            tagName = "v1.5.0",
            releaseName = "1.5.0",
            htmlUrl = "https://github.com/o/r/releases/tag/v1.5.0",
            notes = "src only",
            prerelease = false,
            publishedAt = 1_500L,
            assets = emptyList(),
        )

        val groups = mergeHistoricalVersions(
            coolapkOffer = null,
            storeVersions = listOf(store200),
            githubReleases = listOf(gh210Pre, gh200, gh150NoApk),
            deviceAbis = listOf("arm64-v8a"),
        )
        assertEquals(listOf("v2.1.0-pre", "2.0.0", "v1.5.0"), groups.map { it.versionName })
        assertTrue(groups[0].prerelease)
        assertEquals(listOf("fdroid", "github"), groups[1].offers.map { it.sourceId })
        assertEquals(3, filterHistoricalGroups(groups, "github").size)
        val noApkTarget = groups[2].offers.single().target as HistoricalSourceTarget.GitHub
        assertEquals(null, noApkTarget.asset)
    }

    @Test
    fun wandoujiaLookupFallsBackToNewestHistoryVersion() {
        val client = WandoujiaStoreClient(OkHttpClient())
        val body = """
            {
              "state": {"code": 2000000, "msg": "Ok"},
              "data": {
                "appId": 596157,
                "packageName": "com.tencent.mm",
                "appName": "微信",
                "icon": "https://img.example/mm.png",
                "nextOffset": 20,
                "previousVersions": [
                  {
                    "versionId": 3240,
                    "versionName": "8.0.81",
                    "versionCode": 3240,
                    "size": 260000,
                    "updateTime": 1730000000,
                    "downloadUrl": "https://dl.wandoujia.com/mm3240.apk?size=266240000&md5=abc"
                  },
                  {
                    "versionId": 3220,
                    "versionName": "8.0.80",
                    "versionCode": 3220,
                    "size": 255000,
                    "updateTime": 1720000000,
                    "downloadUrl": "https://dl.wandoujia.com/mm3220.apk"
                  }
                ]
              }
            }
        """.trimIndent()

        val page = client.parseHistoryResponse(body, fallbackAppId = 0L, fallbackPackageName = "com.tencent.mm")
        val update = client.latestHistoryUpdate(page, "com.tencent.mm")
        assertNotNull(update)
        update!!
        assertEquals("com.tencent.mm", update.packageName)
        assertEquals("微信", update.displayName)
        assertEquals("8.0.81", update.versionName)
        assertEquals(3240L, update.versionCode)
        assertEquals(266240000L, update.sizeBytes)
        assertEquals(596157L, update.appId)
        assertEquals("https://dl.wandoujia.com/mm3240.apk?size=266240000&md5=abc", update.downloadUrl)
        assertEquals("1", update.metadata["historical"])

        val resolved = kotlinx.coroutines.runBlocking {
            client.resolveDownload(update, StorePackage("com.tencent.mm", 3200L, "8.0.79"))
        }
        assertTrue(resolved.url.startsWith("https://dl.wandoujia.com/mm3240.apk?size=266240000&md5=abc&seq="))
        assertEquals("abc", resolved.expectedDigest)
    }

    @Test
    fun wandoujiaParsesDetailPayloadIntoStoreUpdate() {
        val client = WandoujiaStoreClient(OkHttpClient())
        val json = Json { ignoreUnknownKeys = true }
        val detail = json.parseToJsonElement(
            """
            {
              "id": 596157,
              "packageName": "com.tencent.mm",
              "name": "微信",
              "versionName": "8.0.81",
              "versionCode": 3240,
              "totalSize": 266240000,
              "size": 260000,
              "iconUrl": "https://img.example/mm.png",
              "downloadUrl": "https://dl.wandoujia.com/mm3240.apk?size=266240000",
              "verDesc": "本次更新<br/>修复已知问题"
            }
            """.trimIndent(),
        ).jsonObject

        val update = client.parseDetailUpdate(detail, fallbackPackageName = "com.tencent.mm")
        assertNotNull(update)
        update!!
        assertEquals("com.tencent.mm", update.packageName)
        assertEquals("微信", update.displayName)
        assertEquals("8.0.81", update.versionName)
        assertEquals(3240L, update.versionCode)
        assertEquals(266240000L, update.sizeBytes)
        assertEquals("https://img.example/mm.png", update.iconUrl)
        assertEquals(596157L, update.appId)
        assertTrue(update.changeLog.contains("修复已知问题"))

        val kibOnly = json.parseToJsonElement(
            """{"id": 7, "packageName": "com.demo", "name": "Demo", "versionName": "1.0", "versionCode": 10, "size": 2048}""",
        ).jsonObject
        val parsed = client.parseDetailUpdate(kibOnly, fallbackPackageName = "com.demo")
        assertNotNull(parsed)
        assertEquals(2048L * 1024L, parsed!!.sizeBytes)
    }

    @Test
    fun wandoujiaParsesSearchAppIdFromCombineResponse() {
        val client = WandoujiaStoreClient(OkHttpClient())
        val body = """
            {
              "state": {"code": 2000000},
              "data": [
                {
                  "service": "search.app.list",
                  "state": {"code": 2000000},
                  "data": {
                    "content": [
                      {"id": 111, "packageName": "com.unrelated.app"},
                      {"id": 596157, "packageName": "com.tencent.mm"}
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals(596157L, client.parseSearchAppId(body, "com.tencent.mm"))
        assertEquals(0L, client.parseSearchAppId(body, "com.missing.app"))
        val failedBody = """
            {
              "state": {"code": 2000000},
              "data": [
                {
                  "service": "search.app.list",
                  "state": {"code": 5000000},
                  "data": {"content": [{"id": 596157, "packageName": "com.tencent.mm"}]}
                }
              ]
            }
        """.trimIndent()
        assertEquals(0L, client.parseSearchAppId(failedBody, "com.tencent.mm"))
    }

    @Test
    fun manualLookupsOnlyQueryEnabledStores() {
        val xiaomi = FakeStoreClient(
            source = StoreSource.XIAOMI,
            update = StoreUpdate(
                packageName = "com.tencent.mm",
                displayName = "微信",
                versionName = "8.0.81",
                versionCode = 3240L,
                sizeBytes = 200_000_000L,
                changeLog = "",
                iconUrl = "",
                source = StoreSource.XIAOMI,
                downloadUrl = "https://xiaomi.example/mm.apk",
            ),
        )
        val vivo = FakeStoreClient(
            source = StoreSource.VIVO,
            update = StoreUpdate(
                packageName = "com.tencent.mm",
                displayName = "微信",
                versionName = "8.0.80",
                versionCode = 3220L,
                sizeBytes = 190_000_000L,
                changeLog = "",
                iconUrl = "",
                source = StoreSource.VIVO,
                downloadUrl = "https://vivo.example/mm.apk",
            ),
        )
        var enabled = setOf(StoreSource.XIAOMI.id)
        val checker = StoreUpdateChecker(
            enabledStoreIdsProvider = { enabled },
            clients = listOf(xiaomi, vivo),
        )
        val installed = StorePackage("com.tencent.mm", 3200L, "8.0.79")

        val found = kotlinx.coroutines.runBlocking { checker.lookupPackage(installed) }
        assertEquals(listOf(StoreSource.XIAOMI), found.map { it.source })
        assertEquals(1, xiaomi.lookupCalls)
        assertEquals(0, vivo.lookupCalls)

        val cached = kotlinx.coroutines.runBlocking { checker.lookupPackage(installed) }
        assertEquals(listOf(StoreSource.XIAOMI), cached.map { it.source })
        assertEquals(1, xiaomi.lookupCalls)
        assertEquals(listOf(StoreSource.XIAOMI), checker.cachedForPackage("com.tencent.mm").map { it.source })

        enabled = setOf(StoreSource.XIAOMI.id, StoreSource.VIVO.id)
        val expanded = kotlinx.coroutines.runBlocking { checker.lookupPackage(installed) }
        assertEquals(listOf(StoreSource.XIAOMI, StoreSource.VIVO), expanded.map { it.source })
        assertEquals(2, xiaomi.lookupCalls)
        assertEquals(1, vivo.lookupCalls)

        enabled = setOf(StoreSource.VIVO.id)
        val history = kotlinx.coroutines.runBlocking {
            checker.lookupHistory(packageName = "com.tencent.mm", installedVersionCode = 3200L)
        }
        assertEquals(listOf(StoreSource.VIVO), history.queriedSources)
        assertEquals(listOf(3220L), history.versions.map { it.versionCode })

        enabled = emptySet()
        assertTrue(kotlinx.coroutines.runBlocking { checker.lookupPackage(installed) }.isEmpty())
        assertTrue(checker.cachedForPackage("com.tencent.mm").isEmpty())
        assertTrue(checker.enabledSources().isEmpty())
    }

    private class FakeStoreClient(
        override val source: StoreSource,
        private val update: StoreUpdate,
    ) : StoreClient {
        var lookupCalls = 0
            private set

        override suspend fun checkUpdates(installed: List<StorePackage>): List<StoreUpdate> = emptyList()

        override suspend fun lookupPackage(installed: StorePackage): StoreUpdate? {
            lookupCalls++
            return update
        }

        override suspend fun resolveDownload(update: StoreUpdate, installed: StorePackage): StoreDownload =
            StoreDownload(url = update.downloadUrl)
    }
}
