package app.awavenue.c001apk.ui.nav

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.COUIScrollBehavior
import io.github.suqi8.coui.kmp.basic.ScrollBehavior
import io.github.suqi8.coui.kmp.basic.TopAppBarState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * What a screen has to keep to come back looking the way the user left it.
 *
 * `rememberSaveable` files a value under its place in the composition, and the page under a back
 * gesture is composed outside the slot it came from. Its saved values are therefore never found,
 * and the page starts at the top while the pop lands on the scrolled one — a jump the user sees as
 * the background changing under the returning page. The few things that decide what is on screen
 * are kept here, on the entry, so every composition of the page starts from them.
 */
class PageMemory {
    /** The last position of each list on the page, keyed by the list's own identity. */
    val lists = HashMap<Any, Pair<Int, Int>>()

    /** The last position of each staggered grid on the page, keyed like [lists]. */
    val staggeredGrids = HashMap<Any, Pair<Int, Int>>()

    /** The scroll offset of each plain scrolling column, keyed like [lists]. */
    val scrolls = HashMap<Any, Int>()

    /** The page a pager was showing, keyed like [lists]. */
    val pages = HashMap<Any, Int>()

    /** Choices the page made (a sort order, a filter), keyed by name, so it reopens with them. */
    val selections = HashMap<String, Any>()

    /** Top bar offsets: the collapse limit, how far it is collapsed, and the content offset. */
    val bars = HashMap<Any, List<Float>>()

    /** A bar that collapses with the scroll: how far it is collapsed and how far content went. */
    var barHeightOffset = 0f
    var barContentOffset = 0f
}

val LocalPageMemory = staticCompositionLocalOf<PageMemory?> { null }

/**
 * [rememberLazyListState] whose position lives on the entry instead of in the saved state.
 *
 * [key] has to identify the list across rebuilds — its view model when it has one, or the page
 * itself when the page only shows one list. The position is applied before the first layout, so
 * the first frame is already the one the user left, not a frame at the top followed by a jump.
 */
@Composable
fun rememberPageListState(key: Any = Unit): LazyListState {
    val state = rememberLazyListState()
    val memory = LocalPageMemory.current ?: return state
    val applied = remember { mutableStateOf(false) }
    SideEffect {
        if (applied.value) return@SideEffect
        applied.value = true
        val (index, offset) = memory.lists[key] ?: return@SideEffect
        if (state.firstVisibleItemIndex != index || state.firstVisibleItemScrollOffset != offset) {
            state.requestScrollToItem(index, offset)
        }
    }
    LaunchedEffect(state, memory, key) {
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
            .collect { memory.lists[key] = it }
    }
    return state
}

/**
 * [rememberLazyStaggeredGridState] whose position lives on the entry, matching
 * [rememberPageListState] so wide-screen waterfall feeds keep their scroll offset across returns.
 */
@Composable
fun rememberPageStaggeredGridState(key: Any = Unit): LazyStaggeredGridState {
    val state = rememberLazyStaggeredGridState()
    val memory = LocalPageMemory.current ?: return state
    val applied = remember { mutableStateOf(false) }
    SideEffect {
        if (applied.value) return@SideEffect
        applied.value = true
        val (index, offset) = memory.staggeredGrids[key] ?: return@SideEffect
        if (state.firstVisibleItemIndex != index || state.firstVisibleItemScrollOffset != offset) {
            state.requestScrollToItem(index, offset)
        }
    }
    LaunchedEffect(state, memory, key) {
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
            .collect { memory.staggeredGrids[key] = it }
    }
    return state
}

/**
 * [rememberScrollState] whose offset lives on the entry, for a page that scrolls as one column.
 *
 * The offset is applied in the first side effect, before the frame is drawn, so the reveal starts
 * where the page will land instead of at the top.
 */
@Composable
fun rememberPageScrollState(key: Any = Unit): ScrollState {
    val state = rememberScrollState()
    val memory = LocalPageMemory.current ?: return state
    val applied = remember { mutableStateOf(false) }
    SideEffect {
        if (applied.value) return@SideEffect
        applied.value = true
        val saved = memory.scrolls[key] ?: return@SideEffect
        if (state.value != saved) state.dispatchRawDelta((saved - state.value).toFloat())
    }
    LaunchedEffect(state, memory, key) {
        snapshotFlow { state.value }.collect { memory.scrolls[key] = it }
    }
    return state
}

/**
 * [COUIScrollBehavior] whose collapsed bar state lives on the entry.
 *
 * A page with a sliding title row is revealed outside its own composition too, where its bar would
 * otherwise be built expanded under content that is already scrolled: the row fills in during the
 * gesture and slides away the moment the pop lands. [key] identifies the page, like [lists].
 */
@Composable
fun rememberPageScrollBehavior(key: Any = Unit): ScrollBehavior {
    val memory = LocalPageMemory.current
    val saved = memory?.bars?.get(key)
    val state = rememberSaveable(saver = TopAppBarState.Saver) {
        TopAppBarState(
            initialHeightOffsetLimit = saved?.get(0) ?: -Float.MAX_VALUE,
            initialHeightOffset = saved?.get(1) ?: 0f,
            initialContentOffset = saved?.get(2) ?: 0f,
        )
    }
    val delegate = COUIScrollBehavior(state = state)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val behavior = remember(state, scope, density) {
        OverScrollAwareScrollBehavior(
            delegate = delegate,
            scope = scope,
            density = density,
        )
    }
    behavior.delegate = delegate
    DisposableEffect(behavior) {
        onDispose { behavior.resetOverscroll() }
    }
    if (memory != null) {
        LaunchedEffect(state, behavior, memory, key) {
            snapshotFlow {
                listOf(state.heightOffsetLimit, state.heightOffset, behavior.persistedContentOffset)
            }.collect { memory.bars[key] = it }
        }
    }
    return behavior
}

/**
 * COUI's built-in `ExitUntilCollapsedScrollBehavior` only adds child-consumed `consumed.y` to
 * [TopAppBarState.contentOffset], so on short pages (or at the bottom of a list) where
 * `.overScrollVertical()` translates content upward via unconsumed `available.y < 0`, the top
 * bar's glass blur stays transparent. This wrapper feeds damped upward overscroll into
 * `contentOffset` during the push and smoothly rebounds back on release.
 */
private class OverScrollAwareScrollBehavior(
    var delegate: ScrollBehavior,
    private val scope: CoroutineScope,
    density: Density,
) : ScrollBehavior {
    override val state: TopAppBarState get() = delegate.state
    override val isPinned: Boolean get() = delegate.isPinned
    override val snapAnimationSpec: AnimationSpec<Float>? get() = delegate.snapAnimationSpec
    override val flingAnimationSpec: DecayAnimationSpec<Float>? get() = delegate.flingAnimationSpec

    private val maxDampedPx = with(density) { 120.dp.toPx() }
    private var baseContentOffset by mutableFloatStateOf(delegate.state.contentOffset)
    private var rawOverScrollUp = 0f
    private var upwardPx = 0f
    private var reboundJob: Job? = null

    val persistedContentOffset: Float get() = baseContentOffset

    fun resetOverscroll() {
        reboundJob?.cancel()
        reboundJob = null
        rawOverScrollUp = 0f
        upwardPx = 0f
        state.contentOffset = baseContentOffset.coerceAtMost(0f)
    }

    private fun dampedUpPx(rawUp: Float): Float =
        if (rawUp <= 0f || maxDampedPx <= 0f) 0f else (maxDampedPx * rawUp) / (maxDampedPx + rawUp)

    private fun applyCombinedOffset() {
        state.contentOffset = (baseContentOffset - upwardPx).coerceAtMost(0f)
    }

    private fun startRebound(initialUpPx: Float = upwardPx) {
        rawOverScrollUp = 0f
        if (initialUpPx <= 0.5f) {
            upwardPx = 0f
            applyCombinedOffset()
            return
        }
        reboundJob?.cancel()
        upwardPx = initialUpPx
        applyCombinedOffset()
        reboundJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val anim = Animatable(initialUpPx)
                anim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 220f,
                    ),
                ) {
                    upwardPx = value
                    applyCombinedOffset()
                }
            } finally {
                upwardPx = 0f
                applyCombinedOffset()
            }
        }
    }

    override val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val delegateConsumed = delegate.nestedScrollConnection.onPreScroll(available, source)
            if (source == NestedScrollSource.UserInput) {
                reboundJob?.cancel()
                reboundJob = null
                if (rawOverScrollUp > 0f && available.y > 0f) {
                    rawOverScrollUp = (rawOverScrollUp - available.y).coerceAtLeast(0f)
                    upwardPx = dampedUpPx(rawOverScrollUp)
                    applyCombinedOffset()
                }
            }
            return delegateConsumed
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            state.contentOffset = baseContentOffset
            val delegateConsumed = delegate.nestedScrollConnection.onPostScroll(consumed, available, source)
            baseContentOffset = state.contentOffset

            if (source == NestedScrollSource.UserInput) {
                reboundJob?.cancel()
                reboundJob = null
                if (available.y < 0f) {
                    rawOverScrollUp += -available.y
                } else if (available.y > 0f && rawOverScrollUp > 0f) {
                    rawOverScrollUp = (rawOverScrollUp - available.y).coerceAtLeast(0f)
                }
                upwardPx = dampedUpPx(rawOverScrollUp)
            } else if (consumed.y > 0f && rawOverScrollUp > 0f) {
                rawOverScrollUp = 0f
                upwardPx = 0f
            }
            applyCombinedOffset()
            return delegateConsumed
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (rawOverScrollUp > 0f || upwardPx > 0f) {
                startRebound()
            }
            return delegate.nestedScrollConnection.onPreFling(available)
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            state.contentOffset = baseContentOffset
            val result = delegate.nestedScrollConnection.onPostFling(consumed, available)
            baseContentOffset = state.contentOffset
            if (rawOverScrollUp > 0f) {
                startRebound()
            } else if (available.y < -300f && baseContentOffset > -maxDampedPx * 0.25f && reboundJob == null) {
                val impulsePx = dampedUpPx((-available.y) / 14f)
                if (impulsePx > 1f) startRebound(impulsePx)
            } else {
                applyCombinedOffset()
            }
            return result
        }
    }
}

/**
 * The page a pager opens on in this composition: the one the user last chose on the entry, or
 * [fallback] the first time.
 */
@Composable
fun pageMemoryPage(key: Any = Unit, fallback: Int): Int =
    LocalPageMemory.current?.pages?.get(key) ?: fallback

/** Keeps [page] as the one the user chose, so a rebuild opens on it again. */
@Composable
fun rememberPageMemoryRecorder(key: Any = Unit, page: Int) {
    val memory = LocalPageMemory.current ?: return
    SideEffect { memory.pages[key] = page }
}
