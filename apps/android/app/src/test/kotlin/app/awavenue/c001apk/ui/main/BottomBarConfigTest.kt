package app.awavenue.c001apk.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomBarConfigTest {
    @Test
    fun parseBottomBarItemsFallsBackToDefaultWhenBlank() {
        assertEquals(DEFAULT_BOTTOM_BAR_ITEM_NAMES, parseBottomBarItems(null))
        assertEquals(DEFAULT_BOTTOM_BAR_ITEM_NAMES, parseBottomBarItems(""))
    }

    @Test
    fun normalizeBottomBarItemsSupportsAllEntriesAndKeepsHomeInMiddleCapsule() {
        val allNames = BottomBarEntry.entries.map { it.name }
        val normalized = normalizeBottomBarItems(allNames)
        assertEquals(BottomBarEntry.entries.size, normalized.size)
        assertTrue(normalized.indexOf(BottomBarEntry.Home.name) in 0 until MIDDLE_CAPSULE_MAX_ITEMS)

        val homeMovedLate = normalizeBottomBarItems(
            listOf("Follow", "Mine", "Notifications", "Home", "Settings"),
        )
        assertTrue(homeMovedLate.indexOf(BottomBarEntry.Home.name) in 0 until MIDDLE_CAPSULE_MAX_ITEMS)

        val noHomeNoSettings = normalizeBottomBarItems(listOf("Follow", "Notifications", "Unknown"))
        assertTrue(BottomBarEntry.Home.name in noHomeNoSettings)
        assertTrue(noHomeNoSettings.indexOf(BottomBarEntry.Home.name) in 0 until MIDDLE_CAPSULE_MAX_ITEMS)
        assertTrue(
            BottomBarEntry.Mine.name in noHomeNoSettings ||
                BottomBarEntry.Settings.name in noHomeNoSettings,
        )
    }

    @Test
    fun splitBottomBarSlotsAssignsMiddleLeftBallAndOverflow() {
        val three = splitBottomBarSlots(listOf(BottomBarEntry.Home, BottomBarEntry.Follow, BottomBarEntry.Mine))
        assertEquals(3, three.middle.size)
        assertNull(three.leftBall)
        assertTrue(three.overflow.isEmpty())

        val five = splitBottomBarSlots(
            listOf(
                BottomBarEntry.Home,
                BottomBarEntry.Follow,
                BottomBarEntry.Mine,
                BottomBarEntry.Notifications,
                BottomBarEntry.Settings,
            ),
        )
        assertEquals(3, five.middle.size)
        assertEquals(BottomBarEntry.Notifications, five.leftBall)
        assertEquals(listOf(BottomBarEntry.Settings), five.overflow)
        assertEquals("右融合球", bottomBarSlotTag(4, 5))

        val six = splitBottomBarSlots(
            listOf(
                BottomBarEntry.Home,
                BottomBarEntry.Follow,
                BottomBarEntry.Mine,
                BottomBarEntry.Notifications,
                BottomBarEntry.Settings,
                BottomBarEntry.Downloads,
            ),
        )
        assertEquals(BottomBarEntry.Notifications, six.leftBall)
        assertEquals(listOf(BottomBarEntry.Settings, BottomBarEntry.Downloads), six.overflow)
        assertEquals("更多菜单", bottomBarSlotTag(4, 6))
        assertEquals("更多菜单", bottomBarSlotTag(5, 6))
    }

    @Test
    fun canDisableBottomBarEntryProtectsHomeAndLastSettingsPath() {
        val onlyMine = listOf("Home", "Follow", "Mine")
        assertFalse(canDisableBottomBarEntry(onlyMine, BottomBarEntry.Home))
        assertTrue(canDisableBottomBarEntry(onlyMine, BottomBarEntry.Follow))
        assertFalse(canDisableBottomBarEntry(onlyMine, BottomBarEntry.Mine))

        val bothMineAndSettings = listOf("Home", "Mine", "Settings")
        assertTrue(canDisableBottomBarEntry(bothMineAndSettings, BottomBarEntry.Mine))
        assertTrue(canDisableBottomBarEntry(bothMineAndSettings, BottomBarEntry.Settings))
    }
}
