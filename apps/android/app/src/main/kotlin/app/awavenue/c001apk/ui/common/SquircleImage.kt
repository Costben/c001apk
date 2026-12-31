package app.awavenue.c001apk.ui.common

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.squircle.SquircleDefaults
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import kotlin.math.roundToInt

/**
 * 单 Pass GPU 超椭圆图片渲染器：
 * 在 Android 13+ 上直接通过 AGSL `RuntimeShader` 将 `BitmapShader` 与 ColorOS 17 精确
 * `|x|^n + |y|^n = R^n` G2 超椭圆 SDF 合并成一次 `drawRect`：
 * - 0 离屏 RenderTarget 显存（无 `CompositingStrategy.Offscreen` / `saveLayer`）
 * - 0 `ClipStack_RenderSwMask` CPU 路径软光栅化
 * - 100% 真实 G2 超椭圆边缘抗锯齿，支持任意透明/渐变背景与所有 `ContentScale`/`Alignment`。
 */
@Composable
fun SquircleBitmapImage(
    bitmap: ImageBitmap,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    alpha: Float = 1f,
    weight: Float = SquircleDefaults.Weight,
) {
    val squircleEnabled = isSquircleEnabled()
    if (cornerRadius > 0.dp && squircleEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val androidBitmap = remember(bitmap) { bitmap.asAndroidBitmap() }
        SquircleAndroidBitmapCanvas(
            bitmap = androidBitmap,
            topStart = cornerRadius,
            topEnd = cornerRadius,
            bottomEnd = cornerRadius,
            bottomStart = cornerRadius,
            modifier = modifier,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alignment = alignment,
            alpha = { alpha },
            weight = weight,
        )
    } else {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alignment = alignment,
            alpha = alpha,
            modifier = if (cornerRadius > 0.dp) {
                modifier.clip(SquircleShape(cornerRadius, squircleEnabled = squircleEnabled, weight = weight))
            } else {
                modifier
            },
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun SquircleAndroidBitmapCanvas(
    bitmap: Bitmap,
    topStart: Dp,
    topEnd: Dp,
    bottomEnd: Dp,
    bottomStart: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    alpha: () -> Float = { 1f },
    weight: Float = SquircleDefaults.Weight,
    colorFilter: ColorFilter? = null,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val rtl = layoutDirection == LayoutDirection.Rtl
    val tlPx = with(density) { sanitizeSquircleCornerPx((if (rtl) topEnd else topStart).toPx()) }
    val trPx = with(density) { sanitizeSquircleCornerPx((if (rtl) topStart else topEnd).toPx()) }
    val brPx = with(density) { sanitizeSquircleCornerPx((if (rtl) bottomStart else bottomEnd).toPx()) }
    val blPx = with(density) { sanitizeSquircleCornerPx((if (rtl) bottomEnd else bottomStart).toPx()) }
    val exponent = sanitizeSquircleExponent(weight)
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        Modifier
    }

    if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
        Canvas(modifier = modifier.then(semanticsModifier)) {}
        return
    }

    val brush = remember(bitmap, contentScale, alignment, layoutDirection, tlPx, trPx, brPx, blPx, exponent) {
        SquircleBitmapShaderBrush(
            bitmap = bitmap,
            contentScale = contentScale,
            alignment = alignment,
            layoutDirection = layoutDirection,
            cornerPx = floatArrayOf(tlPx, trPx, brPx, blPx),
            exponent = exponent,
        )
    }

    Canvas(modifier = modifier.then(semanticsModifier)) {
        // Reading the crossfade here invalidates just the draw node for each animation frame.
        val opacity = alpha()
        if (bitmap.isRecycled || size.width <= 0f || size.height <= 0f || opacity <= 0f) return@Canvas
        drawRect(brush = brush, alpha = opacity, colorFilter = colorFilter)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class SquircleBitmapShaderBrush(
    private val bitmap: Bitmap,
    private val contentScale: ContentScale,
    private val alignment: Alignment,
    private val layoutDirection: LayoutDirection,
    private val cornerPx: FloatArray,
    private val exponent: Float,
) : ShaderBrush() {
    private val runtimeShader = RuntimeShader(SQUIRCLE_IMAGE_SHADER)
    // Avoid TileMode.DECAL (which can render black on some drivers) and sample bilinearly
    // since BitmapShader inside RuntimeShader defaults to nearest-neighbor.
    private val bitmapShader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        filterMode = BitmapShader.FILTER_MODE_LINEAR
    }
    private val matrix = Matrix()
    private val effectiveSizes = FloatArray(4)
    private val blendWeights = FloatArray(4)

    override fun createShader(size: androidx.compose.ui.geometry.Size): Shader {
        val placement = if (bitmap.isRecycled) {
            null
        } else {
            resolveSquircleImagePlacement(
                bitmapWidth = bitmap.width,
                bitmapHeight = bitmap.height,
                targetWidth = size.width,
                targetHeight = size.height,
                contentScale = contentScale,
                alignment = alignment,
                layoutDirection = layoutDirection,
            )
        }
        matrix.reset()
        if (placement == null) {
            bitmapShader.setLocalMatrix(matrix)
            runtimeShader.setFloatUniform("contentBounds", 0f, 0f, 0f, 0f)
        } else {
            matrix.setScale(placement.scaleX, placement.scaleY)
            matrix.postTranslate(placement.left, placement.top)
            bitmapShader.setLocalMatrix(matrix)
            runtimeShader.setFloatUniform(
                "contentBounds",
                placement.left,
                placement.top,
                placement.right,
                placement.bottom,
            )
        }

        val halfMin = minOf(size.width, size.height) * 0.5f
        for (i in 0..3) {
            val tile = cornerPx[i]
            effectiveSizes[i] = tile.coerceIn(0f, halfMin)
            blendWeights[i] = circleBlendWeight(tile, halfMin)
        }

        runtimeShader.setInputShader("image", bitmapShader)
        runtimeShader.setFloatUniform("size", size.width, size.height)
        runtimeShader.setFloatUniform("cornerSizes", effectiveSizes)
        runtimeShader.setFloatUniform("blendWeights", blendWeights)
        runtimeShader.setFloatUniform("exponent", exponent)
        return runtimeShader
    }
}

internal data class SquircleImagePlacement(
    val scaleX: Float,
    val scaleY: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal fun resolveSquircleImagePlacement(
    bitmapWidth: Int,
    bitmapHeight: Int,
    targetWidth: Float,
    targetHeight: Float,
    contentScale: ContentScale,
    alignment: Alignment,
    layoutDirection: LayoutDirection,
): SquircleImagePlacement? {
    if (
        bitmapWidth <= 0 ||
        bitmapHeight <= 0 ||
        !targetWidth.isFinite() ||
        !targetHeight.isFinite() ||
        targetWidth <= 0f ||
        targetHeight <= 0f
    ) {
        return null
    }
    val bw = bitmapWidth.toFloat()
    val bh = bitmapHeight.toFloat()
    val scale = contentScale.computeScaleFactor(
        srcSize = androidx.compose.ui.geometry.Size(bw, bh),
        dstSize = androidx.compose.ui.geometry.Size(targetWidth, targetHeight),
    )
    if (
        !scale.scaleX.isFinite() ||
        !scale.scaleY.isFinite() ||
        scale.scaleX <= 0f ||
        scale.scaleY <= 0f
    ) {
        return null
    }
    val scaledW = bw * scale.scaleX
    val scaledH = bh * scale.scaleY
    if (!scaledW.isFinite() || !scaledH.isFinite()) return null
    val offset = alignment.align(
        size = IntSize(scaledW.roundToInt(), scaledH.roundToInt()),
        space = IntSize(targetWidth.roundToInt(), targetHeight.roundToInt()),
        layoutDirection = layoutDirection,
    )
    val left = offset.x.toFloat()
    val top = offset.y.toFloat()
    return SquircleImagePlacement(
        scaleX = scale.scaleX,
        scaleY = scale.scaleY,
        left = left,
        top = top,
        right = left + scaledW,
        bottom = top + scaledH,
    )
}

internal fun sanitizeSquircleCornerPx(radiusPx: Float): Float =
    if (radiusPx.isFinite()) radiusPx.coerceAtLeast(0f) else 0f

internal fun sanitizeSquircleExponent(weight: Float): Float =
    (if (weight.isFinite()) weight else SquircleDefaults.Weight).coerceAtLeast(2f)

private const val CIRCLE_BLEND_START = 0.7853982f // pi / 4

internal fun circleBlendWeight(tile: Float, halfMin: Float): Float {
    val threshold = halfMin * CIRCLE_BLEND_START
    val range = halfMin - threshold
    return if (range <= 0f) 1f else ((tile - threshold) / range).coerceIn(0f, 1f)
}

internal const val SQUIRCLE_IMAGE_SHADER = """
uniform shader image;
uniform float2 size;
uniform float4 contentBounds;
uniform float4 cornerSizes;
uniform float4 blendWeights;
uniform float exponent;

half4 main(float2 coord) {
    // Replicate decal clipping manually so TileMode.CLAMP never smears edge pixels in Fit/Inside.
    if (coord.x < contentBounds.x || coord.x >= contentBounds.z ||
        coord.y < contentBounds.y || coord.y >= contentBounds.w) {
        return half4(0.0);
    }
    half4 color = image.eval(coord);
    float dxL = coord.x;
    float dxR = size.x - coord.x;
    float dyT = coord.y;
    float dyB = size.y - coord.y;
    bool left = dxL < dxR;
    bool top = dyT < dyB;
    float dx = left ? dxL : dxR;
    float dy = top ? dyT : dyB;
    float cornerSize = top
        ? (left ? cornerSizes.x : cornerSizes.y)
        : (left ? cornerSizes.w : cornerSizes.z);
    if (cornerSize <= 0.0 || dx >= cornerSize || dy >= cornerSize) {
        return color;
    }
    float blendWeight = top
        ? (left ? blendWeights.x : blendWeights.y)
        : (left ? blendWeights.w : blendWeights.z);
    float qx = cornerSize - dx;
    float qy = cornerSize - dy;
    float nx = max(qx, 0.0) / cornerSize;
    float ny = max(qy, 0.0) / cornerSize;
    float snx = max(nx, 1e-6);
    float sny = max(ny, 1e-6);
    float px = nx > 0.0 ? pow(snx, exponent) : 0.0;
    float py = ny > 0.0 ? pow(sny, exponent) : 0.0;
    float gx = nx > 0.0 ? exponent * pow(snx, exponent - 1.0) : 0.0;
    float gy = ny > 0.0 ? exponent * pow(sny, exponent - 1.0) : 0.0;
    float gradLen = max(length(float2(gx, gy)), 1e-5);
    float squircleSdf = ((px + py - 1.0) / gradLen) * cornerSize;
    float circleSdf = length(float2(qx, qy)) - cornerSize;
    float dist = mix(squircleSdf, circleSdf, blendWeight);
    return color * half(1.0 - smoothstep(-0.5, 0.5, dist));
}
"""
