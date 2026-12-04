package app.awavenue.c001apk.ui.settings

import androidx.compose.runtime.Composable
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.ArrowPreference

/** 设备标识与协议参数。 */
@Composable
fun SettingsDeviceScreen() {
    val app = LocalApp.current
    val settings = app.settings
    val navigator = LocalNavigator.current

    SettingsSubPage(title = "设备信息", scrollKey = "settings-device") {
        item {
            SmallTitle("设备")
            SettingsGroupCard {
                ArrowPreference(
                    title = "使用教程",
                    summary = "从官方酷安导入设备标识，减少人机验证",
                    cardListPosition = CardListPosition.Head,
                    onClick = rememberHapticClick { settings.restartOnboarding() },
                )
                ArrowPreference(
                    title = "协议参数",
                    summary = "${settings.deviceParams.brand} ${settings.deviceParams.model}",
                    cardListPosition = CardListPosition.Tail,
                    onClick = rememberHapticClick { navigator.push(Route.Params) },
                )
            }
        }
    }
}
