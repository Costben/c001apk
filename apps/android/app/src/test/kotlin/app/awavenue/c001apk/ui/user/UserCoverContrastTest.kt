package app.awavenue.c001apk.ui.user

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserCoverContrastTest {

    @Test
    fun darkCoverTopBandRequestsWhiteStatusBarIcons() {
        val dark = isCoverCropBandDark(
            width = 120,
            height = 200,
            pixelAt = { _, _ -> 0xFF28183A.toInt() },
            containerWidthPx = 1080f,
            containerHeightPx = 800f,
            bandTopPx = 0f,
            bandBottomPx = 120f,
        )
        assertTrue(dark)
    }

    @Test
    fun brightWhiteCoverTopBandStaysLightAfterTopScrim() {
        val dark = isCoverCropBandDark(
            width = 120,
            height = 200,
            pixelAt = { _, _ -> 0xFFFFFFFF.toInt() },
            containerWidthPx = 1080f,
            containerHeightPx = 800f,
            bandTopPx = 0f,
            bandBottomPx = 120f,
        )
        assertFalse(dark)
    }

    @Test
    fun cropsCenteredCoverBandBeforeSamplingStatusBarStrip() {
        // Wide image centered-cropped to portrait: only the middle x-slice sits under the status bar.
        // Left/right edges are pure white, center strip is black.
        val dark = isCoverCropBandDark(
            width = 400,
            height = 100,
            pixelAt = { x, _ -> if (x in 150..250) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() },
            containerWidthPx = 100f,
            containerHeightPx = 100f,
            bandTopPx = 0f,
            bandBottomPx = 20f,
        )
        assertTrue(dark)
    }

    @Test
    fun transparentPngPixelsCompositeOverDarkPlaceholder() {
        val dark = isCoverCropBandDark(
            width = 100,
            height = 100,
            pixelAt = { _, _ -> 0x00FFFFFF },
            containerWidthPx = 100f,
            containerHeightPx = 100f,
            bandTopPx = 0f,
            bandBottomPx = 20f,
        )
        assertTrue(dark)
    }
}
