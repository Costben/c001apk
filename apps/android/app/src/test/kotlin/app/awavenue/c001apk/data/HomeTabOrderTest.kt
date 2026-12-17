package app.awavenue.c001apk.data

import app.awavenue.c001apk.ui.follow.FollowSelection
import app.awavenue.c001apk.ui.home.HomeTab
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTabOrderTest {
    @Test
    fun parseHomeTabOrderFallsBackToDeclarationOrderWhenMissing() {
        assertEquals(HomeTab.entries.map { it.name }, parseHomeTabOrder(null))
        assertEquals(HomeTab.entries.map { it.name }, parseHomeTabOrder(""))
    }

    @Test
    fun normalizeHomeTabOrderDropsUnknownDeduplicatesAndAppendsMissing() {
        val result = normalizeHomeTabOrder(listOf("CoolPic", "Unknown", "Feed", "CoolPic", "Follow"))
        assertEquals(
            listOf("CoolPic", "Feed", "Follow", "App", "Hot", "Topic", "Product"),
            result,
        )
    }

    @Test
    fun orderedVisibleHomeTabsRespectsOrderAndFallsBackWhenAllHidden() {
        val order = listOf("CoolPic", "Follow", "Feed", "Hot", "App", "Topic", "Product")
        val partial = orderedVisibleHomeTabs(order, hidden = setOf("App", "Topic", "Product"))
        assertEquals(listOf(HomeTab.CoolPic, HomeTab.Follow, HomeTab.Feed, HomeTab.Hot), partial)

        val allHidden = HomeTab.entries.map { it.name }.toSet()
        assertEquals(
            listOf(
                HomeTab.CoolPic,
                HomeTab.Follow,
                HomeTab.Feed,
                HomeTab.Hot,
                HomeTab.App,
                HomeTab.Topic,
                HomeTab.Product,
            ),
            orderedVisibleHomeTabs(order, hidden = allHidden),
        )
    }

    @Test
    fun resolveStartupHomeTabIndexPicksSelectedOrFallsBackToFeedThenFirst() {
        val tabs = listOf(HomeTab.CoolPic, HomeTab.Follow, HomeTab.Feed, HomeTab.Hot)
        assertEquals(1, resolveStartupHomeTabIndex(tabs, HomeTab.Follow.name))
        assertEquals(2, resolveStartupHomeTabIndex(tabs, HomeTab.App.name))

        val withoutFeed = listOf(HomeTab.Hot, HomeTab.CoolPic)
        assertEquals(0, resolveStartupHomeTabIndex(withoutFeed, HomeTab.App.name))
        assertEquals(1, resolveStartupHomeTabIndex(withoutFeed, HomeTab.CoolPic.name))
    }

    @Test
    fun followSelectionDefaultsToAll() {
        assertEquals(FollowSelection.All, FollowSelection.of(0))
        assertEquals(FollowSelection.All, FollowSelection.of(-1))
        assertEquals(FollowSelection.Users, FollowSelection.of(1))
    }
}
