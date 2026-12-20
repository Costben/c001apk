package app.awavenue.c001apk.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.account.AccountsScreen
import app.awavenue.c001apk.ui.common.AppIcons
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.common.TopBarIconButton
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.layout.LocalInDetailPane
import app.awavenue.c001apk.ui.layout.LocalScreenConfig
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.COUISemanticIconTint
import io.github.suqi8.coui.kmp.icon.dualtone.About
import io.github.suqi8.coui.kmp.icon.dualtone.Account
import io.github.suqi8.coui.kmp.icon.dualtone.AppUpdate
import io.github.suqi8.coui.kmp.icon.dualtone.Appearance
import io.github.suqi8.coui.kmp.icon.dualtone.BrowseList
import io.github.suqi8.coui.kmp.icon.dualtone.Device
import io.github.suqi8.coui.kmp.icon.dualtone.Downloads
import io.github.suqi8.coui.kmp.icon.dualtone.FollowShield
import io.github.suqi8.coui.kmp.icon.dualtone.InteractionSliders
import io.github.suqi8.coui.kmp.icon.dualtone.Message
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.preference.ArrowPreference

/**
 * The settings hub: account access, one row per category, wide-screen/labs entries, and about.
 * In wide-screen mode (when not nested inside another detail pane), renders as an independent
 * dual-top-bar split view.
 */
@Composable
fun SettingsScreen(
    outerPadding: PaddingValues = PaddingValues(0.dp),
    contentBackdrop: LayerBackdrop? = null,
    showBackButton: Boolean = true,
    returnTop: ReturnTopController? = null,
    barSlot: Int? = null,
) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val labsUnlocked = app.settings.fullBackupUnlocked
    val isWideSplit = LocalScreenConfig.current.isWide && !LocalInDetailPane.current
    var menu by remember { mutableStateOf(false) }

    val moreActions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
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
    }

    if (isWideSplit) {
        val categories = remember(labsUnlocked) {
            buildList {
                add(
                    SettingsPaneCategory("accounts", "账号管理", COUIIcons.DualTone.Account, COUISemanticIconTint.Blue) {
                        AccountsScreen()
                    },
                )
                add(
                    SettingsPaneCategory("appearance", "外观", COUIIcons.DualTone.Appearance, COUISemanticIconTint.Orange) {
                        SettingsAppearanceScreen()
                    },
                )
                add(
                    SettingsPaneCategory("wide_screen", "宽屏模式", AppIcons.WideScreen, COUISemanticIconTint.Blue) {
                        SettingsWideScreen()
                    },
                )
                add(
                    SettingsPaneCategory("browse", "浏览", COUIIcons.DualTone.BrowseList, COUISemanticIconTint.Blue) {
                        SettingsBrowseScreen()
                    },
                )
                add(
                    SettingsPaneCategory("bottom_bar", "底栏编辑", AppIcons.BottomBarEdit, COUISemanticIconTint.Blue) {
                        SettingsBottomBarScreen()
                    },
                )
                add(
                    SettingsPaneCategory("content", "关注与屏蔽", COUIIcons.DualTone.FollowShield, COUISemanticIconTint.Green) {
                        SettingsContentScreen()
                    },
                )
                add(
                    SettingsPaneCategory("interaction", "交互反馈", COUIIcons.DualTone.InteractionSliders, COUISemanticIconTint.Orange) {
                        SettingsInteractionScreen()
                    },
                )
                add(
                    SettingsPaneCategory("update", "更新", COUIIcons.DualTone.AppUpdate, COUISemanticIconTint.Neutral) {
                        SettingsUpdateScreen()
                    },
                )
                add(
                    SettingsPaneCategory("device", "设备信息", COUIIcons.DualTone.Device, COUISemanticIconTint.Blue) {
                        SettingsDeviceScreen()
                    },
                )
                add(
                    SettingsPaneCategory("backup", "备份与恢复", COUIIcons.DualTone.Downloads, COUISemanticIconTint.Blue) {
                        SettingsBackupScreen()
                    },
                )
                add(
                    SettingsPaneCategory("feedback", "反馈", COUIIcons.DualTone.Message, COUISemanticIconTint.Green) {
                        SettingsFeedbackScreen()
                    },
                )
                if (labsUnlocked) {
                    add(
                        SettingsPaneCategory("labs", "实验室", AppIcons.Labs, COUISemanticIconTint.Orange) {
                            SettingsLabsScreen()
                        },
                    )
                }
                add(
                    SettingsPaneCategory("about", "关于 c001apk", COUIIcons.DualTone.About, COUISemanticIconTint.Neutral) {
                        AboutScreen()
                    },
                )
            }
        }
        SettingsLandscapeSplitScreen(
            categories = categories,
            outerPadding = outerPadding,
            showBackButton = showBackButton,
            returnTop = returnTop,
            barSlot = barSlot,
            actions = moreActions,
        )
        return
    }

    SettingsSubPage(
        title = "设置",
        scrollKey = "settings",
        outerPadding = outerPadding,
        contentBackdrop = contentBackdrop,
        showBackButton = showBackButton,
        returnTop = returnTop,
        barSlot = barSlot,
        actions = moreActions,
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
                    title = "宽屏模式",
                    startAction = {
                        SettingsSemanticIcon(AppIcons.WideScreen, COUISemanticIconTint.Blue)
                    },
                    centerStartAction = true,
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsWideScreen) },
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
                        SettingsSemanticIcon(AppIcons.BottomBarEdit, COUISemanticIconTint.Blue)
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
                    cardListPosition = if (labsUnlocked) CardListPosition.Middle else CardListPosition.Tail,
                    onClick = rememberHapticClick { navigator.push(Route.SettingsFeedback) },
                )
                if (labsUnlocked) {
                    ArrowPreference(
                        title = "实验室",
                        startAction = {
                            SettingsSemanticIcon(AppIcons.Labs, COUISemanticIconTint.Orange)
                        },
                        centerStartAction = true,
                        cardListPosition = CardListPosition.Tail,
                        onClick = rememberHapticClick { navigator.push(Route.SettingsLabs) },
                    )
                }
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
