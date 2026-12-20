package app.awavenue.c001apk.ui.settings

import androidx.compose.runtime.Composable
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.layout.PinchReflowStyle
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference

private const val LabDisclaimer =
    "以下选项为实验性动效，效果与稳定性可能随时调整；日常使用建议保持默认。"

private val PinchStyleOptions = PinchReflowStyle.entries.map { it.label }

/** 实验室：关于页连点版本号 5 次后与完整配置备份同步解锁。 */
@Composable
fun SettingsLabsScreen() {
    val settings = LocalApp.current.settings

    SettingsSubPage(title = "实验室", scrollKey = "settings-labs") {
        item {
            SmallTitle("实验性功能")
            SettingsGroupCard {
                BasicComponent(
                    title = "实验室说明",
                    summary = LabDisclaimer,
                    cardListPosition = CardListPosition.Head,
                )
                OverlayDropdownPreference(
                    title = "宽屏双指缩放动效",
                    summary = settings.pinchReflowStyle.summary,
                    items = PinchStyleOptions,
                    selectedIndex = PinchReflowStyle.entries.indexOf(settings.pinchReflowStyle).coerceAtLeast(0),
                    onSelectedIndexChange = { index ->
                        PinchReflowStyle.entries.getOrNull(index)?.let(settings::updatePinchReflowStyle)
                    },
                    cardListPosition = CardListPosition.Tail,
                )
            }
        }
    }
}
