package app.awavenue.c001apk.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpandTransitionTest {

    @Test
    fun navigatorAllocatesMonotonicZIndexAcrossNestedPushPopReplaceAndTrim() {
        val navigator = Navigator()
        val main = navigator.stack.first()
        assertEquals(0f, main.zIndex)

        navigator.push(Route.User("100"))
        val user = navigator.stack.last()
        assertTrue(user.zIndex > main.zIndex)

        navigator.push(Route.Feed("200"))
        val feed1 = navigator.stack.last()
        assertTrue(feed1.zIndex > user.zIndex)

        navigator.push(Route.ImageView(listOf("https://example.com/a.jpg")))
        val image = navigator.stack.last()
        assertTrue(image.zIndex > feed1.zIndex)

        // Returning through nested routes preserves strictly higher zIndex on the popped entry
        assertTrue(navigator.pop())
        assertTrue(image.popped)
        assertTrue(image.zIndex > feed1.zIndex)

        assertTrue(navigator.pop())
        assertTrue(feed1.popped)
        assertTrue(feed1.zIndex > user.zIndex)

        // Re-pushing another post from the returned-to User screen must stay above User
        navigator.push(Route.Feed("201"))
        val feed2 = navigator.stack.last()
        assertTrue(feed2.zIndex > user.zIndex)
        assertTrue(feed2.zIndex > feed1.zIndex)

        // Replacing an overlay and replacing from Main both keep increasing zIndex
        navigator.replace(Route.SearchResult(keyword = "coui", title = "coui"))
        val replacedOverlay = navigator.stack.last()
        assertTrue(replacedOverlay.zIndex > feed2.zIndex)

        navigator.popToMain()
        assertEquals(1, navigator.stack.size)
        assertEquals(0f, navigator.stack.first().zIndex)
        assertTrue(user.popped)
        assertTrue(replacedOverlay.popped)

        navigator.replace(Route.Search(title = "search"))
        val replacedFromMain = navigator.stack.last()
        assertTrue(replacedFromMain.zIndex > replacedOverlay.zIndex)

        // trimReadingStack drops older reading pages without resetting zIndex monotonicity
        var prevZ = replacedFromMain.zIndex
        repeat(10) { i ->
            navigator.push(Route.Feed("trim-$i"))
            val current = navigator.stack.last()
            assertTrue(current.zIndex > prevZ)
            prevZ = current.zIndex
        }
    }

    @Test
    fun canDrawCardOverlayMatchesLayerBoundsAndScaleLimits() {
        assertTrue(canDrawCardOverlay(widthPx = 1000f, heightPx = 1800f, hostWidthPx = 1080f))

        // Tall card whose raw height <= 4096 but scaled height (3900 * 1.08 = 4212) > 4096
        assertFalse(canDrawCardOverlay(widthPx = 1000f, heightPx = 3900f, hostWidthPx = 1080f))

        // Exact boundary checks around MaxSnapshotDimensionPx (4096)
        assertTrue(canDrawCardOverlay(widthPx = 1000f, heightPx = 3792f, hostWidthPx = 1080f))
        assertFalse(canDrawCardOverlay(widthPx = 1000f, heightPx = 3800f, hostWidthPx = 1080f))

        // Invalid dimensions are always rejected
        assertFalse(canDrawCardOverlay(widthPx = 0f, heightPx = 100f, hostWidthPx = 1080f))
        assertFalse(canDrawCardOverlay(widthPx = 100f, heightPx = -1f, hostWidthPx = 1080f))
        assertFalse(canDrawCardOverlay(widthPx = 100f, heightPx = 100f, hostWidthPx = 0f))
        assertFalse(canDrawCardOverlay(widthPx = Float.NaN, heightPx = 100f, hostWidthPx = 1080f))
        assertFalse(canDrawCardOverlay(widthPx = 100f, heightPx = Float.POSITIVE_INFINITY, hostWidthPx = 1080f))
    }

    @Test
    fun canDrawCardWithinHostFallsBackToRawLimitsBeforeHostMeasure() {
        assertTrue(canDrawCardWithinHost(widthPx = 1000f, heightPx = 1800f, hostWidthPx = 0f))
        assertTrue(
            canDrawCardWithinHost(
                widthPx = 1000f,
                heightPx = MaxSnapshotDimensionPx.toFloat(),
                hostWidthPx = 0f,
            ),
        )
        assertFalse(
            canDrawCardWithinHost(
                widthPx = 1000f,
                heightPx = (MaxSnapshotDimensionPx + 1).toFloat(),
                hostWidthPx = 0f,
            ),
        )
        assertFalse(canDrawCardWithinHost(widthPx = 0f, heightPx = 100f, hostWidthPx = 0f))
        assertFalse(canDrawCardWithinHost(widthPx = Float.NaN, heightPx = 100f, hostWidthPx = 0f))

        // Once hostWidthPx is known, it delegates to scaled overlay bounds
        assertFalse(canDrawCardWithinHost(widthPx = 1000f, heightPx = 3900f, hostWidthPx = 1080f))
        assertTrue(canDrawCardWithinHost(widthPx = 1000f, heightPx = 1800f, hostWidthPx = 1080f))
    }

    @Test
    fun originSlotUsesBackStackEntryIdentityAndRowKey() {
        val entryA = BackStackEntry(Route.User("123"), zIndex = 1f)
        val entryB = BackStackEntry(Route.User("123"), zIndex = 2f)

        assertEquals(OriginSlot(entryA, "feed-1"), OriginSlot(entryA, "feed-1"))
        assertNotEquals(OriginSlot(entryA, "feed-1"), OriginSlot(entryB, "feed-1"))
        assertNotEquals(OriginSlot(entryA, "feed-1"), OriginSlot(entryA, "feed-2"))

        val visibility = ExpandOriginVisibility(
            stack = listOf(BackStackEntry(Route.Main), entryA),
            leavingEntries = emptyList(),
            paneEntry = { null },
        )
        assertEquals(0f, visibility.hostWidthPx)
        visibility.hostWidthPx = 1080f
        assertEquals(1080f, visibility.hostWidthPx)
    }

    @Test
    fun shouldSettleCardExitOnScrollOnlySettlesActiveLeavingCardExpand() {
        assertTrue(
            shouldSettleCardExitOnScroll(
                popped = true,
                isCardExpand = true,
                previewed = false,
                fastForwarded = false,
                exitSettled = false,
                inStack = false,
            ),
        )
        assertFalse(
            shouldSettleCardExitOnScroll(
                popped = false,
                isCardExpand = true,
                previewed = false,
                fastForwarded = false,
                exitSettled = false,
                inStack = false,
            ),
        )
        assertFalse(
            shouldSettleCardExitOnScroll(
                popped = true,
                isCardExpand = false,
                previewed = false,
                fastForwarded = false,
                exitSettled = false,
                inStack = false,
            ),
        )
        assertFalse(
            shouldSettleCardExitOnScroll(
                popped = true,
                isCardExpand = true,
                previewed = true,
                fastForwarded = false,
                exitSettled = false,
                inStack = false,
            ),
        )
        assertFalse(
            shouldSettleCardExitOnScroll(
                popped = true,
                isCardExpand = true,
                previewed = false,
                fastForwarded = true,
                exitSettled = false,
                inStack = false,
            ),
        )
        assertFalse(
            shouldSettleCardExitOnScroll(
                popped = true,
                isCardExpand = true,
                previewed = false,
                fastForwarded = false,
                exitSettled = true,
                inStack = false,
            ),
        )
        assertFalse(
            shouldSettleCardExitOnScroll(
                popped = true,
                isCardExpand = true,
                previewed = false,
                fastForwarded = false,
                exitSettled = false,
                inStack = true,
            ),
        )
    }

    @Test
    fun settleLeavingCardExpandsSkipsNonCardExpandAndActiveEntries() {
        val main = BackStackEntry(Route.Main, zIndex = 0f)
        val activeFeed = BackStackEntry(Route.Feed("active"), zIndex = 1f)
        val poppedSlide = BackStackEntry(Route.User("42"), origin = null, zIndex = 2f).apply {
            popped = true
        }
        val poppedImage = BackStackEntry(Route.ImageView(listOf("https://example.com/a.jpg")), zIndex = 3f).apply {
            popped = true
        }
        val previewedPending = BackStackEntry(Route.Feed("previewed"), zIndex = 4f).apply {
            popped = true
            previewed = true
        }
        val fastForwardedPending = BackStackEntry(Route.Feed("ff"), zIndex = 5f).apply {
            popped = true
            fastForwarded = true
        }

        val stack = listOf(main, activeFeed)
        settleLeavingCardExpands(
            leavingEntries = listOf(activeFeed, poppedSlide, poppedImage),
            pendingEntry = previewedPending,
            stack = stack,
        )
        settleLeavingCardExpands(
            leavingEntries = emptyList(),
            pendingEntry = fastForwardedPending,
            stack = stack,
        )

        assertFalse(activeFeed.exitSettled)
        assertFalse(poppedSlide.exitSettled)
        assertFalse(poppedImage.exitSettled)
        assertFalse(previewedPending.exitSettled)
        assertFalse(fastForwardedPending.exitSettled)
    }

    @Test
    fun appBarBoundsKeepsPerRouteHeightsAcrossNestedPages() {
        val bounds = AppBarBounds()
        val topicRoute = Route.Topic("小米 15")
        val productRoute = Route.Product("12345")
        val userRoute = Route.User("42")

        bounds.reportPage(topicRoute, 280f)
        bounds.reportPage(productRoute, 260f)
        bounds.reportPage(userRoute, 190f)
        // Non-positive measurements must not erase an already measured bar height.
        bounds.reportPage(topicRoute, 0f)
        bounds.reportPage(Route.Topic("unmeasured"), -12f)

        assertEquals(280f, bounds.bottomFor(topicRoute), 0.01f)
        assertEquals(260f, bounds.bottomFor(productRoute), 0.01f)
        assertEquals(190f, bounds.bottomFor(userRoute), 0.01f)
        assertEquals(0f, bounds.bottomFor(Route.Topic("unmeasured")), 0.01f)
        assertEquals(0f, bounds.bottomFor(Route.Main), 0.01f)
    }

    @Test
    fun computeListScrollTargetHandlesDirectHitSpacingGapAndTopClamp() {
        // Card top is already below barBottom: no alignment needed.
        assertNull(
            computeListScrollTarget(
                visibleItems = listOf(VisibleItemSpan(index = 0, offset = -150, size = 200)),
                cardTop = 320f,
                barBottom = 300f,
            ),
        )

        // Direct hit inside visible item 0 (targetOffset = -80 in [-150, 50)).
        assertEquals(
            ListScrollTarget(index = 0, offset = 70),
            computeListScrollTarget(
                visibleItems = listOf(
                    VisibleItemSpan(index = 0, offset = -150, size = 200),
                    VisibleItemSpan(index = 1, offset = 70, size = 300),
                ),
                cardTop = 220f,
                barBottom = 300f,
            ),
        )

        // Spacing gap between item 0 (ends at -100) and item 1 (starts at -70): targetOffset = -85.
        assertEquals(
            ListScrollTarget(index = 0, offset = 200),
            computeListScrollTarget(
                visibleItems = listOf(
                    VisibleItemSpan(index = 0, offset = -300, size = 200),
                    VisibleItemSpan(index = 1, offset = -70, size = 300),
                ),
                cardTop = 215f,
                barBottom = 300f,
            ),
        )

        // Clamps to (0, 0) when item 0 is partially scrolled and target lies above it.
        assertEquals(
            ListScrollTarget(index = 0, offset = 0),
            computeListScrollTarget(
                visibleItems = listOf(VisibleItemSpan(index = 0, offset = -50, size = 200)),
                cardTop = 180f,
                barBottom = 300f,
            ),
        )

        // Cannot infer target if item 0 is already offscreen above a non-zero first visible index.
        assertNull(
            computeListScrollTarget(
                visibleItems = listOf(VisibleItemSpan(index = 2, offset = -40, size = 200)),
                cardTop = 180f,
                barBottom = 300f,
            ),
        )
    }
}
