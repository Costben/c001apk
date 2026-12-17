package app.awavenue.c001apk.ui.common

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled

/**
 * Shared factory for COUI's smooth-corner [SquircleShape] so every card, chip, image frame and
 * tile uses the library's continuous-curvature geometry (and degrades to a plain rounded rectangle
 * when the system squircle setting is off).
 *
 * For scrolling images and solid containers, prefer [NetworkImage]`(cornerRadius = ...)`,
 * [SquircleBitmapImage], `squircleBackground`, or `squircleSurface` so corners are rendered on
 * GPU via SDF shaders with zero offscreen layers and zero `ClipStack_RenderSwMask` CPU masks.
 */
@Composable
fun rememberSquircleShape(cornerRadius: Dp): CornerBasedShape {
    val enabled = isSquircleEnabled()
    return remember(cornerRadius, enabled) {
        SquircleShape(cornerRadius = cornerRadius, squircleEnabled = enabled)
    }
}

/** Per-corner overload of [rememberSquircleShape], ordered like `RoundedCornerShape`. */
@Composable
fun rememberSquircleShape(
    topStart: Dp = 0.dp,
    topEnd: Dp = 0.dp,
    bottomEnd: Dp = 0.dp,
    bottomStart: Dp = 0.dp,
): CornerBasedShape {
    val enabled = isSquircleEnabled()
    return remember(topStart, topEnd, bottomEnd, bottomStart, enabled) {
        SquircleShape(
            topStart = topStart,
            topEnd = topEnd,
            bottomEnd = bottomEnd,
            bottomStart = bottomStart,
            squircleEnabled = enabled,
        )
    }
}

/**
 * Continuous-curvature capsule [Shape] for pill buttons, counters, and full-radius chips.
 * Replaces `CircleShape` on horizontal pills so their arcs follow ColorOS 17's segment capsule
 * curve instead of a plain semicircle.
 */
@Composable
fun rememberCapsuleShape(): Shape {
    val enabled = isSquircleEnabled()
    return remember(enabled) { CapsuleOutlineShape(squircleEnabled = enabled) }
}
