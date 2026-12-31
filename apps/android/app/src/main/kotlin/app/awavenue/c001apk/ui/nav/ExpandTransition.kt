package app.awavenue.c001apk.ui.nav

import android.graphics.RuntimeShader
import android.os.Build
import android.view.RoundedCorner
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.awavenue.c001apk.ui.common.circleBlendWeight
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.squircle.SquircleDefaults
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.addSquircleRect
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.calculateCardExpandCornerBlend
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The element a pushed route grows out of, and shrinks back into when it is popped. It follows the
 * element's live position and keeps a live copy of its drawing, so the page starts out as exactly
 * what was tapped — pressed tint included.
 */
@Stable
class ExpandOrigin internal constructor(internal val layer: GraphicsLayer) {
    internal var cornerRadius: Dp = 0.dp
    internal var color: Color = Color.Transparent
    internal var coordinates: LayoutCoordinates? = null

    /**
     * The list this row lives in, when it lives in a [LazyColumn]. A return scrolls it by the few
     * pixels needed to bring the row's top below the app bar, so the header is not left hidden.
     */
    internal var listState: LazyListState? = null

    /** The staggered grid this row lives in during wide-screen waterfall mode. */
    internal var staggeredGridState: LazyStaggeredGridState? = null

    /** Identifies the row across compositions, so a rebuilt page can find the one that returned. */
    internal var rowKey: Any? = null

    /**
     * The page the row lives on. A row key is only unique within its own list: the author's profile
     * lists the very post whose detail page is still stacked above it, and matching on the key alone
     * hid that card there too, leaving its slot as a blank with the card's height.
     */
    internal var page: BackStackEntry? = null

    /** False once the element is gone, e.g. its list item was recycled or its screen disposed. */
    internal val isAvailable: Boolean
        get() = coordinates?.isAttached == true && !layer.isReleased

    /**
     * The element's bounds the last time they could be read. Pushing a page over the one that owns
     * the element disposes that page, which detaches the element; freezing its position here lets a
     * pop still shrink into where it was instead of falling back to a plain slide.
     */
    internal var lastBounds: Rect? = null

    /** Whether a page can still grow out of, or shrink back into, this element. */
    internal val hasBounds: Boolean
        get() = isAvailable || lastBounds != null

    /**
     * A still of the element, taken once its press tint has faded. The page it was on is disposed
     * when another is stacked over it, and with it the live layer; this is what the page shrinks
     * back into then.
     */
    internal var picture by mutableStateOf<ImageBitmap?>(null)

    internal var registeredSlot: OriginSlot? = null

    /** Armed on pointer down so the live layer is already recorded before the click pushes a route. */
    internal var armed by mutableStateOf(false)

    /** Whether the element's live layer is attached and small enough to draw as an overlay. */
    internal fun hasDrawableLayer(): Boolean {
        if (!isAvailable) return false
        val size = layer.size
        return size.width in 1..MaxSnapshotDimensionPx && size.height in 1..MaxSnapshotDimensionPx
    }
}

internal data class OriginSlot(val page: BackStackEntry, val rowKey: Any)

internal fun canDrawCardOverlay(
    widthPx: Float,
    heightPx: Float,
    hostWidthPx: Float,
): Boolean {
    if (!widthPx.isFinite() || !heightPx.isFinite() || !hostWidthPx.isFinite()) return false
    if (widthPx <= 0f || heightPx <= 0f || hostWidthPx <= 0f) return false
    val k = hostWidthPx / widthPx
    val dstWidth = widthPx.roundToInt()
    val dstHeight = heightPx.roundToInt()
    return k.isFinite() && k > 0f &&
        dstWidth > 0 && dstHeight > 0 &&
        (widthPx * k) <= MaxSnapshotDimensionPx &&
        (heightPx * k) <= MaxSnapshotDimensionPx
}

internal fun canDrawCardWithinHost(
    widthPx: Float,
    heightPx: Float,
    hostWidthPx: Float,
): Boolean = if (hostWidthPx > 0f) {
    canDrawCardOverlay(widthPx, heightPx, hostWidthPx)
} else {
    widthPx.isFinite() && heightPx.isFinite() &&
        widthPx in 1f..MaxSnapshotDimensionPx.toFloat() &&
        heightPx in 1f..MaxSnapshotDimensionPx.toFloat()
}

/** [cornerRadius] and [color] describe the element's own surface, which the frame starts from. */
@Composable
fun rememberExpandOrigin(cornerRadius: Dp, color: Color): ExpandOrigin {
    val layer = rememberGraphicsLayer()
    val page = LocalCurrentBackStackEntry.current
    val origin = remember(layer) {
        ExpandOrigin(layer).apply {
            this.cornerRadius = cornerRadius
            this.color = color
            this.page = page
        }
    }
    SideEffect {
        origin.cornerRadius = cornerRadius
        origin.color = color
        origin.page = page
    }
    return origin
}

@Stable
internal class ExpandOriginVisibility(
    private val stack: List<BackStackEntry>,
    private val leavingEntries: List<BackStackEntry>,
    private val paneEntry: () -> BackStackEntry?,
    private val isPaneEntry: ((BackStackEntry) -> Boolean)? = null,
) {
    private val liveOrigins = HashMap<OriginSlot, ExpandOrigin>()

    internal var hostWidthPx: Float = 0f

    fun register(origin: ExpandOrigin) {
        val page = origin.page
        val key = origin.rowKey
        if (page == null || page.route == Route.Main || key == null) return
        val nextSlot = OriginSlot(page, key)
        val prevSlot = origin.registeredSlot
        if (prevSlot != null && prevSlot != nextSlot && liveOrigins[prevSlot] === origin) {
            liveOrigins.remove(prevSlot)
        }
        liveOrigins[nextSlot] = origin
        origin.registeredSlot = nextSlot
    }

    fun unregister(origin: ExpandOrigin) {
        val slot = origin.registeredSlot ?: return
        if (liveOrigins[slot] === origin) {
            liveOrigins.remove(slot)
        }
        origin.registeredSlot = null
    }

    fun resolveLive(origin: ExpandOrigin): ExpandOrigin? {
        if (origin.isAvailable) return origin
        val page = origin.page ?: return null
        if (page.route == Route.Main) return null
        val key = origin.rowKey ?: return null
        return liveOrigins[OriginSlot(page, key)]?.takeIf { it.isAvailable }
    }

    fun isReferenced(origin: ExpandOrigin, currentEntry: BackStackEntry?): Boolean =
        hasActiveOriginMatch(
            stack = stack,
            leavingEntries = leavingEntries,
            pane = paneEntry(),
            currentEntry = currentEntry,
            isPaneEntry = isPaneEntry,
        ) { entry ->
            val activeOrigin = entry.origin
            activeOrigin != null && matches(activeOrigin, origin)
        }

    fun isHidden(origin: ExpandOrigin, currentEntry: BackStackEntry?): Boolean =
        hasActiveOriginMatch(
            stack = stack,
            leavingEntries = leavingEntries,
            pane = paneEntry(),
            currentEntry = currentEntry,
            isPaneEntry = isPaneEntry,
        ) { entry ->
            val activeOrigin = entry.origin
            activeOrigin != null && matches(activeOrigin, origin) && canDrawExitCard(activeOrigin, origin)
        }

    private fun canDrawExitCard(leaving: ExpandOrigin, candidate: ExpandOrigin): Boolean {
        val hasSource = candidate.hasDrawableLayer() || leaving.hasDrawableLayer() || leaving.picture != null
        if (!hasSource) return false
        val (widthPx, heightPx) = when {
            candidate.hasDrawableLayer() -> {
                val size = candidate.layer.size
                size.width.toFloat() to size.height.toFloat()
            }
            leaving.hasDrawableLayer() -> {
                val size = leaving.layer.size
                size.width.toFloat() to size.height.toFloat()
            }
            else -> {
                val bounds = leaving.lastBounds ?: return true
                bounds.width to bounds.height
            }
        }
        return widthPx.isFinite() && heightPx.isFinite() &&
            widthPx in 1f..MaxSnapshotDimensionPx.toFloat() &&
            heightPx in 1f..MaxSnapshotDimensionPx.toFloat()
    }

    private fun matches(active: ExpandOrigin?, candidate: ExpandOrigin): Boolean {
        if (active == null) return false
        if (active === candidate) return true
        if (active.page?.route == Route.Main) return false
        val key = active.rowKey
        // The same post can be listed on another page (the author's profile shows the one whose
        // detail is stacked above); only the row of the page the origin was taken from may hide.
        return matchesOriginSlot(
            sameInstance = false,
            activePage = active.page,
            candidatePage = candidate.page,
            activeRowKey = key,
            candidateRowKey = candidate.rowKey,
        )
    }
}

internal inline fun hasActiveOriginMatch(
    stack: List<BackStackEntry>,
    leavingEntries: List<BackStackEntry>,
    pane: BackStackEntry?,
    currentEntry: BackStackEntry?,
    noinline isPaneEntry: ((BackStackEntry) -> Boolean)? = null,
    predicate: (BackStackEntry) -> Boolean,
): Boolean {
    for (i in stack.lastIndex downTo 1) {
        val entry = stack[i]
        if (entry === pane || entry === currentEntry || isPaneEntry?.invoke(entry) == true) continue
        if (predicate(entry)) return true
    }
    for (i in leavingEntries.lastIndex downTo 0) {
        val entry = leavingEntries[i]
        if (entry === currentEntry || entry.fastForwarded || entry.previewed || entry.exitSettled) continue
        if (predicate(entry)) return true
    }
    return false
}

internal fun matchesOriginSlot(
    sameInstance: Boolean,
    activePage: BackStackEntry?,
    candidatePage: BackStackEntry?,
    activeRowKey: Any?,
    candidateRowKey: Any?,
): Boolean {
    if (sameInstance) return true
    if (activePage?.route == Route.Main) return false
    return activeRowKey != null && activeRowKey == candidateRowKey && activePage === candidatePage
}

internal val LocalExpandOriginVisibility = staticCompositionLocalOf<ExpandOriginVisibility?> { null }
internal val LocalCurrentBackStackEntry = staticCompositionLocalOf<BackStackEntry?> { null }

/** Marks the element [origin] stands for; apply it outside the element's surface. */
@Composable
fun Modifier.expandOrigin(origin: ExpandOrigin): Modifier {
    val visibility = LocalExpandOriginVisibility.current
    val currentEntry = LocalCurrentBackStackEntry.current
    val preview = LocalRouteTransition.current?.preview == true
    val scope = rememberCoroutineScope()
    val disarmJob = remember(origin) { mutableStateOf<Job?>(null) }
    DisposableEffect(visibility, origin, preview) {
        onDispose {
            disarmJob.value?.cancel()
            disarmJob.value = null
            origin.armed = false
            origin.coordinates = null
            if (!preview) visibility?.unregister(origin)
        }
    }
    SideEffect {
        if (!preview && origin.isAvailable) {
            visibility?.register(origin)
        }
    }
    return onPlaced {
        origin.coordinates = it
        if (!preview) visibility?.register(origin)
    }
        .pointerInput(origin, preview) {
            if (preview) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                disarmJob.value?.cancel()
                origin.armed = true
                try {
                    waitForUpOrCancellation(pass = PointerEventPass.Initial)
                } finally {
                    disarmJob.value = scope.launch {
                        delay(300)
                        origin.armed = false
                    }
                }
            }
        }
        .drawWithContent {
            // 仅在卡片按下或正处于展开/缩回过渡时才录制 origin.layer，避免静止列表页为每张可见卡片常驻离屏缓存。
            val hasSize = size.width > 0f && size.height > 0f
            val referenced = origin.armed || visibility?.isReferenced(origin, currentEntry) == true
            if (referenced && hasSize) {
                origin.layer.record { this@drawWithContent.drawContent() }
            }
            if (visibility?.isHidden(origin, currentEntry) != true) {
                if (referenced && hasSize) drawLayer(origin.layer) else drawContent()
            }
        }
}

/** The display's own corner radius, or zero on a square display or below Android 12. */
@Composable
internal fun rememberScreenCornerRadius(): Dp {
    val context = LocalContext.current
    val density = LocalDensity.current
    return remember(context, density) {
        val px = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.display.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
        } else {
            0
        }
        with(density) { px.toDp() }
    }
}

/** COUI's move curve: a quick start that settles softly, the way system cards open. */
internal val ExpandEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)
internal const val ExpandDurationMillis = 420
internal const val ExpandReturnFadeStart = 0.28f

internal val ExpandReturnSpringSpec: SpringSpec<Float> = spring(
    dampingRatio = 0.78f,
    stiffness = 160f,
    visibilityThreshold = 0.001f,
)

private val BounceShrinkDp = 2.5.dp
private val BounceShiftDp = 3.5.dp

// Without any drawing of the card to come back to, the page stays on screen until the frame is all
// but at the card's bounds and hands over to the real card in the last couple of percent. Fading it
// earlier leaves the frame's own fill as a blank card-coloured rectangle shrinking over the list.
private const val ExitHandoverProgress = 0.02f

internal data class DetailExpandCrop(
    val left: Float,
    val right: Float,
    val top: Float,
)

internal fun computeDetailExpandCrop(
    enabled: Boolean,
    leftInsetPx: Float,
    rightInsetPx: Float,
    topInsetPx: Float,
    p: Float,
    exiting: Boolean,
): DetailExpandCrop {
    val pClamped = p.coerceIn(0f, 1f)
    if (!enabled) {
        return DetailExpandCrop(
            left = 0f,
            right = 0f,
            top = topInsetPx * (1f - pClamped),
        )
    }
    val cropFraction = if (exiting) {
        1f - ((pClamped - 0.24f) / 0.76f).coerceIn(0f, 1f).pow(1.6f)
    } else {
        1f - pClamped
    }
    return DetailExpandCrop(
        left = leftInsetPx * cropFraction,
        right = rightInsetPx * cropFraction,
        top = topInsetPx * cropFraction,
    )
}

internal data class ExpandFrameRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val pClamped: Float,
)

internal fun Density.computeExpandFrame(
    bounds: Rect,
    stageWidth: Float,
    stageHeight: Float,
    dragOffset: Offset,
    p: Float,
    exiting: Boolean,
): ExpandFrameRect {
    val pClamped = p.coerceIn(0f, 1f)
    val width: Float
    val height: Float
    val left: Float
    val top: Float
    if (p < 0f) {
        val bounceFraction = (-p / 0.0189f).coerceIn(0f, 1.3f)
        val shrinkPx = BounceShrinkDp.toPx() * bounceFraction
        val maxShiftPx = BounceShiftDp.toPx() * bounceFraction
        width = (bounds.width - shrinkPx).coerceAtLeast(bounds.width * 0.85f)
        height = (bounds.height - shrinkPx).coerceAtLeast(bounds.height * 0.85f)
        val dirX = if (stageWidth > 0f) {
            ((bounds.center.x - stageWidth * 0.5f) / (stageWidth * 0.5f)).coerceIn(-1f, 1f)
        } else {
            0f
        }
        val dirY = if (stageHeight > 0f) {
            ((bounds.center.y - stageHeight * 0.5f) / (stageHeight * 0.5f)).coerceIn(-1f, 1f)
        } else {
            0f
        }
        left = bounds.left + (bounds.width - width) * 0.5f + dirX * maxShiftPx
        top = bounds.top + (bounds.height - height) * 0.5f + dirY * maxShiftPx
    } else {
        width = lerp(bounds.width, stageWidth, pClamped)
        val cardH = if (bounds.width > 0f) {
            bounds.height * (width / bounds.width)
        } else {
            lerp(bounds.height, stageHeight, pClamped)
        }
        val boundedCardH = if (bounds.height <= stageHeight) cardH.coerceAtMost(stageHeight) else cardH
        height = if (exiting) {
            val t = ((pClamped - 0.24f) / 0.76f).coerceIn(0f, 1f)
            lerp(boundedCardH, stageHeight, t.pow(1.6f))
        } else {
            lerp(bounds.height, stageHeight, pClamped)
        }
        left = lerp(bounds.left, 0f, pClamped) + dragOffset.x
        top = lerp(bounds.top, 0f, pClamped) + dragOffset.y
    }
    return ExpandFrameRect(left = left, top = top, width = width, height = height, pClamped = pClamped)
}

internal fun computeExpandScale(
    frameWidth: Float,
    frameHeight: Float,
    visibleWidth: Float,
    visibleHeight: Float,
    cropDetailCard: Boolean,
): Float {
    val coverX = if (visibleWidth > 0f && frameWidth > 0f) frameWidth / visibleWidth else 1f
    val coverY = if (visibleHeight > 0f && frameHeight > 0f) frameHeight / visibleHeight else 1f
    val cover = maxOf(coverX, coverY)
    return when {
        cropDetailCard -> coverX
        cover > 1f -> minOf(coverX, 1f)
        else -> cover
    }
}

private fun GraphicsLayer.setOffscreenCaching(enabled: Boolean) {
    if (isReleased) return
    val target = if (enabled) LayerCompositingStrategy.Offscreen else LayerCompositingStrategy.Auto
    if (compositingStrategy != target) {
        compositingStrategy = target
    }
}

private data class ExpandRectClipShape(
    private val widthPx: Float,
    private val heightPx: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = widthPx.coerceAtLeast(0f)
        val h = heightPx.coerceAtLeast(0f)
        return if (w <= 0f || h <= 0f) Outline.Rectangle(Rect.Zero) else Outline.Rectangle(Rect(0f, 0f, w, h))
    }
}

/**
 * Hosts a page that grows out of [origin]. [progress] drives the frame from the element's bounds
 * (0) to the full screen (1); [fade] runs linearly over the same time and cross-fades the element's
 * drawing into the page. At 1, or without an origin, the page draws untouched. The node structure
 * never changes with either value, so the page keeps its state when the transition ends.
 */
@Composable
internal fun ExpandFrame(
    origin: ExpandOrigin?,
    progress: () -> Float,
    fade: () -> Float,
    offset: () -> Offset = { Offset.Zero },
    exiting: () -> Boolean = { false },
    cropDetailCard: Boolean = false,
    detailTopInsetDp: Dp = TopAppBarDefaults.SmallTopAppBarCenterHeight + 6.dp,
    detailHorizontalInsetDp: Dp = 12.dp,
    content: @Composable () -> Unit,
) {
    val pageColor = COUITheme.colorScheme.surface
    val squircle = isSquircleEnabled()
    val density = LocalDensity.current
    val statusBarTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    val detailTopInsetPx = statusBarTopPx + with(density) { detailTopInsetDp.toPx() }
    val detailSideInsetPx = if (cropDetailCard) with(density) { detailHorizontalInsetDp.toPx() } else 0f
    val frame = remember { ExpandGeometry() }
    val screenCornerRadius = rememberScreenCornerRadius()
    val visibility = LocalExpandOriginVisibility.current
    val appBarBounds = LocalAppBarBounds.current
    val snapshotCompositeLayer = rememberGraphicsLayer()
    val snapshotClipPath = remember { Path() }
    val gpuCornerMask = remember(squircle) {
        if (squircle && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ExpandCornerMask()
        } else {
            null
        }
    }

    fun active(): ExpandOrigin? = origin?.takeIf { progress() < 1f && it.hasBounds }

    fun liveOrSource(source: ExpandOrigin): ExpandOrigin =
        if (exiting()) visibility?.resolveLive(source) ?: source else source

    fun hasSnapshotSource(source: ExpandOrigin, drawOrigin: ExpandOrigin, bounds: Rect): Boolean {
        if (bounds.width <= 0f || bounds.height <= 0f) return false
        return (drawOrigin.hasDrawableLayer() || source.picture != null) &&
            bounds.width in 1f..MaxSnapshotDimensionPx.toFloat() &&
            bounds.height in 1f..MaxSnapshotDimensionPx.toFloat()
    }

    fun contentAlpha(p: Float, f: Float, isExiting: Boolean): Float {
        val pClamped = p.coerceIn(0f, 1f)
        return if (isExiting) {
            1f - ((ExpandReturnFadeStart - pClamped) / 0.22f).coerceIn(0f, 1f)
        } else {
            ((f - 0.02f) / 0.24f).coerceIn(0f, 1f)
        }
    }

    // Taken while the page underneath is still composed: it is disposed once this one is fully in.
    if (origin != null) {
        LaunchedEffect(origin) {
            if (origin.page?.route == Route.Main) return@LaunchedEffect
            if (Build.VERSION.SDK_INT <= 32) {
                delay(SnapshotSettleMillis)
            } else {
                kotlinx.coroutines.yield()
                captureOriginPicture(origin)
                delay(SnapshotSettleMillis)
            }
            captureOriginPicture(origin)
        }
    }

    DisposableEffect(origin, snapshotCompositeLayer) {
        onDispose {
            origin?.layer?.alpha = 1f
            snapshotCompositeLayer.setOffscreenCaching(false)
        }
    }

    val landingSource = active()
    val landingDrawOrigin = landingSource?.let(::liveOrSource)
    val landingBounds = if (landingSource != null && landingDrawOrigin != null) {
        frame.bounds(landingDrawOrigin, landingSource, freeze = !exiting())
    } else {
        null
    }
    val landingBar = if (
        exiting() &&
        landingSource != null &&
        landingSource.page?.route == Route.Main &&
        landingBounds != null &&
        appBarBounds.acceptsReturningCard(landingBounds, progress())
    ) {
        appBarBounds
    } else {
        null
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onPlaced { frame.host = it },
    ) {
        val rootWidthPx = constraints.maxWidth.toFloat()
        val rootHeightPx = constraints.maxHeight.toFloat()
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val source = active()
                    val drawOrigin = source?.let(::liveOrSource)
                    val bounds = if (source != null && drawOrigin != null) {
                        frame.bounds(drawOrigin, source, freeze = !exiting())
                    } else {
                        null
                    }
                    if (source == null || drawOrigin == null || bounds == null) {
                        translationX = 0f
                        translationY = 0f
                        scaleX = 1f
                        scaleY = 1f
                        shape = RectangleShape
                        clip = false
                        compositingStrategy = CompositingStrategy.Auto
                        return@graphicsLayer
                    }
                    val stageWidth = if (size.width > 0f) size.width else rootWidthPx
                    val stageHeight = if (size.height > 0f) size.height else rootHeightPx
                    val p = progress()
                    val isExiting = exiting()
                    val rect = computeExpandFrame(bounds, stageWidth, stageHeight, offset(), p, isExiting)
                    val crop = computeDetailExpandCrop(
                        enabled = cropDetailCard,
                        leftInsetPx = detailSideInsetPx,
                        rightInsetPx = detailSideInsetPx,
                        topInsetPx = if (cropDetailCard) detailTopInsetPx else statusBarTopPx,
                        p = p,
                        exiting = isExiting,
                    )
                    val visibleWidth = (stageWidth - crop.left - crop.right).coerceAtLeast(1f)
                    val visibleHeight = (stageHeight - crop.top).coerceAtLeast(1f)
                    val scale = computeExpandScale(rect.width, rect.height, visibleWidth, visibleHeight, cropDetailCard)
                    if (!scale.isFinite() || scale <= 0f) {
                        translationX = 0f
                        translationY = 0f
                        scaleX = 1f
                        scaleY = 1f
                        shape = RectangleShape
                        clip = false
                        compositingStrategy = CompositingStrategy.Auto
                        return@graphicsLayer
                    }
                    val localW = rect.width / scale
                    val localH = rect.height / scale
                    val unscaledRadiusPx = lerp(
                        drawOrigin.cornerRadius.toPx(),
                        screenCornerRadius.toPx(),
                        calculateCardExpandCornerBlend(rect.pClamped),
                    ) / scale
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = rect.left
                    translationY = rect.top
                    scaleX = scale
                    scaleY = scale
                    val needsClip = p < 1f || offset() != Offset.Zero
                    if (needsClip) {
                        if (gpuCornerMask != null && canUseGpuExpandMask(Size(localW, localH))) {
                            shape = ExpandRectClipShape(localW, localH)
                            clip = true
                            compositingStrategy = if (unscaledRadiusPx > 0.5f) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                        } else {
                            shape = FrameShape(
                                localH,
                                with(density) { unscaledRadiusPx.toDp() },
                                squircle,
                            )
                            clip = true
                            compositingStrategy = CompositingStrategy.Auto
                        }
                    } else {
                        shape = RectangleShape
                        clip = false
                        compositingStrategy = CompositingStrategy.Auto
                    }
                }
                .drawWithContent {
                    val source = active()
                    val drawOrigin = source?.let(::liveOrSource)
                    val bounds = if (source != null && drawOrigin != null) {
                        frame.bounds(drawOrigin, source, freeze = !exiting())
                    } else {
                        null
                    }
                    if (source == null || drawOrigin == null || bounds == null) {
                        drawContent()
                        return@drawWithContent
                    }
                    val p = progress()
                    val f = fade().coerceIn(0f, 1f)
                    val isExiting = exiting()
                    if (!isExiting && p <= 0.0005f && !hasSnapshotSource(source, drawOrigin, bounds)) {
                        return@drawWithContent
                    }
                    val stageWidth = if (size.width > 0f) size.width else rootWidthPx
                    val stageHeight = if (size.height > 0f) size.height else rootHeightPx
                    val rect = computeExpandFrame(bounds, stageWidth, stageHeight, offset(), p, isExiting)
                    val crop = computeDetailExpandCrop(
                        enabled = cropDetailCard,
                        leftInsetPx = detailSideInsetPx,
                        rightInsetPx = detailSideInsetPx,
                        topInsetPx = if (cropDetailCard) detailTopInsetPx else statusBarTopPx,
                        p = p,
                        exiting = isExiting,
                    )
                    val visibleWidth = (stageWidth - crop.left - crop.right).coerceAtLeast(1f)
                    val visibleHeight = (stageHeight - crop.top).coerceAtLeast(1f)
                    val scale = computeExpandScale(rect.width, rect.height, visibleWidth, visibleHeight, cropDetailCard)
                    val hasSnapshot = hasSnapshotSource(source, drawOrigin, bounds)
                    val ca = contentAlpha(p, f, isExiting)
                    val handover = when {
                        isExiting && !hasSnapshot -> (p.coerceIn(0f, 1f) / ExitHandoverProgress).coerceIn(0f, 1f)
                        !isExiting && !hasSnapshot && ca <= 0f -> 0f
                        else -> 1f
                    }
                    if (handover > 0f || ca > 0.001f) {
                        drawContent()
                    }
                    val mask = gpuCornerMask?.takeIf {
                        scale.isFinite() && scale > 0f && canUseGpuExpandMask(Size(rect.width / scale, rect.height / scale))
                    }
                    if (mask != null && (p < 1f || offset() != Offset.Zero) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val unscaledRadiusPx = lerp(
                            drawOrigin.cornerRadius.toPx(),
                            screenCornerRadius.toPx(),
                            calculateCardExpandCornerBlend(rect.pClamped),
                        ) / scale
                        mask.drawCorners(
                            canvas = drawContext.canvas,
                            width = rect.width / scale,
                            height = rect.height / scale,
                            rawRadiusPx = unscaledRadiusPx,
                        )
                    }
                },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val source = active()
                        if (source == null) {
                            alpha = 1f
                            translationX = 0f
                            translationY = 0f
                            compositingStrategy = CompositingStrategy.Auto
                        } else {
                            val drawOrigin = liveOrSource(source)
                            val bounds = frame.bounds(drawOrigin, source, freeze = !exiting())
                            val p = progress()
                            val f = fade().coerceIn(0f, 1f)
                            val isExiting = exiting()
                            val crop = computeDetailExpandCrop(
                                enabled = cropDetailCard,
                                leftInsetPx = detailSideInsetPx,
                                rightInsetPx = detailSideInsetPx,
                                topInsetPx = if (cropDetailCard) detailTopInsetPx else statusBarTopPx,
                                p = p,
                                exiting = isExiting,
                            )
                            translationX = -crop.left
                            translationY = -crop.top
                            val hasSnapshot = bounds != null && hasSnapshotSource(source, drawOrigin, bounds)
                            val fadeDetail = landingBar != null || !hasSnapshot
                            val detailAlpha = if (fadeDetail) {
                                if (isExiting && !hasSnapshot) {
                                    (p.coerceIn(0f, 1f) / ExitHandoverProgress).coerceIn(0f, 1f)
                                } else {
                                    contentAlpha(p, f, isExiting)
                                }
                            } else {
                                1f
                            }
                            alpha = detailAlpha
                            compositingStrategy = if (detailAlpha in 0.001f..0.999f) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                        }
                    }
                    .drawBehind {
                        val source = active() ?: return@drawBehind
                        val drawOrigin = liveOrSource(source)
                        val bounds = frame.bounds(drawOrigin, source, freeze = !exiting()) ?: return@drawBehind
                        val isExiting = exiting()
                        val hasSnapshot = hasSnapshotSource(source, drawOrigin, bounds)
                        if (!isExiting || hasSnapshot) {
                            drawRect(pageColor)
                        }
                    },
            ) { content() }
        }
        // Screen-space sibling snapshot overlay so tall feed cards never get clipped or zoomed by child 1's scale.
        val drawSnapshot: DrawScope.() -> Unit = {
            val source = active()
            if (source != null) {
                val drawOrigin = liveOrSource(source)
                val bounds = frame.bounds(drawOrigin, source, freeze = !exiting())
                if (bounds != null && hasSnapshotSource(source, drawOrigin, bounds)) {
                    val p = progress()
                    val f = fade().coerceIn(0f, 1f)
                    val isExiting = exiting()
                    val snapAlpha = if (landingBar != null) 1f else 1f - contentAlpha(p, f, isExiting)
                    val rect = computeExpandFrame(bounds, size.width, size.height, offset(), p, isExiting)
                    val radiusPx = lerp(
                        drawOrigin.cornerRadius.toPx(),
                        screenCornerRadius.toPx(),
                        calculateCardExpandCornerBlend(rect.pClamped),
                    ).coerceAtLeast(0f)
                    val backdrop = drawOrigin.color.compositeOver(pageColor)
                    drawScreenSpaceCardSnapshot(
                        source = source,
                        drawOrigin = drawOrigin,
                        compositeLayer = snapshotCompositeLayer,
                        backdropSurface = backdrop,
                        frame = rect,
                        alpha = snapAlpha,
                        radiusPx = radiusPx,
                        squircleEnabled = squircle,
                        clipPathBuffer = snapshotClipPath,
                        gpuCornerMask = gpuCornerMask,
                    )
                } else {
                    snapshotCompositeLayer.setOffscreenCaching(false)
                }
            } else {
                snapshotCompositeLayer.setOffscreenCaching(false)
            }
        }
        if (landingBar == null) {
            Box(Modifier.fillMaxSize().drawBehind(drawSnapshot))
        } else {
            DisposableEffect(landingBar, drawSnapshot) {
                landingBar.returningCard = drawSnapshot
                onDispose {
                    if (landingBar.returningCard === drawSnapshot) landingBar.returningCard = null
                }
            }
        }
    }
}

private fun DrawScope.drawScreenSpaceCardSnapshot(
    source: ExpandOrigin,
    drawOrigin: ExpandOrigin,
    compositeLayer: GraphicsLayer,
    backdropSurface: Color,
    frame: ExpandFrameRect,
    alpha: Float,
    radiusPx: Float,
    squircleEnabled: Boolean,
    clipPathBuffer: Path,
    gpuCornerMask: ExpandCornerMask?,
) {
    if (alpha <= 0.001f || frame.width <= 0f || frame.height <= 0f) {
        if (!drawOrigin.layer.isReleased && drawOrigin.layer.alpha != 1f) drawOrigin.layer.alpha = 1f
        compositeLayer.setOffscreenCaching(false)
        return
    }
    val useLiveLayer = drawOrigin.hasDrawableLayer()
    val picture = source.picture
    val srcW = if (useLiveLayer) drawOrigin.layer.size.width else picture?.width ?: 0
    val srcH = if (useLiveLayer) drawOrigin.layer.size.height else picture?.height ?: 0
    if (srcW <= 0 || srcH <= 0) {
        compositeLayer.setOffscreenCaching(false)
        return
    }
    val width = frame.width
    val height = frame.height
    val scale = minOf(width / srcW, height / srcH)
    val drawnWidth = srcW * scale
    val drawnHeight = srcH * scale
    val offsetX = (width - drawnWidth) / 2f
    val offsetY = (height - drawnHeight) / 2f
    fun DrawScope.drawSnapshotContent(contentAlpha: Float) {
        withTransform({ translate(offsetX, offsetY) }) {
            if (useLiveLayer) {
                drawOrigin.layer.alpha = contentAlpha
                withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
                    drawLayer(drawOrigin.layer)
                }
            } else if (picture != null) {
                drawImage(
                    image = picture,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(
                        drawnWidth.roundToInt().coerceAtLeast(1),
                        drawnHeight.roundToInt().coerceAtLeast(1),
                    ),
                    alpha = contentAlpha,
                )
            }
        }
    }
    val compositeW = ceil(width).toInt().coerceAtLeast(1)
    val compositeH = ceil(height).toInt().coerceAtLeast(1)
    val hasCorner = radiusPx > 0.5f
    if (gpuCornerMask != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !compositeLayer.isReleased &&
        compositeW <= MaxSnapshotDimensionPx &&
        compositeH <= MaxSnapshotDimensionPx
    ) {
        compositeLayer.setOffscreenCaching(true)
        compositeLayer.alpha = alpha
        compositeLayer.record(size = IntSize(compositeW, compositeH)) {
            drawRect(backdropSurface, size = Size(compositeW.toFloat(), compositeH.toFloat()))
            drawSnapshotContent(contentAlpha = 1f)
            if (hasCorner) {
                gpuCornerMask.drawCorners(
                    canvas = drawContext.canvas,
                    width = width,
                    height = height,
                    rawRadiusPx = radiusPx,
                )
            }
        }
        withTransform({ translate(frame.left, frame.top) }) {
            drawLayer(compositeLayer)
        }
        return
    }
    clipPathBuffer.rewind()
    if (hasCorner) {
        clipPathBuffer.addSquircleRect(
            width = width,
            height = height,
            cornerRadius = radiusPx,
            squircleEnabled = squircleEnabled,
        )
    } else {
        clipPathBuffer.addRect(Rect(0f, 0f, width, height))
    }
    withTransform({ translate(frame.left, frame.top) }) {
        clipPath(clipPathBuffer) {
            if (alpha < 0.999f && !compositeLayer.isReleased &&
                compositeW <= MaxSnapshotDimensionPx && compositeH <= MaxSnapshotDimensionPx
            ) {
                compositeLayer.setOffscreenCaching(true)
                compositeLayer.alpha = alpha
                compositeLayer.record(size = IntSize(compositeW, compositeH)) {
                    drawRect(backdropSurface, size = Size(compositeW.toFloat(), compositeH.toFloat()))
                    drawSnapshotContent(contentAlpha = 1f)
                }
                drawLayer(compositeLayer)
            } else {
                compositeLayer.setOffscreenCaching(false)
                drawRect(backdropSurface, size = Size(ceil(width), ceil(height)))
                drawSnapshotContent(contentAlpha = alpha)
            }
        }
    }
}

private class ExpandGeometry {
    var host: LayoutCoordinates? = null

    private var enterBounds: Rect? = null
    private var enterOrigin: ExpandOrigin? = null

    /**
     * The element's bounds in the page host, read live so a pop shrinks into where it is now.
     *
     * While the page grows, the first reading is kept: the list under it can move a row clear of
     * the bar behind the open animation, and the frame must keep growing from where the user
     * tapped instead of chasing the row.
     */
    fun bounds(target: ExpandOrigin, source: ExpandOrigin, freeze: Boolean): Rect? {
        if (freeze) {
            enterBounds?.takeIf { enterOrigin === source }?.let { return it }
        }
        val fallback = target.lastBounds ?: source.lastBounds
        val host = host?.takeIf { it.isAttached } ?: return fallback
        val element = target.coordinates?.takeIf { it.isAttached } ?: return fallback
        val rect = runCatching { host.localBoundingBoxOf(element, clipBounds = false) }
            .getOrNull()
            ?.takeIf { it.width.isFinite() && it.height.isFinite() && it.width > 0f && it.height > 0f }
            ?: return fallback
        target.lastBounds = rect
        source.lastBounds = rect
        if (freeze) {
            enterBounds = rect
            enterOrigin = source
        }
        return rect
    }
}

internal const val MaxSnapshotDimensionPx = 4096

/**
 * Captures [layer] as a bitmap when its dimensions are safe to allocate.
 * Oversized layers or layers released mid-frame return null instead of crashing navigation.
 */
internal suspend fun captureLayerBitmap(layer: GraphicsLayer): ImageBitmap? {
    if (layer.isReleased) return null
    val size = layer.size
    if (size.width !in 1..MaxSnapshotDimensionPx || size.height !in 1..MaxSnapshotDimensionPx) return null
    return runCatching { layer.toImageBitmap() }.getOrNull()
}

/**
 * Captures [origin]'s recorded layer as a bitmap when its dimensions are safe to allocate.
 * Oversized tall feed cards or layers released mid-frame are skipped instead of crashing entry.
 */
private suspend fun captureOriginPicture(origin: ExpandOrigin) {
    if (origin.page?.route == Route.Main || !origin.isAvailable) return
    captureLayerBitmap(origin.layer)?.let { origin.picture = it }
}

/** The frame's outline: the element's corner shape over the top [height] of the unscaled page. */
private class FrameShape(
    private val height: Float,
    private val cornerRadius: Dp,
    private val squircle: Boolean,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        SquircleShape(cornerRadius, squircleEnabled = squircle)
            .createOutline(Size(size.width, height.coerceAtMost(size.height)), layoutDirection, density)
}

internal data class ExpandClipGeometry(
    val scale: Float,
    val unscaledHeight: Float,
    val unscaledRadiusPx: Float,
)

internal fun canUseGpuExpandMask(size: Size): Boolean =
    size.width > 0f && size.height > 0f &&
        size.width <= MaxSnapshotDimensionPx && size.height <= MaxSnapshotDimensionPx

internal fun computeExpandClipGeometry(
    bounds: Rect,
    hostSize: Size,
    progress: Float,
    originRadiusPx: Float,
    screenRadiusPx: Float,
): ExpandClipGeometry? {
    val width = lerp(bounds.width, hostSize.width, progress)
    val height = lerp(bounds.height, hostSize.height, progress)
    // Scaled by width only, so the page keeps its own layout and just reads smaller.
    val scale = if (hostSize.width > 0f) width / hostSize.width else 0f
    if (!scale.isFinite() || scale <= 0f || !height.isFinite() || height <= 0f) return null
    val radius = lerp(
        originRadiusPx,
        screenRadiusPx,
        calculateCardExpandCornerBlend(progress),
    ) / scale
    val unscaledHeight = height / scale
    if (!radius.isFinite() || !unscaledHeight.isFinite() || unscaledHeight <= 0f) return null
    return ExpandClipGeometry(
        scale = scale,
        unscaledHeight = unscaledHeight,
        unscaledRadiusPx = radius.coerceAtLeast(0f),
    )
}

/**
 * Carves the four G2 superellipse corners directly on GPU via AGSL [RuntimeShader] + [BlendMode.DstIn],
 * avoiding per-frame full-screen `Outline.Generic(Path)` CPU software clip mask rasterization and
 * multi-megabyte Vulkan mask texture uploads while [ExpandFrame] animates.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class ExpandCornerMask(private val exponent: Float = SquircleDefaults.Weight) {
    private val shader = RuntimeShader(EXPAND_CORNER_MASK_SHADER)
    private val composePaint = Paint().apply { blendMode = BlendMode.DstIn }
    private val frameworkPaint = composePaint.asFrameworkPaint()

    fun drawCorners(
        canvas: Canvas,
        width: Float,
        height: Float,
        rawRadiusPx: Float,
    ) {
        if (width <= 0f || height <= 0f || rawRadiusPx <= 0f) return
        val halfMin = minOf(width, height) * 0.5f
        val cornerSize = rawRadiusPx.coerceIn(0f, halfMin)
        if (cornerSize <= 0f) return
        shader.setFloatUniform("frameSize", width, height)
        shader.setFloatUniform("cornerSize", cornerSize)
        shader.setFloatUniform("blendWeight", circleBlendWeight(rawRadiusPx, halfMin))
        shader.setFloatUniform("exponent", exponent)
        frameworkPaint.shader = shader
        canvas.drawRect(0f, 0f, cornerSize, cornerSize, composePaint)
        canvas.drawRect(width - cornerSize, 0f, width, cornerSize, composePaint)
        canvas.drawRect(width - cornerSize, height - cornerSize, width, height, composePaint)
        canvas.drawRect(0f, height - cornerSize, cornerSize, height, composePaint)
    }
}

private const val EXPAND_CORNER_MASK_SHADER = """
uniform float2 frameSize;
uniform float cornerSize;
uniform float blendWeight;
uniform float exponent;

half4 main(float2 coord) {
    float dx = min(coord.x, frameSize.x - coord.x);
    float dy = min(coord.y, frameSize.y - coord.y);
    if (cornerSize <= 0.0 || dx >= cornerSize || dy >= cornerSize) {
        return half4(1.0);
    }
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
    half a = half(1.0 - smoothstep(-0.5, 0.5, dist));
    return half4(a);
}
"""

/**
 * Whether a route entering for the first time with [origin] should grow out of it. The image viewer
 * always counts: it finds the thumbnail it opens from by itself and draws its own growth.
 */
internal fun BackStackEntry.growsFromOrigin(): Boolean =
    (origin?.isAvailable == true || route is Route.ImageView) && !shown

/** Whether a popped route can shrink back into its origin. */
internal fun BackStackEntry.shrinksToOrigin(): Boolean = origin?.hasBounds == true || route is Route.ImageView

/** Whether this route uses ColorOS card-container expand/collapse transitions instead of ImageView or slide. */
internal fun BackStackEntry.isCardExpandRoute(): Boolean = origin?.hasBounds == true && route !is Route.ImageView
