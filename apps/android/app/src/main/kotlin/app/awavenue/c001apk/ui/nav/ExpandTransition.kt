package app.awavenue.c001apk.ui.nav

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.calculateCardExpandCornerBlend
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
        return canDrawCardWithinHost(widthPx, heightPx, hostWidthPx)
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

// The page fades in under the card first, and the card (drawn on top, opaque) only starts fading
// once the page is already partly there and is gone after the page is fully in. Taking turns at a
// single point left both at zero alpha there, and the frame's bare fill flashed as a grey card.
private const val PageFadeLength = 0.25f
private const val CardFadeStart = 0.1f
private const val CardFadeEnd = 0.35f

// On the way out the card comes back over the page as the frame closes in on it, between these two
// points of the frame's travel. Unlike the way in, the two cross-fade instead of taking turns: a
// back gesture can hold the frame anywhere, and a gap between them would leave the frame's bare
// fill on screen for as long as the finger stays there.
private const val ExitCardStart = 0.4f
private const val ExitCardEnd = 0.08f

// Without any drawing of the card to come back to, the page stays on screen until the frame is all
// but at the card's bounds and hands over to the real card in the last couple of percent. Fading it
// earlier leaves the frame's own fill as a blank card-coloured rectangle shrinking over the list.
private const val ExitHandoverProgress = 0.02f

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
    content: @Composable () -> Unit,
) {
    val pageColor = COUITheme.colorScheme.surface
    val squircle = isSquircleEnabled()
    val statusBars = WindowInsets.statusBars
    val frame = remember { ExpandGeometry() }
    val screenCornerRadius = rememberScreenCornerRadius()
    val visibility = LocalExpandOriginVisibility.current

    fun active(): ExpandOrigin? = origin?.takeIf { progress() < 1f && it.hasBounds }

    fun liveOrSource(source: ExpandOrigin): ExpandOrigin =
        if (exiting()) visibility?.resolveLive(source) ?: source else source

    // How much of the card shows over the page on the way out, or null when nothing of it is left
    // to show (or it exceeds layer limits) and the page has to hand over to the real one in place.
    fun exitCardAlpha(source: ExpandOrigin, drawOrigin: ExpandOrigin, bounds: Rect, hostWidth: Float): Float? {
        val drawable = (drawOrigin.hasDrawableLayer() || source.picture != null) &&
            canDrawCardOverlay(bounds.width, bounds.height, hostWidth)
        return if (drawable) {
            ((ExitCardStart - progress().coerceIn(0f, 1f)) / (ExitCardStart - ExitCardEnd)).coerceIn(0f, 1f)
        } else {
            null
        }
    }

    // Taken while the page underneath is still composed: it is disposed once this one is fully in.
    if (origin != null) {
        LaunchedEffect(origin) {
            // The home route remains alive underneath the detail page. Its live layer is still
            // available for the return animation, so taking a Picture here only makes RenderThread
            // compete with the transition for an unused bitmap snapshot.
            if (origin.page?.route == Route.Main) return@LaunchedEffect
            // The page that owns the element is disposed as soon as the new one is fully in. On a
            // page stacked over it that happens right around [SnapshotSettleMillis], so the still
            // taken after the wait can find the element already released. Take one on the first
            // frame too, while the element is certainly still drawn; the later one replaces it when
            // the element did survive long enough for the press feedback to be gone.
            if (Build.VERSION.SDK_INT <= 32) {
                // LayerSnapshotV28 uses the renderer's Picture path. Let the first transition
                // settle before asking for it on old RenderThread implementations.
                delay(SnapshotSettleMillis)
            } else {
                kotlinx.coroutines.yield()
                captureOriginPicture(origin)
                delay(SnapshotSettleMillis)
            }
            captureOriginPicture(origin)
        }
    }

    fun computeCardAlpha(
        source: ExpandOrigin,
        drawOrigin: ExpandOrigin,
        bounds: Rect,
        hostWidth: Float,
        p: Float,
        f: Float,
        isExiting: Boolean,
    ): Float {
        val exitCard = if (isExiting) exitCardAlpha(source, drawOrigin, bounds, hostWidth) else null
        val handover = if (isExiting && exitCard == null) {
            (p / ExitHandoverProgress).coerceIn(0f, 1f)
        } else {
            1f
        }
        return when {
            exitCard != null -> exitCard
            isExiting -> 1f - handover
            else -> 1f - ((f - CardFadeStart) / (CardFadeEnd - CardFadeStart)).coerceIn(0f, 1f)
        }
    }

    fun computeContentAlpha(
        source: ExpandOrigin,
        drawOrigin: ExpandOrigin,
        bounds: Rect?,
        hostWidth: Float,
        p: Float,
        f: Float,
        isExiting: Boolean,
    ): Float {
        val exitCard = if (isExiting && bounds != null) {
            exitCardAlpha(source, drawOrigin, bounds, hostWidth)
        } else {
            null
        }
        return when {
            exitCard != null -> 1f - exitCard
            isExiting -> (p / ExitHandoverProgress).coerceIn(0f, 1f)
            else -> (f / PageFadeLength).coerceIn(0f, 1f)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onPlaced { frame.host = it }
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
                    return@graphicsLayer
                }
                val p = progress().coerceIn(0f, 1f)
                val dragOffset = offset()
                val left = lerp(bounds.left, 0f, p) + dragOffset.x
                val top = lerp(bounds.top, 0f, p) + dragOffset.y
                val width = lerp(bounds.width, size.width, p)
                val height = lerp(bounds.height, size.height, p)
                // Scaled by width only, so the page keeps its own layout and just reads smaller.
                val scale = if (size.width > 0f) width / size.width else 0f
                if (!scale.isFinite() || scale <= 0f || !height.isFinite() || height <= 0f) {
                    translationX = 0f
                    translationY = 0f
                    scaleX = 1f
                    scaleY = 1f
                    shape = RectangleShape
                    clip = false
                    return@graphicsLayer
                }
                val radius = lerp(
                    drawOrigin.cornerRadius.toPx(),
                    screenCornerRadius.toPx(),
                    calculateCardExpandCornerBlend(p),
                ) / scale
                val unscaledHeight = height / scale
                if (!radius.isFinite() || !unscaledHeight.isFinite() || unscaledHeight <= 0f) {
                    translationX = 0f
                    translationY = 0f
                    scaleX = 1f
                    scaleY = 1f
                    shape = RectangleShape
                    clip = false
                    return@graphicsLayer
                }
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = left
                translationY = top
                scaleX = scale
                scaleY = scale
                shape = FrameShape(unscaledHeight, (radius / density).dp, squircle)
                clip = true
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
                val p = progress().coerceIn(0f, 1f)
                val f = fade().coerceIn(0f, 1f)
                val isExiting = exiting()
                val exitCard = if (isExiting) exitCardAlpha(source, drawOrigin, bounds, size.width) else null
                val hasCardVisual = (drawOrigin.hasDrawableLayer() || source.picture != null) &&
                    canDrawCardOverlay(bounds.width, bounds.height, size.width)
                val contentAlpha = computeContentAlpha(source, drawOrigin, bounds, size.width, p, f, isExiting)
                // Only a page leaving with no drawing of the card left hands over without one: the
                // fill goes once the frame has arrived, and the real card underneath shows through.
                // On enter, if neither the card overlay nor the page content can draw yet on frame 0,
                // keep the frame transparent so the live card underneath stays visible.
                val handover = when {
                    isExiting && exitCard == null -> (p / ExitHandoverProgress).coerceIn(0f, 1f)
                    !isExiting && !hasCardVisual && contentAlpha <= 0f -> 0f
                    else -> 1f
                }
                // The frame fills with the page's own colour, not the card's: in light mode a card is
                // white and the page grey, so a card-coloured fill read as a white flash for the
                // first frames. The card is still there under the tapped element below. The frame
                // stays opaque, so a dark card's translucent white cannot let the list show through.
                if (handover > 0f) {
                    drawRect(color = pageColor, alpha = handover)
                }
                drawContent()
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val source = active()
                    if (source == null) {
                        alpha = 1f
                        translationY = 0f
                    } else {
                        // On the way out the page gives way to the card as it fades back in, so there
                        // is always one of the two on the frame and never a bare fill. With no card
                        // to fade to it keeps drawing until the frame reaches the real one.
                        val drawOrigin = liveOrSource(source)
                        val bounds = frame.bounds(drawOrigin, source, freeze = !exiting())
                        val p = progress().coerceIn(0f, 1f)
                        val f = fade().coerceIn(0f, 1f)
                        alpha = computeContentAlpha(source, drawOrigin, bounds, size.width, p, f, exiting())
                        // A full-screen page starts below the status bar; inside a card-sized frame
                        // that gap is just an empty band, so the page rides up into it.
                        translationY = -statusBars.getTop(this) * (1f - p)
                    }
                },
        ) { content() }
        // The tapped element rides on top in its own hardware graphicsLayer so drawLayer(origin.layer)
        // composites cleanly with hardware alpha instead of using canvas.saveLayer in drawWithContent.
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
                        alpha = 0f
                        compositingStrategy = CompositingStrategy.Auto
                        return@graphicsLayer
                    }
                    val p = progress().coerceIn(0f, 1f)
                    val f = fade().coerceIn(0f, 1f)
                    val cardAlpha = computeCardAlpha(source, drawOrigin, bounds, size.width, p, f, exiting())
                    // Do not gate layer alpha on hasDrawableLayer() here: layer.size is updated during
                    // draw, after this graphicsLayer lambda runs on frame 0, so checking it here would
                    // lock alpha to 0f for the entire first frame. drawWithContent skips drawing if
                    // neither live layer nor picture is ready.
                    val canDraw = cardAlpha > 0f && canDrawCardOverlay(bounds.width, bounds.height, size.width)
                    alpha = if (canDraw) cardAlpha else 0f
                    compositingStrategy = if (alpha in 0.001f..0.999f) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                }
                .drawWithContent {
                    val source = active() ?: return@drawWithContent
                    val drawOrigin = liveOrSource(source)
                    val bounds = frame.bounds(drawOrigin, source, freeze = !exiting()) ?: return@drawWithContent
                    val p = progress().coerceIn(0f, 1f)
                    val f = fade().coerceIn(0f, 1f)
                    val cardAlpha = computeCardAlpha(source, drawOrigin, bounds, size.width, p, f, exiting())
                    val useLiveLayer = drawOrigin.hasDrawableLayer()
                    val picture = source.picture
                    if (cardAlpha > 0f && (useLiveLayer || picture != null) &&
                        canDrawCardOverlay(bounds.width, bounds.height, size.width)
                    ) {
                        val k = size.width / bounds.width
                        val dstWidth = bounds.width.roundToInt()
                        val dstHeight = bounds.height.roundToInt()
                        withTransform({ scale(k, k, pivot = Offset.Zero) }) {
                            drawRect(drawOrigin.color.compositeOver(pageColor), size = bounds.size)
                            if (useLiveLayer) {
                                drawLayer(drawOrigin.layer)
                            } else if (picture != null) {
                                drawImage(
                                    picture,
                                    dstSize = IntSize(dstWidth, dstHeight),
                                )
                            }
                        }
                    }
                },
        )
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
