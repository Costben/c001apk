package app.awavenue.c001apk.ui.nav

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import app.awavenue.c001apk.ui.image.restSize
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

    @Test
    fun resolveNavLayersSplitsImageOverlayFromUnderlyingRoutes() {
        val main = BackStackEntry(Route.Main, zIndex = 0f)
        val topic = BackStackEntry(Route.Topic("今日热点"), zIndex = 1f)
        val feed = BackStackEntry(Route.Feed("123"), zIndex = 2f)
        val image = BackStackEntry(Route.ImageView(listOf("https://example.com/a.jpg")), zIndex = 3f)

        assertEquals(
            NavLayers(imageOverlay = null, paneEntry = null, pageOverlay = null),
            resolveNavLayers(listOf(main), wide = false),
        )
        assertEquals(
            NavLayers(imageOverlay = image, paneEntry = null, pageOverlay = null),
            resolveNavLayers(listOf(main, image), wide = false),
        )
        assertEquals(
            NavLayers(imageOverlay = image, paneEntry = null, pageOverlay = topic),
            resolveNavLayers(listOf(main, topic, image), wide = false),
        )
        assertEquals(
            NavLayers(imageOverlay = image, paneEntry = null, pageOverlay = topic),
            resolveNavLayers(listOf(main, topic, image), wide = true),
        )
        assertEquals(
            NavLayers(imageOverlay = image, paneEntry = feed, pageOverlay = null),
            resolveNavLayers(listOf(main, feed, image), wide = true),
        )
        assertEquals(
            NavLayers(imageOverlay = image, paneEntry = null, pageOverlay = feed),
            resolveNavLayers(listOf(main, feed, image), wide = false),
        )
        assertEquals(
            NavLayers(imageOverlay = null, paneEntry = null, pageOverlay = feed),
            resolveNavLayers(listOf(main, topic, image, feed), wide = false),
        )
        assertEquals(
            NavLayers(imageOverlay = null, paneEntry = feed, pageOverlay = null),
            resolveNavLayers(listOf(main, topic, image, feed), wide = true),
        )
    }

    @Test
    fun hasActiveOriginMatchAndSlotRespectActiveAndSettledStates() {
        val main = BackStackEntry(Route.Main, zIndex = 0f)
        val topic = BackStackEntry(Route.Topic("今日热点"), zIndex = 1f)
        val feedFromTopic = BackStackEntry(Route.Feed("100"), zIndex = 2f)

        assertFalse(
            hasActiveOriginMatch(
                stack = listOf(main, topic),
                leavingEntries = emptyList(),
                pane = null,
                currentEntry = topic,
            ) { it === feedFromTopic },
        )
        assertTrue(
            hasActiveOriginMatch(
                stack = listOf(main, topic, feedFromTopic),
                leavingEntries = emptyList(),
                pane = null,
                currentEntry = topic,
            ) { it === feedFromTopic },
        )
        assertFalse(
            hasActiveOriginMatch(
                stack = listOf(main, topic, feedFromTopic),
                leavingEntries = emptyList(),
                pane = feedFromTopic,
                currentEntry = topic,
            ) { it === feedFromTopic },
        )

        val leaving = BackStackEntry(Route.Feed("101"), zIndex = 3f).apply { popped = true }
        assertTrue(
            hasActiveOriginMatch(
                stack = listOf(main, topic),
                leavingEntries = listOf(leaving),
                pane = null,
                currentEntry = topic,
            ) { it === leaving },
        )

        leaving.exitSettled = true
        assertFalse(
            hasActiveOriginMatch(
                stack = listOf(main, topic),
                leavingEntries = listOf(leaving),
                pane = null,
                currentEntry = topic,
            ) { it === leaving },
        )

        val fastForwarded = BackStackEntry(Route.Feed("102"), zIndex = 4f).apply { fastForwarded = true }
        val previewed = BackStackEntry(Route.Feed("103"), zIndex = 5f).apply { previewed = true }
        assertFalse(
            hasActiveOriginMatch(
                stack = listOf(main, topic),
                leavingEntries = listOf(fastForwarded, previewed),
                pane = null,
                currentEntry = topic,
            ) { true },
        )

        assertTrue(matchesOriginSlot(true, null, null, null, null))
        assertFalse(matchesOriginSlot(false, main, main, "row-1", "row-1"))
        assertTrue(matchesOriginSlot(false, topic, topic, "row-1", "row-1"))
        assertFalse(matchesOriginSlot(false, topic, feedFromTopic, "row-1", "row-1"))
        assertFalse(matchesOriginSlot(false, topic, topic, null, null))
    }

    @Test
    fun restSizeGuardsInvalidAndZeroDimensions() {
        assertEquals(Size.Zero, restSize(0f, 1000f, 1.5f))
        assertEquals(Size.Zero, restSize(1080f, 0f, 1.5f))
        assertEquals(Size.Zero, restSize(1080f, 2400f, 0f))
        assertEquals(Size.Zero, restSize(1080f, 2400f, Float.NaN))
        assertEquals(Size.Zero, restSize(1080f, 2400f, -0.5f))

        assertEquals(Size(1080f, 1080f), restSize(1080f, 2400f, 1f))
        assertEquals(Size(1080f, 5400f), restSize(1080f, 2400f, 0.2f))
    }

    @Test
    fun isMainScreenOccludedCoversOnlySettledOpaqueOverlay() {
        val topic = BackStackEntry(Route.Topic("今日热点"), zIndex = 1f)
        val feedPane = BackStackEntry(Route.Feed("123"), zIndex = 1f)

        // Home only or ImageView directly on Home never occludes MainScreen.
        assertFalse(
            isMainScreenOccluded(
                paneEntry = null,
                activePage = null,
                stackSize = 1,
                gestureEntry = null,
                revealing = false,
                hasLeavingSlide = false,
                hasLeavingCardExpand = false,
                cardBackdropTailOnMain = false,
            ),
        )

        // Wide split pane keeps MainScreen visible beside the pane.
        assertFalse(
            isMainScreenOccluded(
                paneEntry = feedPane,
                activePage = topic.apply { shown = true },
                stackSize = 2,
                gestureEntry = null,
                revealing = false,
                hasLeavingSlide = false,
                hasLeavingCardExpand = false,
                cardBackdropTailOnMain = false,
            ),
        )

        val slideEntry = BackStackEntry(Route.Topic("今日热点"), zIndex = 1f)
        assertFalse(
            isMainScreenOccluded(
                paneEntry = null,
                activePage = slideEntry,
                stackSize = 2,
                gestureEntry = null,
                revealing = false,
                hasLeavingSlide = false,
                hasLeavingCardExpand = false,
                cardBackdropTailOnMain = false,
            ),
        )
        slideEntry.shown = true
        // Null or in-flight slideEnterProgress stays visible.
        assertFalse(
            isMainScreenOccluded(
                paneEntry = null,
                activePage = slideEntry,
                stackSize = 2,
                gestureEntry = null,
                revealing = false,
                hasLeavingSlide = false,
                hasLeavingCardExpand = false,
                cardBackdropTailOnMain = false,
            ),
        )
        slideEntry.slideEnterProgress = { 0.5f }
        assertFalse(
            isMainScreenOccluded(
                paneEntry = null,
                activePage = slideEntry,
                stackSize = 2,
                gestureEntry = null,
                revealing = false,
                hasLeavingSlide = false,
                hasLeavingCardExpand = false,
                cardBackdropTailOnMain = false,
            ),
        )
        slideEntry.slideEnterProgress = { 1f }
        assertTrue(
            isMainScreenOccluded(
                paneEntry = null,
                activePage = slideEntry,
                stackSize = 2,
                gestureEntry = null,
                revealing = false,
                hasLeavingSlide = false,
                hasLeavingCardExpand = false,
                cardBackdropTailOnMain = false,
            ),
        )

        // Predictive back on stackSize == 2 reveals MainScreen; on stackSize == 3 (Topic + ImageView) it does not.
        assertFalse(
            isMainScreenOccluded(
                paneEntry = null,
                activePage = slideEntry,
                stackSize = 2,
                gestureEntry = slideEntry,
                revealing = true,
                hasLeavingSlide = false,
                hasLeavingCardExpand = false,
                cardBackdropTailOnMain = false,
            ),
        )
        assertTrue(
            isMainScreenOccluded(
                paneEntry = null,
                activePage = slideEntry,
                stackSize = 3,
                gestureEntry = BackStackEntry(Route.ImageView(listOf("https://example.com/a.jpg")), zIndex = 2f),
                revealing = true,
                hasLeavingSlide = false,
                hasLeavingCardExpand = false,
                cardBackdropTailOnMain = false,
            ),
        )

        // Any active exit/tail transition keeps MainScreen drawing.
        assertFalse(
            isMainScreenOccluded(
                paneEntry = null,
                activePage = slideEntry,
                stackSize = 2,
                gestureEntry = null,
                revealing = false,
                hasLeavingSlide = true,
                hasLeavingCardExpand = false,
                cardBackdropTailOnMain = false,
            ),
        )
        assertFalse(
            isMainScreenOccluded(
                paneEntry = null,
                activePage = slideEntry,
                stackSize = 2,
                gestureEntry = null,
                revealing = false,
                hasLeavingSlide = false,
                hasLeavingCardExpand = true,
                cardBackdropTailOnMain = false,
            ),
        )
        assertFalse(
            isMainScreenOccluded(
                paneEntry = null,
                activePage = slideEntry,
                stackSize = 2,
                gestureEntry = null,
                revealing = false,
                hasLeavingSlide = false,
                hasLeavingCardExpand = false,
                cardBackdropTailOnMain = true,
            ),
        )
    }

    @Test
    fun computeExpandClipGeometryMatchesFrameScaleHeightAndCornerInterpolation() {
        val host = Size(1272f, 2772f)
        val bounds = Rect(38f, 400f, 1234f, 1000f) // 1196 x 600
        val start = checkNotNull(
            computeExpandClipGeometry(
                bounds = bounds,
                hostSize = host,
                progress = 0f,
                originRadiusPx = 48f,
                screenRadiusPx = 140f,
            ),
        )
        assertEquals(1196f / 1272f, start.scale, 1e-4f)
        assertEquals(600f / start.scale, start.unscaledHeight, 1e-2f)
        assertEquals(48f / start.scale, start.unscaledRadiusPx, 1e-2f)

        val end = checkNotNull(
            computeExpandClipGeometry(
                bounds = bounds,
                hostSize = host,
                progress = 1f,
                originRadiusPx = 48f,
                screenRadiusPx = 140f,
            ),
        )
        assertEquals(1f, end.scale, 1e-4f)
        assertEquals(2772f, end.unscaledHeight, 1e-2f)
        assertEquals(140f, end.unscaledRadiusPx, 1e-2f)

        assertNull(computeExpandClipGeometry(bounds, Size(0f, 2772f), 0.5f, 48f, 140f))
        assertTrue(canUseGpuExpandMask(host))
        assertFalse(canUseGpuExpandMask(Size(5000f, 2772f)))
    }

    @Test
    fun unifiedExpandFrameScaleCropAndBottomBarHandoffMatchCobo() {
        val density = androidx.compose.ui.unit.Density(3f)
        val tallBounds = Rect(36f, 240f, 1044f, 2800f)
        val bounce = with(density) {
            computeExpandFrame(
                bounds = tallBounds,
                stageWidth = 1080f,
                stageHeight = 2400f,
                dragOffset = androidx.compose.ui.geometry.Offset.Zero,
                p = -0.015f,
                exiting = true,
            )
        }
        assertTrue(bounce.width < tallBounds.width)
        assertTrue(bounce.height < tallBounds.height)

        assertEquals(
            0.9f,
            computeExpandScale(
                frameWidth = 900f,
                frameHeight = 3600f,
                visibleWidth = 1000f,
                visibleHeight = 2000f,
                cropDetailCard = true,
            ),
            1e-4f,
        )
        assertEquals(
            0.9f,
            computeExpandScale(
                frameWidth = 900f,
                frameHeight = 3600f,
                visibleWidth = 1000f,
                visibleHeight = 2000f,
                cropDetailCard = false,
            ),
            1e-4f,
        )

        val exitFolded = computeDetailExpandCrop(
            enabled = true,
            leftInsetPx = 36f,
            rightInsetPx = 36f,
            topInsetPx = 180f,
            p = 0.24f,
            exiting = true,
        )
        assertEquals(36f, exitFolded.left, 1e-2f)
        assertEquals(36f, exitFolded.right, 1e-2f)
        assertEquals(180f, exitFolded.top, 1e-2f)

        val bar = AppBarBounds().apply { reportBottomBar(top = 2100f, height = 220f) }
        val overlapping = Rect(36f, 240f, 1044f, 2400f)
        val clear = Rect(36f, 240f, 1044f, 2000f)
        assertFalse(bar.acceptsReturningCard(overlapping, ExpandReturnFadeStart + 0.01f))
        assertTrue(bar.acceptsReturningCard(overlapping, ExpandReturnFadeStart))
        assertTrue(bar.acceptsReturningCard(overlapping, -0.015f))
        assertFalse(bar.acceptsReturningCard(clear, 0.1f))
    }
}
