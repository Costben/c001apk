package app.awavenue.c001apk.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import app.awavenue.c001apk.ui.layout.isFullscreenOnlyRoute
import app.awavenue.c001apk.ui.main.BottomBarEntry

/**
 * One place in the back stack. It owns the ViewModels of the screen it shows, so they live as long
 * as the entry is stacked — across a route pushed on top of it — and are cleared once it is popped.
 * Entries compare by identity, so the same route pushed twice gets two independent screens.
 */
class BackStackEntry internal constructor(
    val route: Route,
    internal val origin: ExpandOrigin? = null,
    internal val zIndex: Float = 0f,
) : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()

    /** Set once the screen has entered, so returning to it from a page above does not grow it again. */
    internal var shown = false

    /** Set when back takes the entry off the stack, as opposed to a replace swapping it out. */
    internal var popped by mutableStateOf(false)

    /** Set once the list under a popped entry has been scrolled clear of the app bar. */
    internal var returnScrolled = false

    /** Set once the row that opened this entry has been moved clear of the bar on the way in. */
    internal var alignScheduled = false

    /** Set when a back gesture had already pulled the screen away before it was popped. */
    internal var previewed by mutableStateOf(false)

    /**
     * Remaining transition progress [0f..1f] when a predictive back gesture commits on release.
     * Allows popping immediately (so touches reach beneath at once) while smoothly finishing the
     * exit from where the finger let go.
     */
    internal var exitStartProgress by mutableFloatStateOf(1f)

    /** Remaining finger-follow offset when a predictive back gesture commits on an origin route. */
    internal var exitStartOffset = Offset.Zero

    /** Fling velocity (px/s) when a predictive back gesture commits on an origin route. */
    internal var exitStartVelocity = Offset.Zero

    /** Fast-forwards an ongoing exit transition when the user acts on the underlying screen. */
    internal var fastForwarded by mutableStateOf(false)

    /**
     * Marks a leaving card-expand route whose shrink frame has visually landed (or whose target
     * row scrolled off-screen), so it stops overlaying the list and unhides the real card while
     * the underlying backdrop finishes settling smoothly.
     */
    internal var exitSettled by mutableStateOf(false)

    /** Fast-forwards an ongoing enter expansion when the user taps before it settles. */
    internal var enterFastForward by mutableStateOf(false)

    /** Live exit back-progress [0f..1f] while a slide route animates out, for underlying scrims. */
    internal var slideExitBackProgress: (() -> Float)? = null

    /** Live enter progress [0f..1f] while a slide route animates in, for underlying scrims. */
    internal var slideEnterProgress: (() -> Float)? = null

    /** Live enter progress [0f..1f] while a card-expand route animates in, for underlying backdrops. */
    internal var cardEnterProgress: (() -> Float)? = null

    /** Marks whether this card-expand entry has already started its opening backdrop transition. */
    internal var cardBackdropOpened = false

    /**
     * What the screen's `rememberSaveable` state (list positions, selected tabs) held when it left
     * composition under a route pushed on top, so it comes back where the user left it.
     */
    internal var savedState: Map<String, List<Any?>>? = null

    /**
     * The list positions and bar offsets the screen left behind, kept here because the saved state
     * above only restores in the composition slot it was filed from, and the page under a back
     * gesture is composed somewhere else.
     */
    internal val memory = PageMemory()

    private var hosts = 0
    private var removed = false

    /** Called while the entry's screen is composed, including during its exit animation. */
    internal fun attach() {
        hosts++
    }

    internal fun detach() {
        hosts--
        clearIfGone()
    }

    internal fun remove() {
        removed = true
        clearIfGone()
    }

    // A popped screen is still composed while it animates out; clearing then would let it
    // recreate its ViewModels in the emptied store.
    private fun clearIfGone() {
        if (removed && hosts == 0) viewModelStore.clear()
    }
}

private class NavigatorCore {
    val stack: SnapshotStateList<BackStackEntry> = mutableStateListOf(BackStackEntry(Route.Main))
    var nextZIndex = 1f
    var lastPopTime: Long = 0L
    var onMainBack: (() -> Boolean)? = null
    var mainBackAvailable: Boolean by mutableStateOf(false)
    var onBeforeNavigate: (() -> Unit)? = null
    var wide: Boolean by mutableStateOf(false)
    var activeBottomBarEntry: BottomBarEntry by mutableStateOf(BottomBarEntry.Home)

    fun allocateZIndex(): Float = nextZIndex++
}

/**
 * A back stack with optional wide-screen dual-pane routing. The main screen stays composed at the
 * bottom of the stack so its tabs keep their lists and scroll positions.
 *
 * When [wide] is active, non-fullscreen routes live in the right-hand pane stack (`1 until
 * [firstFullscreenIndex]`). Navigating from [mainPaneHost] replaces that pane stack; navigating
 * from inside the right pane pushes deeper inside the pane; fullscreen-only routes (image viewer,
 * login, web, etc.) overlay the full window above the split.
 */
class Navigator private constructor(
    private val core: NavigatorCore,
    private val fromMainPane: Boolean,
) {
    constructor() : this(NavigatorCore(), fromMainPane = false)

    val stack: SnapshotStateList<BackStackEntry> get() = core.stack

    /** Timestamp of the most recent pop, used to debounce rapid repeated back gestures. */
    val lastPopTime: Long get() = core.lastPopTime

    /** True while a route is stacked above the main screen. */
    val hasOverlay: Boolean get() = stack.size > 1

    /**
     * What back does on the main screen. Returns false when there is nothing left for the main
     * screen to go back to.
     */
    var onMainBack: (() -> Boolean)?
        get() = core.onMainBack
        set(value) { core.onMainBack = value }

    /**
     * Whether back on the main screen still has something to do there — returning to the 主页 tab.
     */
    var mainBackAvailable: Boolean
        get() = core.mainBackAvailable
        set(value) { core.mainBackAvailable = value }

    /** True while the host is currently rendering a dual-pane split layout. */
    var wide: Boolean
        get() = core.wide
        set(value) { core.wide = value }

    /** Currently active bottom bar tab, used by the host to decide dual-pane eligibility. */
    var activeBottomBarEntry: BottomBarEntry
        get() = core.activeBottomBarEntry
        set(value) { core.activeBottomBarEntry = value }

    internal var onBeforeNavigate: (() -> Unit)?
        get() = core.onBeforeNavigate
        set(value) { core.onBeforeNavigate = value }

    /**
     * Index of the first route that must cover the whole window above the split pane.
     * Equals [stack].size when no fullscreen overlay is present.
     */
    val firstFullscreenIndex: Int
        get() {
            if (!wide || stack.isEmpty() || stack[0].route !is Route.Main) return 0
            for (i in 1 until stack.size) {
                if (stack[i].route.isFullscreenOnlyRoute()) return i
            }
            return stack.size
        }

    /** Routes currently hosted inside the right-hand pane stack (excluding Main and overlays). */
    val paneEntries: List<BackStackEntry>
        get() {
            val cutoff = firstFullscreenIndex
            return if (cutoff <= 1) emptyList() else stack.subList(1, cutoff).toList()
        }

    /** Top route hosted in the right-hand pane, or null when the split pane is empty/inactive. */
    val paneEntry: BackStackEntry?
        get() = paneEntries.lastOrNull()

    fun isPaneEntry(entry: BackStackEntry): Boolean {
        val cutoff = firstFullscreenIndex
        if (cutoff <= 1) return false
        for (i in 1 until cutoff) {
            if (stack[i] === entry) return true
        }
        return false
    }

    /** Returns a host sharing this stack that treats pushes as replacing the right pane root. */
    fun mainPaneHost(): Navigator =
        if (fromMainPane) this else Navigator(core, fromMainPane = true)

    /** Closes all routes currently hosted inside the right-hand pane without disturbing overlays. */
    fun dismissPane(): Boolean {
        val cutoff = firstFullscreenIndex
        if (cutoff <= 1) return false
        onBeforeNavigate?.invoke()
        core.lastPopTime = System.currentTimeMillis()
        for (i in cutoff - 1 downTo 1) {
            stack[i].popped = true
            stack.removeAt(i).remove()
        }
        return true
    }

    /** [origin] is the element the page grows out of, and shrinks back into on pop. */
    fun push(route: Route, origin: ExpandOrigin? = null) {
        onBeforeNavigate?.invoke()
        val inSplitBase = wide &&
            stack.firstOrNull()?.route is Route.Main &&
            firstFullscreenIndex == stack.size &&
            !route.isFullscreenOnlyRoute()
        if (inSplitBase && fromMainPane && paneEntries.isNotEmpty()) {
            val existing = paneEntries
            if (existing.size == 1 && existing[0].route == route) return
            for (i in stack.lastIndex downTo 1) {
                stack[i].popped = true
                stack.removeAt(i).remove()
            }
            stack.add(BackStackEntry(route, origin, zIndex = core.allocateZIndex()))
            return
        }
        if (route is Route.Feed) trimReadingStack()
        stack.add(BackStackEntry(route, origin, zIndex = core.allocateZIndex()))
    }

    /**
     * Reading a feed can lead to another one, and the stack would otherwise grow for as long as the
     * reader keeps tapping. The oldest reading page drops off; the main screen at the bottom and
     * everything opened from a feed stay.
     */
    private fun trimReadingStack() {
        val reading = stack.filter { it.route is Route.Feed }
        if (reading.size < MaxReadingStack) return
        val oldest = reading.first()
        stack.remove(oldest)
        oldest.remove()
    }

    /** Replaces the top route, so a search can turn into a result without stacking twice. */
    fun replace(route: Route) {
        onBeforeNavigate?.invoke()
        if (stack.size > 1) {
            val old = stack[stack.lastIndex]
            stack[stack.lastIndex] = BackStackEntry(route, zIndex = core.allocateZIndex())
            old.remove()
        } else {
            if (route is Route.Feed) trimReadingStack()
            stack.add(BackStackEntry(route, zIndex = core.allocateZIndex()))
        }
    }

    fun pop(): Boolean {
        if (stack.size <= 1) return false
        onBeforeNavigate?.invoke()
        core.lastPopTime = System.currentTimeMillis()
        stack[stack.lastIndex].popped = true
        stack.removeAt(stack.lastIndex).remove()
        return true
    }

    /** Removes the top entry immediately after a self-driven exit animation (e.g. drag-to-dismiss). */
    fun popImmediate(): Boolean {
        if (stack.size <= 1) return false
        stack[stack.lastIndex].previewed = true
        return pop()
    }

    fun popToMain() {
        if (stack.size <= 1) return
        onBeforeNavigate?.invoke()
        core.lastPopTime = System.currentTimeMillis()
        while (stack.size > 1) {
            stack[stack.lastIndex].popped = true
            stack.removeAt(stack.lastIndex).remove()
        }
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("Navigator not provided") }

/**
 * The main tabs' pager. A tab reads it to tell whether it is the one on screen — 关注 keeps its
 * in-place search only while it is, so a search left open behind a tab switch cannot take the back
 * press meant for the tab the user actually went to.
 */
val LocalMainPager = staticCompositionLocalOf<PagerState?> { null }

/** How many reading pages the back stack keeps; older ones drop off as new ones open. */
private const val MaxReadingStack = 8

@Composable
fun rememberNavigator(): Navigator = androidx.compose.runtime.remember { Navigator() }
