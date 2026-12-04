package app.awavenue.c001apk.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.awavenue.c001apk.data.Protocol
import app.awavenue.c001apk.ui.common.openBrowser
import app.awavenue.c001apk.ui.common.rememberHapticClick
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.ArrowPreference

/** 版本频道与讨论群入口。 */
@Composable
fun SettingsFeedbackScreen() {
    val context = LocalContext.current

    SettingsSubPage(title = "反馈", scrollKey = "settings-feedback") {
        item {
            SmallTitle("渠道")
            SettingsGroupCard {
                ArrowPreference(
                    title = "更新频道",
                    summary = Protocol.URL_TELEGRAM_CHANNEL,
                    cardListPosition = CardListPosition.Head,
                    onClick = rememberHapticClick { context.openBrowser(Protocol.URL_TELEGRAM_CHANNEL) },
                )
                ArrowPreference(
                    title = "讨论群",
                    summary = Protocol.URL_TELEGRAM_GROUP,
                    cardListPosition = CardListPosition.Tail,
                    onClick = rememberHapticClick { context.openBrowser(Protocol.URL_TELEGRAM_GROUP) },
                )
            }
        }
    }
}
