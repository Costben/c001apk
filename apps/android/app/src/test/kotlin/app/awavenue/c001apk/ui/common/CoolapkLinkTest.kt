package app.awavenue.c001apk.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoolapkLinkTest {
    @Test
    fun stripsHostFromCoolmarketDeepLinks() {
        assertEquals("/feed/75144331", coolapkPath("coolmarket://feed/75144331"))
        assertEquals("/feed/75144331", coolapkPath("coolmarket://www.coolapk.com/feed/75144331"))
        assertEquals("/feed/75144331", coolapkPath("coolmarket://www.coolapk1s.com/feed/75144331"))
        assertEquals("/feed/75144331", coolapkPath("coolmarket://com.coolapk.market/feed/75144331"))
        assertEquals(
            "/feed/75144331?shareKey=abc&rid=12",
            coolapkPath("coolmarket://www.coolapk.com/feed/75144331?shareKey=abc&rid=12"),
        )
        assertEquals(
            "/search?searchValue=coui",
            coolapkPath("coolmarket://com.coolapk.market/search?searchValue=coui"),
        )
        assertEquals("/", coolapkPath("coolmarket://www.coolapk.com"))
    }

    @Test
    fun extractsPathFromWebsiteAndMirrorLinks() {
        assertEquals("/feed/75144331", coolapkPath("https://www.coolapk.com/feed/75144331"))
        assertEquals("/feed/75144331", coolapkPath("https://www.coolapk1s.com/feed/75144331"))
        assertEquals("/feed/75144331", coolapkPath("//www.coolapk.com/feed/75144331"))
        assertEquals(
            "/u/12345?tab=feed",
            coolapkPath("https://coolapk1s.com/u/12345?tab=feed"),
        )
    }

    @Test
    fun normalizesExternalWebUrls() {
        assertEquals("https://example.com/a", externalWebUrl("https://example.com/a"))
        assertEquals("HTTPS://example.com/a", externalWebUrl("HTTPS://example.com/a"))
        assertEquals("https://example.com/a", externalWebUrl("//example.com/a"))
        assertNull(externalWebUrl("//"))
        assertNull(externalWebUrl("/feed/123"))
        assertNull(externalWebUrl("fleamarket://2.taobao.com/item.htm?id=1"))
    }

    @Test
    fun recognizesExternalAppSchemesAndBlocksUnsafeOnes() {
        assertTrue(isExternalAppScheme("fleamarket://2.taobao.com/item.htm?id=1"))
        assertTrue(isExternalAppScheme("taobao://item.taobao.com/item.htm?id=1"))
        assertTrue(isExternalAppScheme("mailto:test@example.com"))
        assertTrue(isExternalAppScheme("tel:10086"))

        assertFalse(isExternalAppScheme("https://example.com"))
        assertFalse(isExternalAppScheme("coolmarket://www.coolapk.com/unknown"))
        assertFalse(isExternalAppScheme("file:///etc/hosts"))
        assertFalse(isExternalAppScheme("content://media/external/images/1"))
        assertFalse(isExternalAppScheme("javascript:alert(1)"))
        assertFalse(isExternalAppScheme("/page?url=https://example.com"))
    }
}
