package app.awavenue.c001apk.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlatformLinkTest {
    @Test
    fun resolvesBrowserTargetsByUrlKind() {
        assertNull(resolveBrowserUrl(""))
        assertNull(resolveBrowserUrl("   "))
        assertNull(resolveBrowserUrl("//"))
        assertEquals("https://example.com/a", resolveBrowserUrl("https://example.com/a"))
        assertEquals("HTTPS://example.com/a", resolveBrowserUrl("HTTPS://example.com/a"))
        assertEquals("https://example.com/a", resolveBrowserUrl("//example.com/a"))
        assertEquals("fleamarket://2.taobao.com/item.htm?id=1", resolveBrowserUrl("fleamarket://2.taobao.com/item.htm?id=1"))
        assertEquals("mailto:test@example.com", resolveBrowserUrl("mailto:test@example.com"))
        assertEquals("tel:10086", resolveBrowserUrl("tel:10086"))
        assertEquals("https://www.coolapk.com/feed/123", resolveBrowserUrl("/feed/123"))
        assertEquals("https://www.coolapk.com/feed/123", resolveBrowserUrl("feed/123"))
        assertEquals(
            "https://www.coolapk.com/page?url=https://example.com",
            resolveBrowserUrl("/page?url=https://example.com"),
        )
    }

    @Test
    fun fallsBackToHttpsOnlyForWebHostSchemes() {
        assertEquals(
            "https://2.taobao.com/item.htm?id=123",
            fallbackHttpsUrl("fleamarket://2.taobao.com/item.htm?id=123"),
        )
        assertEquals(
            "https://item.taobao.com/item.htm?id=123",
            fallbackHttpsUrl("taobao://item.taobao.com/item.htm?id=123"),
        )

        assertNull(fallbackHttpsUrl("https://example.com/a"))
        assertNull(fallbackHttpsUrl("HTTPS://example.com/a"))
        assertNull(fallbackHttpsUrl("bilibili://video/BV1xx411c7mD"))
        assertNull(fallbackHttpsUrl("zhihu://question/12345"))
        assertNull(fallbackHttpsUrl("weixin://dl/business/?t=abc"))
        assertNull(fallbackHttpsUrl("mailto:test@example.com"))
        assertNull(fallbackHttpsUrl("tel:10086"))
        assertNull(fallbackHttpsUrl("intent://scan/#Intent;scheme=zxing;end"))
        assertNull(fallbackHttpsUrl("coolmarket://www.coolapk.com/feed/123"))
    }

    @Test
    fun rewritesKnownXianyuHostsAndLeavesShortLinksAlone() {
        assertEquals(
            "fleamarket://2.taobao.com/item.htm?id=123",
            xianyuAppSchemeUrl("https://2.taobao.com/item.htm?id=123"),
        )
        assertEquals(
            "fleamarket://h5.m.goofish.com/item?id=123",
            xianyuAppSchemeUrl("HTTPS://h5.m.goofish.com/item?id=123"),
        )
        assertEquals(
            "fleamarket://market.m.taobao.com/app/idleFish-F2e/widle-taobao-rax/page-detail?id=123",
            xianyuAppSchemeUrl("https://market.m.taobao.com/app/idleFish-F2e/widle-taobao-rax/page-detail?id=123"),
        )
        assertEquals(
            "fleamarket://2.taobao.com/item.htm?id=123",
            xianyuAppSchemeUrl("fleamarket://2.taobao.com/item.htm?id=123"),
        )
        assertNull(xianyuAppSchemeUrl("https://m.tb.cn/h.abc123"))
        assertNull(xianyuAppSchemeUrl("https://example.com/item/123"))
    }
}
