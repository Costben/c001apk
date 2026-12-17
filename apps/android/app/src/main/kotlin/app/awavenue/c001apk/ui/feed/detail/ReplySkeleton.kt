package app.awavenue.c001apk.ui.feed.detail

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
): Modifier = clip(shape).drawBehind {
    val bandWidth = 140.dp.toPx()
    val travel = 480.dp.toPx()
    val startX = -bandWidth + progress.value * travel
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(colors.first, colors.second, colors.first),
            start = Offset(startX, 0f),
            end = Offset(startX + bandWidth, 54.dp.toPx()),
        ),
    )
}

/**
 * 单条评论骨架项：头像 30dp 与 `ReplyCard` 对齐，保留用户名、正文、楼中楼预览及底部时间/操作条。
 */
@Composable
internal fun ReplySkeletonRow(
    spec: ReplySkeletonSpec,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
    modifier: Modifier = Modifier,
) {
    val nestedBg = COUITheme.colorScheme.surfaceContainer
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .replyShimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(spec.nameFraction)
                        .height(12.dp)
                        .replyShimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            }
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                spec.lines.forEach { lineFraction ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(lineFraction)
                            .height(12.dp)
                            .replyShimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
            if (spec.showNestedPreview) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .squircleBackground(nestedBg, 10.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(10.dp)
                            .replyShimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.52f)
                            .height(10.dp)
                            .replyShimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(10.dp)
                        .replyShimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
                Spacer(Modifier.weight(1f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .replyShimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .replyShimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
        }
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
    if (!crossfading) {
        content()
        return
    }
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = revealAlpha().coerceIn(0f, 1f) },
        ) {
            content()
        }
        if (skeletonSpec != null && shimmerProgress != null && shimmerColors != null) {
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
