package app.awavenue.c001apk.ui.image

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageHdrTest {
    @Test
    fun detectsCoolapkHdrUrlTags() {
        assertTrue("https://image.coolapk.com/feed/2026/1213/23/2449947_91fb65cb_7181_8488_435-uhdr@1272x2772.jpg".isHdrImageUrl())
        assertTrue("http://image.coolapk.com/feed/2026/1211/14/2171414_04A39E10_1549_1811_192-xhdr@1320x2760.jpg".isHdrImageUrl())
        assertTrue("https://image.coolapk.com/feed/2026/1215/00/460649_5f3acb4e_5470_9935_778-livepic-uhdr@2494x3325.jpg".isHdrImageUrl())
        assertTrue("http://image.coolapk.com/feed/2026/1216/20/42098748_53E7D766_5002_9254_588-livepic-xhdr@2494x3325.jpg".isHdrImageUrl())
        assertTrue("https://image.coolapk.com/feed/x-hdr.jpg?t=1".isHdrImageUrl())
        assertTrue("https://image.coolapk.com/feed/x-UHDR.s.jpg".isHdrImageUrl())
    }

    @Test
    fun ignoresNonHdrUrls() {
        assertFalse("".isHdrImageUrl())
        assertFalse("https://image.coolapk.com/feed/2026/1213/23/2449947_91fb65cb@1272x2772.jpg".isHdrImageUrl())
        assertFalse("https://image.coolapk.com/feed/2026/1215/00/460649-livepic@2494x3325.jpg".isHdrImageUrl())
        assertFalse("https://example.com/hdr-gallery/normal.jpg".isHdrImageUrl())
    }
}
