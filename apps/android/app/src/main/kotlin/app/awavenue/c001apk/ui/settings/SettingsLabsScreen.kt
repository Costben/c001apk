package app.awavenue.c001apk.ui.settings

import androidx.compose.runtime.Composable
import app.awavenue.c001apk.data.BackupKind
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.layout.PinchReflowStyle
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference

private const val LabDisclaimer =
    "此处收纳实验性功能、全量备份与 MCP 服务；实验性功能的效果与稳定性可能随时调整，日常使用建议保持默认。"

private val PinchStyleOptions = PinchReflowStyle.entries.map { it.label }

/**
 * 实验室：关于页连点版本号 5 次后解锁，统一收纳实验性功能、全量备份（含登录凭证）与 MCP 服务。
 */
@Composable
fun SettingsLabsScreen() {
    val app = LocalApp.current
    val settings = app.settings
    val mcpService = app.mcpService
    val navigator = LocalNavigator.current
    val backup = rememberConfigBackupController()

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
        item {
            SmallTitle("全量备份（含登录凭证）")
            SettingsGroupCard {
                ArrowPreference(
                    title = "导出全量备份",
                    summary = "包含设置、设备参数与账号登录凭证",
                    cardListPosition = CardListPosition.Head,
                    onClick = rememberHapticClick { backup.startExport(BackupKind.Full) },
                )
                ArrowPreference(
                    title = "导入全量备份",
                    summary = "从全量备份恢复设置、设备参数与账号登录凭证",
                    cardListPosition = CardListPosition.Tail,
                    onClick = rememberHapticClick { backup.startImport(BackupKind.Full) },
                )
            }
        }
        item {
            SmallTitle("AI 接入")
            SettingsGroupCard {
                ArrowPreference(
                    title = "MCP 服务",
                    summary = if (mcpService.running) "运行中 · ${mcpService.url}" else "供 AI 客户端搜索与只读浏览",
                    cardListPosition = CardListPosition.Full,
                    onClick = rememberHapticClick { navigator.push(Route.McpSettings) },
                )
            }
        }
    }

    backup.dialogHost()
}
