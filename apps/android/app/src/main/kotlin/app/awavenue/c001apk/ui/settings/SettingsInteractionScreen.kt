package app.awavenue.c001apk.ui.settings

import androidx.compose.runtime.Composable
import app.awavenue.c001apk.data.BackRevealEffect
import app.awavenue.c001apk.data.HapticStrength
import app.awavenue.c001apk.ui.LocalApp
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference

/** 返回手势与触感反馈。 */
@Composable
fun SettingsInteractionScreen() {
    val settings = LocalApp.current.settings

    SettingsSubPage(title = "交互反馈", scrollKey = "settings-interaction") {
        item {
            SmallTitle("返回手势")
            SettingsGroupCard {
                SwitchPreference(
                    title = "预测性返回手势",
                    summary = "返回时页面跟随手指并露出下一层；关闭后直接返回",
                    checked = settings.predictiveBack,
                    onCheckedChange = settings::updatePredictiveBack,
                    cardListPosition = CardListPosition.Head,
                )
                OverlayDropdownPreference(
                    title = "上一级页面效果",
                    items = BackRevealEffect.entries.map { it.label },
                    selectedIndex = BackRevealEffect.entries.indexOf(settings.backRevealEffect),
                    onSelectedIndexChange = { settings.updateBackRevealEffect(BackRevealEffect.entries[it]) },
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "动态卡片返回跟手轨迹",
                    summary = "卡片详情预测性返回时跟随手指偏移，并顺着甩出方向回缩",
                    checked = settings.predictiveBackCardFling,
                    onCheckedChange = settings::updatePredictiveBackCardFling,
                    cardListPosition = CardListPosition.Middle,
                    enabled = settings.predictiveBack,
                )
                SwitchPreference(
                    title = "图片返回跟手轨迹",
                    summary = "看图页预测性返回时跟随手指偏移，并顺着甩出方向缩回原图",
                    checked = settings.predictiveBackImageFling,
                    onCheckedChange = settings::updatePredictiveBackImageFling,
                    cardListPosition = CardListPosition.Tail,
                    enabled = settings.predictiveBack,
                )
            }
        }
        item {
            SmallTitle("触感")
            SettingsGroupCard {
                SwitchPreference(
                    title = "点击触感",
                    summary = "点击卡片、按钮时轻微振动",
                    checked = settings.hapticFeedback,
                    onCheckedChange = settings::updateHapticFeedback,
                    cardListPosition = CardListPosition.Head,
                )
                SwitchPreference(
                    title = "自定义触感",
                    summary = "用系统振动器代替界面自带的点击反馈",
                    checked = settings.customHaptics,
                    onCheckedChange = settings::updateCustomHaptics,
                    cardListPosition = CardListPosition.Middle,
                    enabled = settings.hapticFeedback,
                )
                SwitchPreference(
                    title = "反转触感强度",
                    summary = "把轻和强的振动效果对调",
                    checked = settings.reverseHapticEffects,
                    onCheckedChange = settings::updateReverseHapticEffects,
                    cardListPosition = CardListPosition.Middle,
                    enabled = settings.hapticFeedback && settings.customHaptics,
                )
                OverlayDropdownPreference(
                    title = "触感强度",
                    items = HapticStrength.entries.map { it.label },
                    selectedIndex = HapticStrength.entries.indexOf(settings.hapticStrength),
                    onSelectedIndexChange = {
                        settings.updateHapticStrength(HapticStrength.entries[it])
                    },
                    cardListPosition = CardListPosition.Tail,
                    enabled = settings.hapticFeedback,
                )
            }
        }
    }
}
