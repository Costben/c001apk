package app.awavenue.c001apk.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.common.TopBarIconButton
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.COUISemanticIconTint
import io.github.suqi8.coui.kmp.icon.dualtone.About
import io.github.suqi8.coui.kmp.icon.dualtone.Account
import io.github.suqi8.coui.kmp.icon.dualtone.AppUpdate
import io.github.suqi8.coui.kmp.icon.dualtone.Appearance
import io.github.suqi8.coui.kmp.icon.dualtone.BrowseList
import io.github.suqi8.coui.kmp.icon.dualtone.Device
import io.github.suqi8.coui.kmp.icon.dualtone.Downloads
import io.github.suqi8.coui.kmp.icon.dualtone.FloatingWindowActive
import io.github.suqi8.coui.kmp.icon.dualtone.FollowShield
import io.github.suqi8.coui.kmp.icon.dualtone.InteractionSliders
import io.github.suqi8.coui.kmp.icon.dualtone.Message
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.preference.ArrowPreference

/**
 * The settings hub: account access, one row per category, and the about entry.
 *
 * Rows carry only their title; the details of each category live on its own page.
 */
@Composable
fun SettingsScreen(
    outerPadding: PaddingValues = PaddingValues(0.dp),
    contentBackdrop: LayerBackdrop? = null,
    showBackButton: Boolean = true,
    returnTop: ReturnTopController? = null,
    barSlot: Int? = null,
) {
    val navigator = LocalNavigator.current
    var menu by remember { mutableStateOf(false) }

    SettingsSubPage(
        title = "设置",
        scrollKey = "settings",
        outerPadding = outerPadding,
        contentBackdrop = contentBackdrop,
        showBackButton = showBackButton,
        returnTop = returnTop,
        barSlot = barSlot,
        actions = {
            Box {
                TopBarIconButton(onClick = rememberHapticClick { menu = true }) {
                    Icon(COUIIcons.More, contentDescription = "菜单")
                }
                OverlayListPopup(
                    show = menu,
                    alignment = PopupPositionProvider.Align.End,
                    onDismissRequest = { menu = false },
                ) {
                    ListPopupColumn {
                        val entries = listOf(
                            "关于" to { navigator.push(Route.About) },
                        )
                        entries.forEachIndexed { index, entry ->
                            DropdownImpl(
                                item = DropdownItem(text = entry.first),
                                optionSize = entries.size,
                                isSelected = false,
                                index = index,
                                groupKey = "settings-menu",
                                role = Role.Button,
                                onSelectedIndexChange = {
                                    menu = false
                                    entry.second()
                                },
                            )
                        }
                    }
                }
            }
        },
    ) {
        item {
            SmallTitle("账号")
            SettingsGroupCard {
                ArrowPreference(
                    title = "账号管理",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.Account, COUISemanticIconTint.Blue)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Full,
                    onClick = rememberHapticClick { navigator.push(Route.Accounts) },
                )
            }
        }
        item {
            SmallTitle("设置")
            SettingsGroupCard {
                ArrowPreference(
                    title = "外观",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.Appearance, COUISemanticIconTint.Orange)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Head,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsAppearance) },
                )
                ArrowPreference(
                    title = "浏览",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.BrowseList, COUISemanticIconTint.Blue)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsBrowse) },
                )
                ArrowPreference(
                    title = "底栏编辑",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.FloatingWindowActive, COUISemanticIconTint.Blue)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsBottomBar) },
                )
                ArrowPreference(
                    title = "关注与屏蔽",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.FollowShield, COUISemanticIconTint.Green)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsContent) },
                )
                ArrowPreference(
                    title = "交互反馈",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.InteractionSliders, COUISemanticIconTint.Orange)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsInteraction) },
                )
                ArrowPreference(
                    title = "更新",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.AppUpdate, COUISemanticIconTint.Neutral)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsUpdate) },
                )
                ArrowPreference(
                    title = "设备信息",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.Device, COUISemanticIconTint.Blue)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsDevice) },
                )
                ArrowPreference(
                    title = "备份与恢复",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.Downloads, COUISemanticIconTint.Blue)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsBackup) },
                )
                ArrowPreference(
                    title = "反馈",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.Message, COUISemanticIconTint.Green)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Tail,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsFeedback) },
                )
            }
        }
        item {
            SmallTitle("关于")
            SettingsGroupCard {
                ArrowPreference(
                    title = "关于 c001apk",
                    startAction = {
                        SettingsSemanticIcon(COUIIcons.DualTone.About, COUISemanticIconTint.Neutral)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Full,
                    onClick = rememberHapticClick { navigator.push(Route.About) },
                )
            }
        }
    }
}
