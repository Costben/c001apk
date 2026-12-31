package app.awavenue.c001apk.ui.feed.detail

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.squircle.squircleBackground
import io.github.suqi8.coui.kmp.theme.COUITheme

/**
 * 评论区骨架占位参数（对齐 Cobo COUI 微博详情页评论骨架风格）。
 */
internal data class ReplySkeletonSpec(
    val nameFraction: Float,
    val lines: List<Float>,
    val showNestedPreview: Boolean = false,
)

internal val DetailReplySkeletonSpecs = listOf(
    ReplySkeletonSpec(nameFraction = 0.28f, lines = listOf(0.92f, 0.64f), showNestedPreview = true),
    ReplySkeletonSpec(nameFraction = 0.34f, lines = listOf(0.86f, 0.48f)),
    ReplySkeletonSpec(nameFraction = 0.24f, lines = listOf(0.74f)),
    ReplySkeletonSpec(nameFraction = 0.38f, lines = listOf(0.94f, 0.88f, 0.42f)),
    ReplySkeletonSpec(nameFraction = 0.30f, lines = listOf(0.80f, 0.54f)),
)

internal const val ReplyRevealDurationMs = 240

@Composable
internal fun rememberReplyShimmerProgress(): State<Float> {
    val transition = rememberInfiniteTransition(label = "reply_skeleton_shimmer")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "reply_skeleton_shimmer_progress",
    )
}

@Composable
internal fun rememberReplyShimmerColors(): Pair<Color, Color> {
    val scheme = COUITheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    return remember(scheme.onSurface, dark) {
        val base = scheme.onSurface.copy(alpha = if (dark) 0.08f else 0.065f)
        val highlight = scheme.onSurface.copy(alpha = if (dark) 0.165f else 0.025f)
        base to highlight
    }
}

internal fun Modifier.replyShimmerPlaceholder(
    shape: Shape,
    progress: State<Float>,
    colors: Pair<Color, Color>,
): Modifier = clip(shape).drawWithCache {
    val bandWidth = 140.dp.toPx()
    val travel = 480.dp.toPx()
    val band = Brush.linearGradient(
        colors = listOf(colors.first, colors.second, colors.first),
        start = Offset.Zero,
        end = Offset(bandWidth, 54.dp.toPx()),
    )
    onDrawBehind {
        val startX = -bandWidth + progress.value * travel
        // Move the same gradient through the fixed clip without rebuilding a shader per frame.
        translate(left = startX) {
            drawRect(brush = band, topLeft = Offset(-startX, 0f), size = size)
        }
    }
}

/**
 * 单条评论骨架项：头像 30dp 与 `ReplyCard` 对齐，保留用户名、正文、楼中楼预览及底部时间/操作条。
 * 通过单节点 `drawWithCache` 批量绘制胶囊占位，避免首帧创建数十个子 LayoutNode 与 `clip(CircleShape)` RenderNode。
 */
@Composable
internal fun ReplySkeletonRow(
    spec: ReplySkeletonSpec,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
    modifier: Modifier = Modifier,
) {
    val nestedBg = COUITheme.colorScheme.surfaceContainer
    val lineCount = spec.lines.size
    val linesHeight = (lineCount * 12 + (lineCount - 1).coerceAtLeast(0) * 7).dp
    val nestedTopInCol = 18.dp + 6.dp + linesHeight + 8.dp
    val nestedTotal = if (spec.showNestedPreview) 8.dp + 42.dp else 0.dp
    val contentHeight = maxOf(30.dp, 18.dp + 6.dp + linesHeight + nestedTotal + 8.dp + 16.dp)
    val rowHeight = 24.dp + contentHeight

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight)
            .drawWithCache {
                val bandWidth = 140.dp.toPx()
                val travel = 480.dp.toPx()
                val band = Brush.linearGradient(
                    colors = listOf(shimmerColors.first, shimmerColors.second, shimmerColors.first),
                    start = Offset.Zero,
                    end = Offset(bandWidth, 54.dp.toPx()),
                )
                val padX = 16.dp.toPx()
                val padY = 12.dp.toPx()
                val avatarSize = 30.dp.toPx()
                val colX = padX + avatarSize + 10.dp.toPx()
                val colW = (size.width - colX - padX).coerceAtLeast(0f)
                val pillH = 12.dp.toPx()
                val lineStep = 19.dp.toPx()
                val nameTop = padY + 3.dp.toPx()
                val linesStartTop = padY + 24.dp.toPx()
                val nestedPadX = 10.dp.toPx()
                val nestedPillH = 10.dp.toPx()
                val nestedTopPx = padY + nestedTopInCol.toPx()
                val afterNestedTop = if (spec.showNestedPreview) {
                    nestedTopPx + 42.dp.toPx()
                } else {
                    padY + (24.dp + linesHeight).toPx()
                }
                val footerTop = afterNestedTop + 8.dp.toPx()
                val timeW = 56.dp.toPx()
                val timeH = 10.dp.toPx()
                val iconSize = 14.dp.toPx()
                val iconGap = 18.dp.toPx()

                onDrawWithContent {
                    // Draw optional nested squircle container child first, then paint shimmer pills over it.
                    drawContent()
                    val startX = -bandWidth + shimmerProgress.value * travel
                    drawShimmerPill(band, startX, padX, padY, avatarSize, avatarSize)
                    drawShimmerPill(band, startX, colX, nameTop, colW * spec.nameFraction, pillH)
                    spec.lines.forEachIndexed { i, fraction ->
                        drawShimmerPill(band, startX, colX, linesStartTop + i * lineStep, colW * fraction, pillH)
                    }
                    if (spec.showNestedPreview) {
                        val innerW = (colW - nestedPadX * 2f).coerceAtLeast(0f)
                        val innerX = colX + nestedPadX
                        drawShimmerPill(band, startX, innerX, nestedTopPx + 8.dp.toPx(), innerW * 0.76f, nestedPillH)
                        drawShimmerPill(band, startX, innerX, nestedTopPx + 24.dp.toPx(), innerW * 0.52f, nestedPillH)
                    }
                    drawShimmerPill(band, startX, colX, footerTop + 3.dp.toPx(), timeW, timeH)
                    val iconTop = footerTop + 1.dp.toPx()
                    val icon2X = colX + colW - iconSize
                    val icon1X = icon2X - iconGap - iconSize
                    if (icon1X >= colX) {
                        drawShimmerPill(band, startX, icon1X, iconTop, iconSize, iconSize)
                    }
                    if (icon2X >= colX) {
                        drawShimmerPill(band, startX, icon2X, iconTop, iconSize, iconSize)
                    }
                }
            },
    ) {
        if (spec.showNestedPreview) {
            Box(
                modifier = Modifier
                    .padding(start = 56.dp, top = 12.dp + nestedTopInCol, end = 16.dp)
                    .fillMaxWidth()
                    .height(42.dp)
                    .squircleBackground(nestedBg, 10.dp),
            )
        }
    }
}

private fun DrawScope.drawShimmerPill(
    band: Brush,
    startX: Float,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
) {
    if (width <= 0f || height <= 0f) return
    val r = minOf(width, height) * 0.5f
    translate(left = left + startX, top = top) {
        drawRoundRect(
            brush = band,
            topLeft = Offset(-startX, 0f),
            size = Size(width, height),
            cornerRadius = CornerRadius(r, r),
        )
    }
}

/**
 * 骨架切换真实评论时的交叉溶解容器：骨架 1→0 淡出，真实评论 0→1 淡入，消除评论闪现感。
 */
@Composable
internal fun ReplyRevealCrossfadeContainer(
    crossfading: Boolean,
    revealAlpha: () -> Float,
    skeletonSpec: ReplySkeletonSpec?,
    shimmerProgress: State<Float>?,
    shimmerColors: Pair<Color, Color>?,
    content: @Composable () -> Unit,
) {
    // Keep the same composition slot when the reveal finishes. Moving content out of this Box
    // would discard the reply's remembered text, image and interaction state after 240 ms.
    Box(Modifier.fillMaxWidth()) {
        val row = Modifier.fillMaxWidth()
        Box(if (crossfading) row.graphicsLayer { alpha = revealAlpha().coerceIn(0f, 1f) } else row) {
            content()
        }
        if (crossfading && skeletonSpec != null && shimmerProgress != null && shimmerColors != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clipToBounds()
                    .graphicsLayer { alpha = (1f - revealAlpha()).coerceIn(0f, 1f) },
                contentAlignment = Alignment.TopStart,
            ) {
                ReplySkeletonRow(
                    spec = skeletonSpec,
                    shimmerProgress = shimmerProgress,
                    shimmerColors = shimmerColors,
                    modifier = Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true),
                )
            }
        }
    }
}

/**
 * 当真实评论条数少于骨架条数（或评论为空）时，将多余骨架原位淡出（1→0），避免突兀消失。
 */
@Composable
internal fun ReplySkeletonFadeOutStack(
    specs: List<ReplySkeletonSpec>,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
    alphaProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    if (specs.isEmpty()) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = alphaProvider().coerceIn(0f, 1f) },
    ) {
        specs.forEach { spec ->
            ReplySkeletonRow(
                spec = spec,
                shimmerProgress = shimmerProgress,
                shimmerColors = shimmerColors,
            )
        }
    }
}
