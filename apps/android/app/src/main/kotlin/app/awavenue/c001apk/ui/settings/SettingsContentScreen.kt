package app.awavenue.c001apk.ui.settings

import androidx.compose.runtime.Composable
import app.awavenue.c001apk.data.BlacklistType
import app.awavenue.c001apk.model.ContentFilterPreferences
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.follow.localFollowLabel
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference

/** 关注方式、屏蔽名单与内容过滤。 */
@Composable
fun SettingsContentScreen() {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val label = localFollowLabel()

    SettingsSubPage(title = "关注与屏蔽", scrollKey = "settings-content") {
        item {
            SmallTitle("关注")
            SettingsGroupCard {
                if (app.session.isLogin) {
                    SwitchPreference(
                        title = "悄悄关注",
                        summary = "开启后，长按用户主页的关注按钮添加或取消。仅保存在本机，不会同步到账号",
                        checked = app.localFollow.secretEnabled,
                        onCheckedChange = app.localFollow::updateSecretEnabled,
                        cardListPosition = CardListPosition.Head,
                    )
                } else {
                    BasicComponent(
                        title = "本地关注",
                        summary = "游客可在用户主页直接关注，并在底栏“关注”查看内容。名单仅保存在本机",
                        cardListPosition = CardListPosition.Head,
                    )
                }
                ArrowPreference(
                    title = "管理$label",
                    summary = "查看本机关注名单、进入用户主页或取消关注",
                    cardListPosition = CardListPosition.Tail,
                    onClick = rememberHapticClick { navigator.push(Route.LocalFollowList) },
                )
            }
        }
        item {
            SmallTitle("屏蔽与过滤")
            SettingsGroupCard {
                ArrowPreference(
                    title = "用户黑名单",
                    cardListPosition = CardListPosition.Head,
                    onClick = rememberHapticClick { navigator.push(Route.Blacklist(BlacklistType.User)) },
                )
                ArrowPreference(
                    title = "话题黑名单",
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { navigator.push(Route.Blacklist(BlacklistType.Topic)) },
                )
                ArrowPreference(
                    title = "内容过滤",
                    summary = contentFilterSummary(app.contentFilter.preferences),
                    cardListPosition = CardListPosition.Tail,
                    onClick = rememberHapticClick { navigator.push(Route.ContentFilter) },
                )
            }
        }
    }
}

/** The 内容过滤 row: how many rules are saved, and whether they are on. */
private fun contentFilterSummary(preferences: ContentFilterPreferences): String = when {
    preferences.rules.isEmpty() -> "按关键词、用户或话题隐藏列表内容"
    !preferences.enabled -> "${preferences.rules.size} 条规则（未启用）"
    else -> "${preferences.rules.size} 条规则"
}
