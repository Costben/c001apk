package app.awavenue.c001apk.ui.main

import androidx.compose.ui.graphics.vector.ImageVector
import app.awavenue.c001apk.ui.common.AppIcons
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Favorites
import io.github.suqi8.coui.kmp.icon.extended.FavoritesFill
import io.github.suqi8.coui.kmp.icon.extended.FileDownloads
import io.github.suqi8.coui.kmp.icon.extended.Folder
import io.github.suqi8.coui.kmp.icon.extended.FolderFill
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.icon.line.Bell
import io.github.suqi8.coui.kmp.icon.line.History
import io.github.suqi8.coui.kmp.icon.line.Update
import io.github.suqi8.coui.kmp.icon.solid.NotificationBubble

internal const val MIDDLE_CAPSULE_MAX_ITEMS = 3

/**
 * Entries that can be placed on the floating bottom bar: the 3 core in-place pages plus common
 * quick-launch pages. Icon mapping stays in extension properties so the enum remains JVM-testable.
 */
enum class BottomBarEntry(
    val label: String,
    val summary: String,
    val pinned: Boolean = false,
) {
    Home(
        label = "主页",
        summary = "应用与动态首页",
        pinned = true,
    ),
    Follow(
        label = "关注",
        summary = "关注与悄悄关注动态",
    ),
    Mine(
        label = "我的",
        summary = "个人主页与管理卡片",
    ),
    Notifications(
        label = "消息",
        summary = "消息与系统通知",
    ),
    LocalFav(
        label = "收藏",
        summary = "本地收藏动态",
    ),
    CloudFav(
        label = "云收藏",
        summary = "云端收藏（需登录）",
    ),
    History(
        label = "历史",
        summary = "最近浏览记录",
    ),
    Drafts(
        label = "草稿",
        summary = "动态与长文草稿",
    ),
    Downloads(
        label = "下载",
        summary = "下载与安装包管理",
    ),
    AppUpdate(
        label = "更新",
        summary = "已安装应用更新",
    ),
    Settings(
        label = "设置",
        summary = "应用设置与偏好",
    ),
    ;
}

internal val BottomBarEntry.icon: ImageVector
    get() = when (this) {
        BottomBarEntry.Home -> AppIcons.HomeOutlined
        BottomBarEntry.Follow -> AppIcons.FollowOutlined
        BottomBarEntry.Mine -> AppIcons.PersonOutlined
        BottomBarEntry.Notifications -> COUIIcons.Line.Bell
        BottomBarEntry.LocalFav -> COUIIcons.Folder
        BottomBarEntry.CloudFav -> COUIIcons.Favorites
        BottomBarEntry.History -> COUIIcons.Line.History
        BottomBarEntry.Drafts -> COUIIcons.Edit
        BottomBarEntry.Downloads -> COUIIcons.FileDownloads
        BottomBarEntry.AppUpdate -> COUIIcons.Line.Update
        BottomBarEntry.Settings -> COUIIcons.Settings
    }

internal val BottomBarEntry.selectedIcon: ImageVector
    get() = when (this) {
        BottomBarEntry.Home -> AppIcons.HomeFilled
        BottomBarEntry.Follow -> AppIcons.FollowFilled
        BottomBarEntry.Mine -> AppIcons.PersonFilled
        BottomBarEntry.Notifications -> COUIIcons.Solid.NotificationBubble
        BottomBarEntry.LocalFav -> COUIIcons.FolderFill
        BottomBarEntry.CloudFav -> COUIIcons.FavoritesFill
        BottomBarEntry.History,
        BottomBarEntry.Drafts,
        BottomBarEntry.Downloads,
        BottomBarEntry.AppUpdate,
        BottomBarEntry.Settings,
        -> icon
    }

internal data class BottomBarSlots(
    val middle: List<BottomBarEntry>,
    val leftBall: BottomBarEntry?,
    val overflow: List<BottomBarEntry>,
)

internal fun splitBottomBarSlots(entries: List<BottomBarEntry>): BottomBarSlots =
    BottomBarSlots(
        middle = entries.take(MIDDLE_CAPSULE_MAX_ITEMS),
        leftBall = entries.getOrNull(MIDDLE_CAPSULE_MAX_ITEMS),
        overflow = entries.drop(MIDDLE_CAPSULE_MAX_ITEMS + 1),
    )

internal fun bottomBarSlotTag(index: Int, totalCount: Int): String = when {
    index < MIDDLE_CAPSULE_MAX_ITEMS -> "底栏 ${index + 1}"
    index == MIDDLE_CAPSULE_MAX_ITEMS -> "左融合球"
    totalCount == MIDDLE_CAPSULE_MAX_ITEMS + 2 && index == MIDDLE_CAPSULE_MAX_ITEMS + 1 -> "右融合球"
    else -> "更多菜单"
}

internal val DEFAULT_BOTTOM_BAR_ITEM_NAMES: List<String> = listOf(
    BottomBarEntry.Home.name,
    BottomBarEntry.Follow.name,
    BottomBarEntry.Mine.name,
)

private val BOTTOM_BAR_ENTRY_BY_NAME: Map<String, BottomBarEntry> =
    BottomBarEntry.entries.associateBy { it.name }

/**
 * Normalizes a persisted bottom-bar item list: drops unknown names and duplicates, keeps [BottomBarEntry.Home]
 * inside the middle capsule (`0 until MIDDLE_CAPSULE_MAX_ITEMS`), and keeps at least one settings-reachable
 * entry ([BottomBarEntry.Mine] or [BottomBarEntry.Settings]).
 */
internal fun normalizeBottomBarItems(names: Iterable<String>): List<String> {
    val result = ArrayList<String>(BottomBarEntry.entries.size)
    val seen = HashSet<String>()
    for (name in names) {
        if (name in BOTTOM_BAR_ENTRY_BY_NAME && seen.add(name)) {
            result += name
        }
    }
    if (result.isEmpty()) return DEFAULT_BOTTOM_BAR_ITEM_NAMES

    val homeIndex = result.indexOf(BottomBarEntry.Home.name)
    if (homeIndex < 0) {
        result.add(0, BottomBarEntry.Home.name)
    } else if (homeIndex >= MIDDLE_CAPSULE_MAX_ITEMS) {
        result.removeAt(homeIndex)
        result.add(MIDDLE_CAPSULE_MAX_ITEMS - 1, BottomBarEntry.Home.name)
    }

    val hasSettingsPath = BottomBarEntry.Mine.name in result || BottomBarEntry.Settings.name in result
    if (!hasSettingsPath) {
        result += BottomBarEntry.Mine.name
    }
    return result
}

internal fun parseBottomBarItems(raw: String?): List<String> =
    if (raw.isNullOrBlank()) DEFAULT_BOTTOM_BAR_ITEM_NAMES else normalizeBottomBarItems(raw.split(','))

internal fun resolveBottomBarEntries(names: List<String>): List<BottomBarEntry> =
    normalizeBottomBarItems(names).mapNotNull { BOTTOM_BAR_ENTRY_BY_NAME[it] }

internal fun canDisableBottomBarEntry(enabledNames: List<String>, target: BottomBarEntry): Boolean {
    if (target.pinned) return false
    if (target == BottomBarEntry.Mine) return BottomBarEntry.Settings.name in enabledNames
    if (target == BottomBarEntry.Settings) return BottomBarEntry.Mine.name in enabledNames
    return true
}
