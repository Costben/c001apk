package app.awavenue.c001apk.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.appDialogButtonColors
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.toast
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayAlertDialog
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.launch

/** MCP 只读服务设置：开关、端口、局域网暴露、密钥配置复制与最近调用记录。 */
@Composable
fun McpSettingsScreen() {
    val app = LocalApp.current
    val service = app.mcpService
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showPortDialog by remember { mutableStateOf(false) }
    var showRotateDialog by remember { mutableStateOf(false) }

    val locked = service.running || service.busy

    fun copyConfig(host: String? = null, tokenOnly: Boolean = false) {
        val ok = runCatching { service.copy(tokenOnly = tokenOnly, host = host) }.getOrDefault(false)
        context.toast(if (ok) "已复制，内容含密钥，请勿分享" else "复制失败")
    }

    SettingsSubPage(title = "MCP 服务", scrollKey = "settings-mcp") {
        item {
            SmallTitle("服务")
            SettingsGroupCard {
                SwitchPreference(
                    title = "启用 MCP 服务",
                    summary = service.error ?: if (service.running) {
                        "运行中 · ${service.url}"
                    } else {
                        "允许持有密钥的客户端以当前身份搜索、读取动态、评论、用户和话题。退出应用后停止。"
                    },
                    checked = service.running,
                    enabled = !service.busy,
                    onCheckedChange = { enabled -> scope.launch { service.enable(enabled) } },
                    cardListPosition = CardListPosition.Head,
                )
                ArrowPreference(
                    title = "监听端口",
                    summary = if (locked) "停止服务后可修改" else null,
                    statusText = "${service.port}",
                    enabled = !locked,
                    cardListPosition = CardListPosition.Middle,
                    onClick = rememberHapticClick { showPortDialog = true },
                )
                SwitchPreference(
                    title = "允许局域网连接",
                    summary = "仅在可信网络开启。HTTP 明文传输密钥和内容，网络切换后请重新检查地址。",
                    checked = service.lan,
                    enabled = !locked,
                    onCheckedChange = { allow -> service.configure(allowLan = allow) },
                    cardListPosition = CardListPosition.Tail,
                )
            }
        }

        if (service.running) {
            item {
                SmallTitle("连接")
                val lanAddresses = if (service.lan) service.addresses else emptyList()
                val totalRows = 3 + lanAddresses.size
                SettingsGroupCard {
                    BasicComponent(
                        title = "复制连接配置",
                        summary = "本机 · Streamable HTTP · 包含密钥",
                        cardListPosition = CardListPosition.Head,
                        onClick = rememberHapticClick { copyConfig() },
                    )
                    lanAddresses.forEachIndexed { index, host ->
                        BasicComponent(
                            title = "复制局域网配置",
                            summary = "http://$host:${service.port}/mcp",
                            cardListPosition = CardListPosition.Middle,
                            onClick = rememberHapticClick { copyConfig(host = host) },
                        )
                    }
                    BasicComponent(
                        title = "复制密钥",
                        summary = "用于 Bearer 认证，请勿分享",
                        cardListPosition = if (totalRows == 3) CardListPosition.Middle else CardListPosition.Middle,
                        onClick = rememberHapticClick { copyConfig(tokenOnly = true) },
                    )
                    BasicComponent(
                        title = "重置密钥",
                        cardListPosition = CardListPosition.Tail,
                        onClick = rememberHapticClick { showRotateDialog = true },
                    )
                }
            }
        }

        item {
            SmallTitle("日志")
            SettingsGroupCard {
                val entries = service.history
                BasicComponent(
                    title = "调用记录",
                    summary = if (entries.isEmpty()) {
                        "暂无记录"
                    } else {
                        "仅保留本次运行的最近 30 条，不保存查询内容"
                    },
                    cardListPosition = if (entries.isEmpty()) CardListPosition.Full else CardListPosition.Head,
                    endActions = {
                        if (entries.isNotEmpty()) {
                            TextButton(
                                text = "清空",
                                onClick = rememberHapticClick { service.clearHistory() },
                            )
                        }
                    },
                )
                entries.forEachIndexed { index, entry ->
                    BasicComponent(
                        title = entry,
                        cardListPosition = if (index == entries.lastIndex) {
                            CardListPosition.Tail
                        } else {
                            CardListPosition.Middle
                        },
                    )
                }
            }
        }
    }

    if (showPortDialog) {
        var portInput by remember(service.port) { mutableStateOf("${service.port}") }
        var portError by remember { mutableStateOf<String?>(null) }
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }
        val dismiss = { visible = false }

        OverlayDialog(
            show = visible,
            title = "监听端口",
            largeScreen = true,
            onDismissRequest = dismiss,
            onDismissFinished = { showPortDialog = false },
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                TextField(
                    value = portInput,
                    onValueChange = {
                        portInput = it
                        portError = null
                    },
                    label = "端口（1024 - 65535）",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                portError?.let { msg ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = msg,
                        style = COUITheme.textStyles.footnote1,
                        color = COUITheme.colorScheme.error,
                    )
                }
                DialogButtonBar(
                    negative = DialogButtonBarAction(text = "取消", onClick = dismiss),
                    positive = DialogButtonBarAction(
                        text = "保存",
                        recommended = true,
                        onClick = {
                            val parsed = portInput.trim().toIntOrNull()
                            if (parsed == null || parsed !in 1024..65535) {
                                portError = "请输入 1024 至 65535 之间的整数"
                            } else {
                                service.configure(newPort = parsed)
                                dismiss()
                            }
                        },
                    ),
                    colors = appDialogButtonColors(),
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }

    if (showRotateDialog) {
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }
        val dismiss = { visible = false }
        @Suppress("OPT_IN_USAGE")
        OverlayAlertDialog(
            buttonColors = appDialogButtonColors(),
            show = visible,
            title = "重置密钥？",
            summary = "原密钥立即失效，所有客户端都需要重新配置。",
            confirmText = "重置",
            cancelText = "取消",
            onConfirm = {
                service.rotate()
                dismiss()
            },
            onCancel = dismiss,
            onDismissFinished = { showRotateDialog = false },
        )
    }
}
