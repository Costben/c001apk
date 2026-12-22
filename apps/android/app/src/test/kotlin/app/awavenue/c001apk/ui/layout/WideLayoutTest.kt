package app.awavenue.c001apk.ui.layout

import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.nav.BackStackEntry
import app.awavenue.c001apk.ui.nav.Navigator
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.nav.SplitNavLayers
import app.awavenue.c001apk.ui.nav.resolveSplitNavLayers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class WideLayoutTest {

    @Test
    fun enumsParseKnownAndUnknownValuesSafely() {
        assertEquals(WideFeedLayoutMode.Waterfall, WideFeedLayoutMode.fromKey(null))
        assertEquals(WideFeedLayoutMode.Waterfall, WideFeedLayoutMode.fromKey("unknown"))
        assertEquals(WideFeedLayoutMode.Waterfall, WideFeedLayoutMode.fromKey("waterfall"))
        assertEquals(WideFeedLayoutMode.DualPane, WideFeedLayoutMode.fromKey("dual_pane"))

        assertEquals(PinchStepMode.OneByOne, PinchStepMode.fromCode(0))
        assertEquals(PinchStepMode.Continuous, PinchStepMode.fromCode(1))
        assertEquals(PinchStepMode.OneByOne, PinchStepMode.fromCode(99))

        assertEquals(PinchReflowStyle.ColorOsGallery, PinchReflowStyle.fromCode(8))
        assertEquals(PinchReflowStyle.ColorOsGallery, PinchReflowStyle.fromCode(-1))
        assertTrue(PinchReflowStyle.FocalContinuous.isContinuous)
        assertTrue(PinchReflowStyle.Dokar3Continuous.isContinuous)
        assertTrue(PinchReflowStyle.UiKitTransition.isContinuous)
        assertFalse(PinchReflowStyle.ColorOsGallery.isContinuous)
        assertFalse(PinchReflowStyle.ClassicBounce.isContinuous)
    }

    @Test
    fun foldableModeLocksPortraitOnOuterScreenAndAllowsWideWhenUnfolded() {
        assertEquals(
            AppOrientation.Portrait,
            resolveAppOrientation(allowLandscape = false, foldableMode = false, isLargeDisplay = true),
        )
        assertEquals(
            AppOrientation.Portrait,
            resolveAppOrientation(allowLandscape = true, foldableMode = true, isLargeDisplay = false),
        )
        assertEquals(
            AppOrientation.Unspecified,
            resolveAppOrientation(allowLandscape = true, foldableMode = true, isLargeDisplay = true),
        )
        assertEquals(
            AppOrientation.Unspecified,
            resolveAppOrientation(allowLandscape = true, foldableMode = false, isLargeDisplay = false),
        )

        assertFalse(resolveEffectiveWide(844f, allowLandscape = false, foldableMode = false, isLargeDisplay = true))
        assertFalse(resolveEffectiveWide(844f, allowLandscape = true, foldableMode = true, isLargeDisplay = false))
        assertTrue(resolveEffectiveWide(710f, allowLandscape = true, foldableMode = true, isLargeDisplay = true))
        assertTrue(resolveEffectiveWide(844f, allowLandscape = true, foldableMode = false, isLargeDisplay = false))
        assertFalse(resolveEffectiveWide(390f, allowLandscape = true, foldableMode = false, isLargeDisplay = false))
    }

    @Test
    fun columnAndLayoutResolversRespectModeAndFoldableState() {
        assertEquals(MinWideFeedColumns, resolveWaterfallColumns(0))
        assertEquals(3, resolveWaterfallColumns(3))
        assertEquals(MaxWideFeedColumns, resolveWaterfallColumns(99))

        val phone = ScreenConfig(screenWidth = 390.dp, screenHeight = 844.dp, isLandscape = false, isWide = false, isLargeDisplay = false)
        val landscapePhone = ScreenConfig(screenWidth = 844.dp, screenHeight = 390.dp, isLandscape = true, isWide = true, isLargeDisplay = false)
        val unfoldedFoldable = ScreenConfig(screenWidth = 840.dp, screenHeight = 760.dp, isLandscape = true, isWide = true, isLargeDisplay = true)

        assertEquals(1, resolveEffectiveFeedColumns(phone, foldableMode = true, landscapeColumns = 3, foldableColumns = 2))
        assertEquals(3, resolveEffectiveFeedColumns(landscapePhone, foldableMode = true, landscapeColumns = 3, foldableColumns = 2))
        assertEquals(2, resolveEffectiveFeedColumns(unfoldedFoldable, foldableMode = true, landscapeColumns = 3, foldableColumns = 2))
        assertEquals(3, resolveEffectiveFeedColumns(unfoldedFoldable, foldableMode = false, landscapeColumns = 3, foldableColumns = 2))

        assertTrue(shouldUseWaterfallFeed(isWide = true, mode = WideFeedLayoutMode.Waterfall, inDetailPane = false))
        assertFalse(shouldUseWaterfallFeed(isWide = true, mode = WideFeedLayoutMode.Waterfall, inDetailPane = true))
        assertFalse(shouldUseWaterfallFeed(isWide = true, mode = WideFeedLayoutMode.DualPane, inDetailPane = false))
        assertFalse(shouldUseWaterfallFeed(isWide = false, mode = WideFeedLayoutMode.Waterfall, inDetailPane = false))

        // Feed tabs honor mode; non-feed tabs stay dual-pane on wide; self-split tab handles its own split.
        assertFalse(resolveDualPane(isWide = true, mode = WideFeedLayoutMode.Waterfall, isFeedTab = true))
        assertTrue(resolveDualPane(isWide = true, mode = WideFeedLayoutMode.DualPane, isFeedTab = true))
        assertTrue(resolveDualPane(isWide = true, mode = WideFeedLayoutMode.Waterfall, isFeedTab = false))
        assertFalse(resolveDualPane(isWide = true, mode = WideFeedLayoutMode.DualPane, isFeedTab = false, isSelfSplitTab = true))
        assertFalse(resolveDualPane(isWide = false, mode = WideFeedLayoutMode.DualPane, isFeedTab = false))

        assertTrue(shouldSplitDetailScreen(isWide = true, inDetailPane = false, mode = WideFeedLayoutMode.Waterfall))
        assertFalse(shouldSplitDetailScreen(isWide = true, inDetailPane = true, mode = WideFeedLayoutMode.Waterfall))
        assertFalse(shouldSplitDetailScreen(isWide = true, inDetailPane = false, mode = WideFeedLayoutMode.DualPane))
        assertFalse(shouldSplitDetailScreen(isWide = false, inDetailPane = false, mode = WideFeedLayoutMode.Waterfall))
    }

    @Test
    fun navigatorSupportsNestedRightPaneStackAndFullscreenOverlays() {
        val nav = Navigator()
        val mainNav = nav.mainPaneHost()

        // Waterfall mode (wide = false): tapping feed pushes fullscreen, no pane entry.
        nav.wide = false
        nav.push(Route.Feed("1"))
        assertNull(nav.paneEntry)
        assertEquals(2, nav.stack.size)
        nav.pop()

        // Dual-pane mode: main-pane pushes replace right pane; right-pane pushes nest.
        nav.wide = true
        val feed1 = Route.Feed("10")
        mainNav.push(feed1)
        assertEquals(listOf<Route>(feed1), nav.paneEntries.map { it.route })

        val user = Route.User("42")
        nav.push(user)
        assertEquals(listOf<Route>(feed1, user), nav.paneEntries.map { it.route })
        assertEquals(3, nav.firstFullscreenIndex)

        val image = Route.ImageView(listOf("https://example.com/a.jpg"), 0)
        nav.push(image)
        assertEquals(3, nav.firstFullscreenIndex)
        assertEquals(listOf<Route>(feed1, user), nav.paneEntries.map { it.route })
        assertEquals(image, nav.stack.last().route)

        nav.pop()
        assertEquals(user, nav.paneEntry?.route)

        // Switching left-side selection replaces the whole right-pane stack.
        val feed2 = Route.Feed("20")
        mainNav.push(feed2)
        assertEquals(listOf<Route>(feed2), nav.paneEntries.map { it.route })

        assertTrue(nav.dismissPane())
        assertTrue(nav.paneEntries.isEmpty())
        assertSame(Route.Main, nav.stack.first().route)
    }

    @Test
    fun resolveSplitNavLayersSeparatesPaneAndFullscreenOverlays() {
        val main = BackStackEntry(Route.Main, zIndex = 0f)
        val feed = BackStackEntry(Route.Feed("1"), zIndex = 1f)
        val user = BackStackEntry(Route.User("2"), zIndex = 2f)
        val web = BackStackEntry(Route.Web("https://example.com"), zIndex = 3f)
        val image = BackStackEntry(Route.ImageView(listOf("https://example.com/a.jpg")), zIndex = 4f)

        assertEquals(
            SplitNavLayers(paneEntries = emptyList(), imageOverlay = null, pageOverlay = feed),
            resolveSplitNavLayers(listOf(main, feed), dualPane = false),
        )
        assertEquals(
            SplitNavLayers(paneEntries = listOf(feed, user), imageOverlay = null, pageOverlay = null),
            resolveSplitNavLayers(listOf(main, feed, user), dualPane = true),
        )
        assertEquals(
            SplitNavLayers(paneEntries = listOf(feed, user), imageOverlay = image, pageOverlay = web),
            resolveSplitNavLayers(listOf(main, feed, user, web, image), dualPane = true),
        )
        assertEquals(
            SplitNavLayers(paneEntries = listOf(feed, user), imageOverlay = image, pageOverlay = null),
            resolveSplitNavLayers(listOf(main, feed, user, image), dualPane = true),
        )
    }

    @Test
    fun gridHorizontalSpacingHonorsDivisionGapAndColumnCount() {
        assertEquals(28.dp, resolveGridHorizontalSpacing(columns = 2, divisionGap = 320f to 348f))
        assertEquals(10.dp, resolveGridHorizontalSpacing(columns = 2, divisionGap = null))
        assertEquals(8.dp, resolveGridHorizontalSpacing(columns = 3, divisionGap = 320f to 348f))
        assertEquals(6.dp, resolveGridHorizontalSpacing(columns = 4, divisionGap = null))
    }

    @Test
    fun dualPaneBottomBarAutoCentersWhenNarrowAndYieldsToRightPaneBottomBar() {
        assertTrue(shouldAutoCenterNarrowDualPaneBottomBar(MinDualPaneBottomBarLeftPaneWidthDp - 0.1f))
        assertTrue(shouldAutoCenterNarrowDualPaneBottomBar(266f))
        assertFalse(shouldAutoCenterNarrowDualPaneBottomBar(MinDualPaneBottomBarLeftPaneWidthDp))
        assertFalse(shouldAutoCenterNarrowDualPaneBottomBar(380f))

        // Non-dual-pane or empty right pane always centers in the full window.
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = false,
                topRightPaneRoute = Route.Settings,
                alwaysCentered = false,
                leftPaneWidthDp = 420f,
            ),
        )
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = null,
                alwaysCentered = false,
                leftPaneWidthDp = 420f,
            ),
        )

        // Default off: wide left pane stays in the left pane; narrow left pane auto-centers for Settings.
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = Route.Settings,
                alwaysCentered = false,
                leftPaneWidthDp = 360f,
            ),
        )
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = Route.Settings,
                alwaysCentered = false,
                leftPaneWidthDp = 266f,
            ),
        )
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = Route.Settings,
                alwaysCentered = false,
                leftPaneWidthDp = MinDualPaneBottomBarLeftPaneWidthDp,
            ),
        )

        // Always-centered enabled: centers Settings/Accounts/Feed even on wide left panes.
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = Route.Settings,
                alwaysCentered = true,
                leftPaneWidthDp = 420f,
            ),
        )
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = Route.Feed("10"),
                alwaysCentered = true,
                leftPaneWidthDp = 420f,
            ),
        )

        // Routes with their own bottom bar / input bar / preview bar always yield back to the left pane.
        val routesWithOwnBottomBar = listOf<Route>(
            Route.Chat(ukey = "k", uid = "1", username = "u"),
            Route.Reply2Reply(id = "10", replyId = "20"),
            Route.SettingsBottomBar,
        )
        for (route in routesWithOwnBottomBar) {
            assertTrue(route.hasOwnBottomBarInDetailPane())
            assertEquals(
                DualPaneBottomBarPlacement.LeftPaneCenter,
                resolveDualPaneBottomBarPlacement(
                    dualPaneLayout = true,
                    topRightPaneRoute = route,
                    alwaysCentered = true,
                    leftPaneWidthDp = 420f,
                ),
            )
            assertEquals(
                DualPaneBottomBarPlacement.LeftPaneCenter,
                resolveDualPaneBottomBarPlacement(
                    dualPaneLayout = true,
                    topRightPaneRoute = route,
                    alwaysCentered = false,
                    leftPaneWidthDp = 266f,
                ),
            )
        }
        assertFalse(Route.Settings.hasOwnBottomBarInDetailPane())
        assertFalse(Route.Accounts.hasOwnBottomBarInDetailPane())
        assertFalse(Route.Feed("1").hasOwnBottomBarInDetailPane())
    }
}
