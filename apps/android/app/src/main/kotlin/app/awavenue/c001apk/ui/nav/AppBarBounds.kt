package app.awavenue.c001apk.ui.nav

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.positionInRoot
import kotlin.math.roundToInt

/** A row that must clear its page's bar once the page that owns it is composed again. */
class ReturnLift(
    val rowKey: Any,
    val barBottom: () -> Float,
    /** Where the rebuilt list must start, computed before the covered page was disposed. */
    val target: ListScrollTarget? = null,
) {
    internal val at: Long = android.os.SystemClock.uptimeMillis()
}

/** A scroll position: the first visible item and how much of it sits above the viewport. */
data class ListScrollTarget(val index: Int, val offset: Int)

internal data class VisibleItemSpan(
    val index: Int,
    val offset: Int,
    val size: Int,
)

internal fun computeListScrollTarget(
    visibleItems: List<VisibleItemSpan>,
    cardTop: Float,
    barBottom: Float,
): ListScrollTarget? {
    val needed = barBottom - cardTop
    if (needed <= 0.5f || visibleItems.isEmpty()) return null
    val targetOffset = -needed
    val first = visibleItems.first()
    if (targetOffset <= first.offset) {
        return if (first.index == 0) ListScrollTarget(0, 0) else null
    }
    for (i in visibleItems.indices) {
        val item = visibleItems[i]
        val end = item.offset + item.size
        if (targetOffset >= item.offset && targetOffset < end) {
            return ListScrollTarget(item.index, (-(item.offset + needed)).roundToInt().coerceAtLeast(0))
        }
        val next = visibleItems.getOrNull(i + 1)
        if (next != null && targetOffset >= end && targetOffset < next.offset) {
            return ListScrollTarget(item.index, item.size.coerceAtLeast(0))
        }
    }
    return null
}

/** A return left unclaimed this long no longer belongs to the page being composed. */
private const val ReturnLiftTtlMillis = 1500L

/**
 * The bottom edge of each main tab's app bar, in the route host's coordinates.
 *
 * A post row can sit partly under the bar, so a page shrinking back into it would leave the row's
 * header — avatar, name, device — hidden behind the bar. When a card returns, the host scrolls the
 * list just enough to bring the row's top below this line.
 *
 * The fields are plain vars: the bar's height follows its collapse during scroll, and a snapshot
 * write would invalidate composition every frame. They are written from layout callbacks and read
 * once the return begins.
 */
class AppBarBounds {
    private val heights = HashMap<Int, Float>()

    /** Index of the tab whose bar is on screen; set by the main screen. */
    var currentTab: Int = 0

    /** Per-route bar bottom edge for pushed pages so deeper navigation does not clobber earlier pages. */
    private val pageBounds = HashMap<Route, Float>()

    /** Floating bottom bar top edge and height in root coordinates; zero when unavailable. */
    var bottomBarTop by mutableFloatStateOf(0f)
        private set

    var bottomBarHeight by mutableFloatStateOf(0f)
        private set

    // C34: Let the home list draw tall returning cards underneath the floating bottom bar.
    internal var returningCard by mutableStateOf<(DrawScope.() -> Unit)?>(null)

    internal fun acceptsReturningCard(card: Rect, progress: Float): Boolean =
        progress <= ExpandReturnFadeStart && bottomBarTop > 0f && bottomBarHeight > 0f &&
            !card.isEmpty && card.bottom > bottomBarTop && card.top < bottomBarTop + bottomBarHeight

    fun reportBottomBar(top: Float, height: Float) {
        bottomBarTop = top
        bottomBarHeight = height
    }

    fun clearBottomBar() {
        bottomBarTop = 0f
        bottomBarHeight = 0f
    }

    /**
     * Set when a row is popped back into a page that lost its composition while covered. That
     * page rebuilds its rows afterwards, so the row cannot be moved from the host — the rebuilt
     * card picks this up and scrolls its own list.
     */
    var pendingReturn: ReturnLift? = null
        private set

    fun requestReturn(rowKey: Any, target: ListScrollTarget?, barBottom: () -> Float) {
        pendingReturn = ReturnLift(rowKey, barBottom, target)
    }

    /**
     * Where [state] must start so a row whose top is [cardTop] ends up below [barBottom].
     *
     * Read while the covered page still has its last layout: the rebuilt list restores the same
     * scroll position, so jumping to this target on its first measure puts the row in place
     * without the visible scroll the page would otherwise do after it is already on screen.
     */
    fun listScrollTarget(state: LazyListState, cardTop: Float, barBottom: Float): ListScrollTarget? =
        computeListScrollTarget(
            visibleItems = state.layoutInfo.visibleItemsInfo.map {
                VisibleItemSpan(index = it.index, offset = it.offset, size = it.size)
            },
            cardTop = cardTop,
            barBottom = barBottom,
        )

    fun clearReturn(rowKey: Any) {
        if (pendingReturn?.rowKey == rowKey) pendingReturn = null
    }

    /** The request for [rowKey], unless it is stale. */
    fun pendingReturnFor(rowKey: Any): ReturnLift? {
        val pending = pendingReturn ?: return null
        if (pending.rowKey != rowKey) return null
        if (android.os.SystemClock.uptimeMillis() - pending.at > ReturnLiftTtlMillis) return null
        return pending
    }

    /** Scrolls [state] just enough to put [origin]'s row below the requested bar line. */
    suspend fun alignReturnedRow(rowKey: Any, origin: ExpandOrigin, state: LazyListState) {
        val pending = pendingReturnFor(rowKey) ?: return
        if (pending.rowKey != rowKey) return
        repeat(8) {
            withFrameNanos { }
            val target = pending.barBottom()
            if (target <= 0f) return
            val coordinates = origin.coordinates?.takeIf { it.isAttached }
            if (coordinates == null) {
                return@repeat
            }
            val delta = target - coordinates.positionInRoot().y
            if (delta <= 0.5f) return
            val consumed = -state.scrollBy(-delta)
            if (consumed <= 0.5f) return
            withFrameNanos { }
        }
    }

    /** Called by the tab at [slot] whenever its bar is measured. Zero means "nothing reported". */
    fun report(slot: Int, bottom: Float) {
        heights[slot] = bottom
    }

    /** Called by a page with its own bar, e.g. the history or topic list. */
    fun reportPage(route: Route, bottom: Float) {
        if (bottom > 0f) pageBounds[route] = bottom
    }

    val bottom: Float
        get() = heights[currentTab] ?: 0f

    /** The bar's bottom edge for [route], in the route host's coordinates; zero when unknown. */
    fun bottomFor(route: Route): Float =
        if (route == Route.Main) bottom else pageBounds[route] ?: 0f
}

val LocalAppBarBounds = staticCompositionLocalOf { AppBarBounds() }

/** The list that hosts the card currently being opened, so a return can scroll it into view. */
val LocalFeedListState = staticCompositionLocalOf<androidx.compose.foundation.lazy.LazyListState?> { null }

/** The staggered grid hosting the card in wide waterfall mode, so returns align below the bar. */
val LocalFeedStaggeredGridState = staticCompositionLocalOf<androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState?> { null }
