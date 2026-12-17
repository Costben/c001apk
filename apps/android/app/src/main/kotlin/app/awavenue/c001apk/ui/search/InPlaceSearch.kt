package app.awavenue.c001apk.ui.search

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.LocalOverlayBackHandler
import app.awavenue.c001apk.ui.nav.LocalRouteTransition
import app.awavenue.c001apk.ui.theme.ChromeDensity
import io.github.suqi8.coui.kmp.basic.BindTopAppBarScrollReset
import io.github.suqi8.coui.kmp.basic.COUIScrollBehavior
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.ProvideAppBarMaterialRecorder
import io.github.suqi8.coui.kmp.basic.ScrollBehavior
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.TopAppBarState
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBar
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarState
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayeredBackdrop
import io.github.suqi8.coui.kmp.theme.COUITheme

/**
 * The search 首页 and 关注 run in place: the bar's search key stretches into the field, the history
 * fades in under it, and a submitted keyword lists its results on the same layer instead of pushing
 * a search page.
 *
 * The state owns the choices (keyword, content type, order), the pager the results scroll in and the
 * two fades the bar reads while searching, so both pages step back through the search the same way.
 */
@Stable
internal class InPlaceSearchState internal constructor(
    private val expandedState: MutableState<Boolean>,
    private val queryState: MutableState<String>,
    private val submittedState: MutableState<String?>,
    private val searchTypeState: MutableState<SearchType>,
    private val sortTypeState: MutableState<SearchSortType>,
    private val addHistory: (String) -> Unit,
    private val clearFieldFocus: () -> Unit,
    private val hideKeyboard: () -> Unit,
    val tabs: List<SearchContentType>,
    val pagerState: PagerState,
    val scrollState: TopAppBarState,
    val scrollBehavior: ScrollBehavior,
    /** The page the search is scoped to, or null for a search of the whole site. */
    val pageType: String? = null,
    /** The id or title of that page. Ignored while [pageType] is null. */
    val pageParam: String? = null,
    /** The hint in the field. A scoped search names the page it searches. */
    val placeholder: String = "搜索",
) {
    /** The field is stretched over the bar, or the search key is resting in it. */
    var expanded by expandedState

    /** What the field holds. The results show [submitted] rather than this. */
    var query by queryState

    /** The keyword whose results are on screen; null while the history is. */
    var submitted by submittedState

    var searchType by searchTypeState
    var sortType by sortTypeState

    /**
     * 0 → 1 as the search opens. Read from draw lambdas and graphics layers, never during
     * composition, so opening the search never recomposes the page behind it.
     */
    val searchFade = Animatable(if (expandedState.value) 1f else 0f)

    /** 0 → 1 as the results replace the history. */
    val resultsFade = Animatable(if (submittedState.value != null) 1f else 0f)

    val resultsShown by derivedStateOf { resultsFade.value > 0f }
    val historyGone by derivedStateOf { resultsFade.value >= 1f }

    fun close() {
        query = ""
        submitted = null
        expanded = false
    }

    fun onQueryChange(text: String) {
        query = text
        // Clearing the field goes back to the history.
        if (text.isEmpty()) submitted = null
    }

    fun submit(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        // The results are what the user is reading now: a field that kept the focus would leave the
        // caret blinking over them.
        clearFieldFocus()
        hideKeyboard()
        addHistory(text)
        query = text
        if (text != submitted) scrollState.contentOffset = 0f
        submitted = text
    }
}

/**
 * The state the pages share, kept across configuration changes: an account switch rebuilds the
 * main screen and with it this state, which is what an account-own search needs.
 *
 * [pageType] and [pageParam] scope the search to one page (a topic, a product) the way the old
 * search page did. Left out, the search covers the whole site.
 */
@Composable
internal fun rememberInPlaceSearchState(
    pageType: String? = null,
    pageParam: String? = null,
    placeholder: String = "搜索",
): InPlaceSearchState {
    val app = LocalApp.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val expanded = rememberSaveable { mutableStateOf(false) }
    val query = rememberSaveable { mutableStateOf("") }
    // The keyword the results are showing; null while the history is.
    val submitted = rememberSaveable { mutableStateOf<String?>(null) }
    val searchType = rememberSaveable { mutableStateOf(SearchType.All) }
    val sortType = rememberSaveable { mutableStateOf(SearchSortType.Dateline) }
    // A search scoped to one page only has 动态 to list; a site-wide search has every type.
    val tabs = if (pageType == null) SearchContentType.entries else listOf(SearchContentType.Feed)
    val pagerState = rememberPagerState { tabs.size }
    // The results never collapse the bar; the state only tracks how far the list has scrolled,
    // which drives the bar's material the way a stream's scroll does.
    val scrollState = rememberTopAppBarState(initialHeightOffsetLimit = 0f)
    val scrollBehavior = COUIScrollBehavior(state = scrollState)
    val state = remember(
        expanded,
        query,
        submitted,
        searchType,
        sortType,
        pagerState,
        scrollState,
        pageType,
        pageParam,
        placeholder,
    ) {
        InPlaceSearchState(
            expandedState = expanded,
            queryState = query,
            submittedState = submitted,
            searchTypeState = searchType,
            sortTypeState = sortType,
            addHistory = { app.searchHistory.add(it) },
            clearFieldFocus = { focusManager.clearFocus() },
            hideKeyboard = { keyboard?.hide() },
            tabs = tabs,
            pagerState = pagerState,
            scrollState = scrollState,
            scrollBehavior = scrollBehavior,
            pageType = pageType,
            pageParam = pageParam,
            placeholder = placeholder,
        )
    }
    LaunchedEffect(state.expanded) {
        state.searchFade.animateTo(if (state.expanded) 1f else 0f, tween(220))
    }
    LaunchedEffect(state.submitted != null) {
        state.resultsFade.animateTo(if (state.submitted != null) 1f else 0f, tween(220))
    }
    return state
}

/**
 * The bar the search runs in: the round key at rest, the field and the 取消 capsule once expanded.
 *
 * The two back steps that sit above the bar's own live here, registered after it so they win: back
 * from the results returns to the history first, and back with a page pushed over the search leaves
 * that page instead of closing the search under it.
 *
 * [titleContent] is the leading slot a page with its own title fills (a topic's back key and name);
 * it fades out under the field the way the title itself does. [showSearchButton] lets a page that
 * has nothing to search hide the key without taking the title out of the bar.
 *
 * [overlayAbove] says whether another page is stacked over this one. The main screen can read that
 * straight off the stack; a page that is itself pushed must count what sits above its own entry, or
 * back would leave the page instead of closing the search.
 */
@Composable
internal fun InPlaceSearchBar(
    state: InPlaceSearchState,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    extraActions: (@Composable RowScope.() -> Unit)? = null,
    showSearchButton: Boolean = true,
    titleContent: (@Composable () -> Unit)? = null,
    overlayAbove: Boolean? = null,
) {
    val navigator = LocalNavigator.current
    val preview = LocalRouteTransition.current?.preview == true
    val hasOverlay = overlayAbove ?: navigator.hasOverlay
    val covered = preview || hasOverlay
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val overlayBack = LocalOverlayBackHandler.current
    val usePredictiveOverlay = covered && overlayBack?.predictiveEnabled?.invoke() == true
    // COUI's TopAppBarSearchBar auto-requests focus and opens the IME whenever it enters
    // composition with expanded = true. When returning to a search page that already shows
    // results (or composing a predictive-back preview), intercept that automatic focus request
    // until the user explicitly touches the bar.
    var suppressAutoFocus by remember {
        mutableStateOf(state.expanded && (state.submitted != null || covered))
    }
    // [search-caret-fix-v2] 用户最近触摸搜索栏的时刻（初始很久以前），用于区分自动聚焦与点击。
    var lastBarTouchAt by remember { mutableStateOf(0L) }
    LaunchedEffect(state.expanded, preview, hasOverlay) {
        when {
            !state.expanded -> suppressAutoFocus = false
            !preview && hasOverlay -> {
                suppressAutoFocus = true
                keyboard?.hide()
                focusManager.clearFocus()
            }
        }
    }
    ChromeDensity {
        Box(
            modifier = modifier
                .fillMaxWidth()
                // [search-caret-fix-v2] 用「最近触摸时间」区分自动聚焦与用户点击，两全：
                // 返回时的自动聚焦（无触摸）被 cancelFocusChange 拦住、不弹键盘；用户点击文字（刚触摸）放行、光标可定位。
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.pressed }) {
                                suppressAutoFocus = false
                                lastBarTouchAt = System.currentTimeMillis()
                            }
                        }
                    }
                }
                .focusProperties {
                    canFocus = false
                    onEnter = {
                        // 自动聚焦：suppressAutoFocus 为真且非用户刚触摸 -> 拦；用户点击（300ms 内有触摸）-> 放行。
                        if (suppressAutoFocus && System.currentTimeMillis() - lastBarTouchAt > 300L) cancelFocusChange()
                    }
                }
                .focusTarget(),
        ) {
            TopAppBarSearchBar(
                query = state.query,
                onQueryChange = state::onQueryChange,
                // The field stays open while a page is pushed over it: coming back from a feed must
                // land on the results exactly as they were, not on a bar that collapsed and reopened.
                expanded = state.expanded,
                onExpandedChange = { state.expanded = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = state.placeholder,
                cancelText = "取消",
                onSearch = state::submit,
                onCancel = state::close,
                searchButtonContentDescription = "搜索",
                showSearchButton = showSearchButton,
                backdrop = backdrop,
                // Embedded: the bar's own material is drawn behind it, not a capsule of its own.
                gradientColor = Color.Transparent,
                extraActions = extraActions,
                trailingIcon = {
                    SearchClearButton(
                        visible = state.query.isNotEmpty(),
                        onClick = { state.onQueryChange("") },
                    )
                },
                titleContent = titleContent,
            )
        }
        BackHandler(state.expanded && !covered && state.submitted != null) {
            state.submitted = null
        }
        BackHandler(state.expanded && covered && !usePredictiveOverlay) {
            overlayBack?.onImmediateBack?.invoke() ?: navigator.pop()
        }
        PredictiveBackHandler(enabled = state.expanded && usePredictiveOverlay) { progress ->
            overlayBack?.onPredictiveBack?.invoke(progress)
        }
    }
}

/**
 * The history and the results under the expanded field, on a surface of the page's own colour: the
 * list behind them is gone while the search is open, and only the results the user reads show.
 *
 * [topChrome] is the page's own row of content types for a bar that has no second row to put them
 * in: it floats over the results with no band of its own, so a scrolled row passes behind the chips
 * the way it does under a title instead of stopping at a painted edge. It is handed the backdrop the
 * results are recorded into, so a chip can frost what scrolls behind it: the row sits above that
 * layer, and a chip sampling a layer it is drawn into would read it while it is being recorded.
 */
@Composable
internal fun InPlaceSearchPanel(
    state: InPlaceSearchState,
    historyTop: Dp,
    resultContentPadding: PaddingValues,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    topChromeHeight: Dp = 0.dp,
    topChrome: (@Composable (Backdrop?) -> Unit)? = null,
) {
    val surface = COUITheme.colorScheme.surface
    val resultsBackdrop = rememberLayerBackdrop()
    BindTopAppBarScrollReset(state.scrollBehavior, enabled = state.expanded && state.resultsShown)
    AnimatedVisibility(
        visible = state.expanded,
        modifier = modifier,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(160)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(surface)
                // Swallow taps and drags while expanded, but let touches pass through immediately once closing.
                .then(
                    if (state.expanded) {
                        Modifier.clickable(interactionSource = null, indication = null) {}
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (!state.historyGone) {
                SearchHistorySection(
                    onPick = state::submit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 1f - state.resultsFade.value }
                        // Straight under the search field, whatever rows the bar carries below it.
                        .padding(top = historyTop)
                        .verticalScroll(rememberScrollState()),
                    bottomPadding = bottomPadding,
                )
            }
            val submitted = state.submitted
            if (submitted != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = state.resultsFade.value },
                ) {
                    // The results are recorded as a layer of their own, with the page's colour under
                    // them: a chip samples it to frost whatever scrolls behind its row. The row itself
                    // is drawn above this box, never inside it.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(surface)
                            .layerBackdrop(resultsBackdrop),
                    ) {
                        SearchResultPager(
                            query = submitted,
                            tabs = state.tabs,
                            pagerState = state.pagerState,
                            searchType = state.searchType,
                            sortType = state.sortType,
                            pageType = state.pageType,
                            pageParam = state.pageParam,
                            scrollBehavior = state.scrollBehavior,
                            contentPadding = resultContentPadding,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (topChrome != null) {
                        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                        val firstRowHeight = (historyTop - statusBar).coerceAtLeast(0.dp)
                        val secondRowHeight = (
                            topChromeHeight -
                                TwoRowTopAppBarDefaults.SecondRowGap -
                                TwoRowTopAppBarDefaults.SecondRowBottom
                            ).coerceAtLeast(0.dp)
                        val materialHeight = historyTop + topChromeHeight + TwoRowTopAppBarDefaults.ExtraHeight
                        val chromeLayer = rememberLayerBackdrop(upstream = resultsBackdrop)
                        val chromeBackdrop = rememberLayeredBackdrop(
                            parent = resultsBackdrop,
                            overlay = chromeLayer,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(materialHeight),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            CompositionLocalProvider(LocalEdgeToEdge provides true) {
                                ProvideAppBarMaterialRecorder(chromeLayer) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        TwoRowTopAppBar(
                                            modifier = Modifier.fillMaxWidth(),
                                            secondRow = { Spacer(Modifier.fillMaxWidth().height(secondRowHeight)) },
                                            firstRowHeight = firstRowHeight,
                                            secondRowHeight = secondRowHeight,
                                            containerColor = surface,
                                            backdrop = resultsBackdrop,
                                            platformRenderer = false,
                                        ) {
                                            Spacer(Modifier.fillMaxWidth().height(firstRowHeight))
                                        }
                                    }
                                }
                            }
                            Box(Modifier.padding(top = historyTop)) {
                                topChrome(chromeBackdrop)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact circular clear icon shown inside search fields when the query is non-empty, matching
 * COUI's native `InputField` clear affordance.
 */
@Composable
internal fun SearchClearButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(120)),
    ) {
        val circleColor = COUITheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.45f)
        Box(
            modifier = Modifier
                .padding(end = 2.dp)
                .size(34.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "清空搜索框" },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(18.dp)) {
                drawCircle(color = circleColor)
                val half = 3.6.dp.toPx()
                val stroke = 1.5.dp.toPx()
                drawLine(
                    color = Color.White,
                    start = Offset(center.x - half, center.y - half),
                    end = Offset(center.x + half, center.y + half),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White,
                    start = Offset(center.x - half, center.y + half),
                    end = Offset(center.x + half, center.y - half),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
