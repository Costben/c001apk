package app.awavenue.c001apk.ui.common

import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.LayoutDirection
import io.github.suqi8.coui.kmp.squircle.SquircleDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SquircleImageTest {
    @Test
    fun shaderUsesClampSafeSmoothstepAndBoundsGuard() {
        assertFalse(SQUIRCLE_IMAGE_SHADER.contains("smoothstep(0.5, -0.5"))
        assertTrue(SQUIRCLE_IMAGE_SHADER.contains("1.0 - smoothstep(-0.5, 0.5, dist)"))
        assertTrue(SQUIRCLE_IMAGE_SHADER.contains("uniform float4 contentBounds;"))
        val boundsGuardIndex = SQUIRCLE_IMAGE_SHADER.indexOf("contentBounds.x")
        val sampleIndex = SQUIRCLE_IMAGE_SHADER.indexOf("image.eval(coord)")
        assertTrue(boundsGuardIndex in 0 until sampleIndex)
    }

    @Test
    fun resolvesCropPlacementCoveringTarget() {
        val placement = resolveSquircleImagePlacement(
            bitmapWidth = 1000,
            bitmapHeight = 500,
            targetWidth = 100f,
            targetHeight = 100f,
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            layoutDirection = LayoutDirection.Ltr,
        )
        assertNotNull(placement)
        placement!!
        assertEquals(0.2f, placement.scaleX, 1e-4f)
        assertEquals(0.2f, placement.scaleY, 1e-4f)
        assertEquals(-50f, placement.left, 1e-4f)
        assertEquals(0f, placement.top, 1e-4f)
        assertEquals(150f, placement.right, 1e-4f)
        assertEquals(100f, placement.bottom, 1e-4f)
    }

    @Test
    fun resolvesFitPlacementWithinBounds() {
        val placement = resolveSquircleImagePlacement(
            bitmapWidth = 1000,
            bitmapHeight = 500,
            targetWidth = 100f,
            targetHeight = 100f,
            contentScale = ContentScale.Fit,
            alignment = Alignment.Center,
            layoutDirection = LayoutDirection.Ltr,
        )
        assertNotNull(placement)
        placement!!
        assertEquals(0.1f, placement.scaleX, 1e-4f)
        assertEquals(0.1f, placement.scaleY, 1e-4f)
        assertEquals(0f, placement.left, 1e-4f)
        assertEquals(25f, placement.top, 1e-4f)
        assertEquals(100f, placement.right, 1e-4f)
        assertEquals(75f, placement.bottom, 1e-4f)
    }

    @Test
    fun resolvesTopAlignedLongImagePlacement() {
        val placement = resolveSquircleImagePlacement(
            bitmapWidth = 500,
            bitmapHeight = 2000,
            targetWidth = 100f,
            targetHeight = 200f,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            layoutDirection = LayoutDirection.Ltr,
        )
        assertNotNull(placement)
        placement!!
        assertEquals(0f, placement.left, 1e-4f)
        assertEquals(0f, placement.top, 1e-4f)
        assertEquals(100f, placement.right, 1e-4f)
        assertEquals(400f, placement.bottom, 1e-4f)
    }

    @Test
    fun rejectsInvalidDimensionsForPlacement() {
        assertNull(
            resolveSquircleImagePlacement(
                bitmapWidth = 0,
                bitmapHeight = 100,
                targetWidth = 100f,
                targetHeight = 100f,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                layoutDirection = LayoutDirection.Ltr,
            ),
        )
        assertNull(
            resolveSquircleImagePlacement(
                bitmapWidth = 100,
                bitmapHeight = 100,
                targetWidth = Float.NaN,
                targetHeight = 100f,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                layoutDirection = LayoutDirection.Ltr,
            ),
        )
        assertNull(
            resolveSquircleImagePlacement(
                bitmapWidth = 100,
                bitmapHeight = 100,
                targetWidth = 100f,
                targetHeight = Float.POSITIVE_INFINITY,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                layoutDirection = LayoutDirection.Ltr,
            ),
        )
    }

    @Test
    fun sanitizesCornerRadiusExponentAndBlendWeight() {
        assertEquals(0f, sanitizeSquircleCornerPx(-4f), 1e-5f)
        assertEquals(0f, sanitizeSquircleCornerPx(Float.NaN), 1e-5f)
        assertEquals(0f, sanitizeSquircleCornerPx(Float.POSITIVE_INFINITY), 1e-5f)
        assertEquals(12f, sanitizeSquircleCornerPx(12f), 1e-5f)

        assertEquals(2f, sanitizeSquircleExponent(1f), 1e-5f)
        assertEquals(SquircleDefaults.Weight, sanitizeSquircleExponent(Float.NaN), 1e-5f)
        assertEquals(SquircleDefaults.Weight, sanitizeSquircleExponent(Float.POSITIVE_INFINITY), 1e-5f)
        assertEquals(3f, sanitizeSquircleExponent(3f), 1e-5f)

        assertEquals(0f, circleBlendWeight(0f, 50f), 1e-5f)
        assertEquals(1f, circleBlendWeight(50f, 50f), 1e-5f)
        assertEquals(1f, circleBlendWeight(10f, 0f), 1e-5f)
    }
}
