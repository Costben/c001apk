package app.awavenue.c001apk.ui.settings

import androidx.compose.runtime.Composable
import app.awavenue.c001apk.data.HistoryCardMode
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference

/** 首页入口、浏览历史与“我的”页面上的卡片。 */
@Composable
fun SettingsBrowseScreen() {
    val settings = LocalApp.current.settings
    val navigator = LocalNavigator.current

    SettingsSubPage(title = "浏览", scrollKey = "settings-browse") {
        item {
            SmallTitle("导航")
            SettingsGroupCard {
                ArrowPreference(
                    title = "底栏编辑",
                    summary = "自定义底栏显示的常用入口与排列顺序",
                    cardListPosition = CardListPosition.Head,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsBottomBar) },
                )
                SwitchPreference(
                    title = "首页顶栏单行显示",
                    summary = if (settings.singleRowHomeTopBar) {
                        "当前为单行显示：分类标签栏嵌入顶栏（长按标签仍可编辑）"
                    } else {
                        "当前为双行显示：分类标签栏独立显示在第二行"
                    },
                    checked = settings.singleRowHomeTopBar,
                    onCheckedChange = settings::updateSingleRowHomeTopBar,
                    cardListPosition = CardListPosition.Tail,
                )
            }
        }
        item {
            SmallTitle("首页内容")
            SettingsGroupCard {
                SwitchPreference(
                    title = "显示轮播横幅",
                    summary = "首页动态顶部的大图推荐和活动横幅",
                    checked = settings.showHomeCarousel,
                    onCheckedChange = settings::updateShowHomeCarousel,
                    cardListPosition = CardListPosition.Head,
                )
                SwitchPreference(
                    title = "显示频道快捷入口",
                    summary = "值得看、热闻、活动等入口",
                    checked = settings.showHomeChannels,
                    onCheckedChange = settings::updateShowHomeChannels,
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "显示推荐话题与数码入口",
                    summary = "机型、话题等横向或网格入口",
                    checked = settings.showHomeTopics,
                    onCheckedChange = settings::updateShowHomeTopics,
                    cardListPosition = CardListPosition.Tail,
                )
            }
        }
        item {
            SmallTitle("列表")
            SettingsGroupCard {
                SwitchPreference(
                    title = "在浏览器中打开",
                    checked = settings.openInBrowser,
                    onCheckedChange = settings::updateOpenInBrowser,
                    cardListPosition = CardListPosition.Head,
                )
                SwitchPreference(
                    title = "记录浏览历史",
                    checked = settings.recordHistory,
                    onCheckedChange = settings::updateRecordHistory,
                    cardListPosition = CardListPosition.Middle,
                )
                OverlayDropdownPreference(
                    title = "浏览历史卡片",
                    summary = "缩略展开只显示最近 5 条",
                    items = HistoryCardMode.entries.map { it.label },
                    selectedIndex = HistoryCardMode.entries.indexOf(settings.historyCardMode),
                    onSelectedIndexChange = {
                        settings.updateHistoryCardMode(HistoryCardMode.entries[it])
                    },
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "在“我的”显示草稿箱",
                    summary = "关闭后可隐藏“我的”页面中的草稿箱卡片",
                    checked = settings.showMineDrafts,
                    onCheckedChange = settings::updateShowMineDrafts,
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "在“我的”显示我的关注",
                    summary = "关闭后可隐藏“我的”页面中的我的关注卡片",
                    checked = settings.showMineFollow,
                    onCheckedChange = settings::updateShowMineFollow,
                    cardListPosition = CardListPosition.Tail,
                )
            }
        }
    }
}
