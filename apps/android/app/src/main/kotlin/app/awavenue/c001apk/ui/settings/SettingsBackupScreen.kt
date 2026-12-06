package app.awavenue.c001apk.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.awavenue.c001apk.data.BackupKind
import app.awavenue.c001apk.data.BackupPreview
import app.awavenue.c001apk.data.ConfigBackupCodec
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.appDialogButtonColors
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.toast
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.overlay.OverlayAlertDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Backup and restore page for exporting/importing preferences (without credentials) and, once
 * unlocked by 5-tapping the version label in About, full backups including account credentials.
 */
@Composable
fun SettingsBackupScreen() {
    val app = LocalApp.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingExportKind by remember { mutableStateOf(BackupKind.Preferences) }
    var pendingImportKind by remember { mutableStateOf(BackupKind.Preferences) }
    var pendingPreview by remember { mutableStateOf<BackupPreview?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val kind = pendingExportKind
        scope.launch {
            runCatching {
                val payload = withContext(Dispatchers.IO) {
                    app.configBackup.exportJson(kind)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("无法写入所选文件")
                }
            }.onSuccess {
                val msg = if (kind == BackupKind.Full) {
                    "已导出完整配置（含登录凭证，请妥善保管）"
                } else {
                    "已导出配置（不含登录凭证）"
                }
                context.toast(msg)
            }.onFailure { err ->
                context.toast(err.message ?: "导出配置失败")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val expectedKind = pendingImportKind
        scope.launch {
            runCatching {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("无法读取所选文件")
                }
                app.configBackup.inspectBackup(raw, expectedKind)
            }.onSuccess { preview ->
                pendingPreview = preview
            }.onFailure { err ->
                context.toast(err.message ?: "无法解析配置文件")
            }
        }
    }

    fun startExport(kind: BackupKind) {
        pendingExportKind = kind
        exportLauncher.launch(ConfigBackupCodec.defaultFileName(kind))
    }

    fun startImport(kind: BackupKind) {
        pendingImportKind = kind
        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    SettingsSubPage(
        title = "备份与恢复",
        scrollKey = "settings-backup",
    ) {
        item {
            SmallTitle("普通配置")
            SettingsGroupCard {
                ArrowPreference(
                    title = "导出配置",
                    summary = "导出设置、过滤规则与本地记录，不含登录凭证",
                    cardListPosition = CardListPosition.Head,
                    onClick = rememberHapticClick { startExport(BackupKind.Preferences) },
                )
                ArrowPreference(
                    title = "导入配置",
                    summary = "从配置备份恢复设置、过滤规则与本地记录",
                    cardListPosition = CardListPosition.Tail,
                    onClick = rememberHapticClick { startImport(BackupKind.Preferences) },
                )
            }
        }
        if (app.settings.fullBackupUnlocked) {
            item {
                SmallTitle("完整配置（含登录凭证）")
                SettingsGroupCard {
                    ArrowPreference(
                        title = "导出完整配置",
                        summary = "包含设置、设备参数与账号登录凭证",
                        cardListPosition = CardListPosition.Head,
                        onClick = rememberHapticClick { startExport(BackupKind.Full) },
                    )
                    ArrowPreference(
                        title = "导入完整配置",
                        summary = "从完整配置恢复设置、设备参数与账号登录凭证",
                        cardListPosition = CardListPosition.Tail,
                        onClick = rememberHapticClick { startImport(BackupKind.Full) },
                    )
                }
            }
        }
    }

    pendingPreview?.let { preview ->
        BackupRestoreConfirmDialog(
            preview = preview,
            onConfirm = {
                pendingPreview = null
                runCatching { app.configBackup.applyBackup(preview) }
                    .onSuccess { result ->
                        val msg = if (result.kind == BackupKind.Full) {
                            "已恢复完整配置（${result.accountCount} 个账号）"
                        } else {
                            "已恢复配置与本地数据"
                        }
                        context.toast(msg)
                    }
                    .onFailure { err ->
                        context.toast(err.message ?: "导入配置失败")
                    }
            },
            onCancel = { pendingPreview = null },
        )
    }
}

@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun BackupRestoreConfirmDialog(
    preview: BackupPreview,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val lines = buildList {
        if (preview.exportedAt > 0L) {
            val timeText = remember(preview.exportedAt) {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(preview.exportedAt))
            }
            add("导出时间：$timeText" + preview.appVersion.takeIf { it.isNotEmpty() }?.let { "（v$it）" }.orEmpty())
        }
        add("设置项：${preview.settingsCount} 项")
        add("黑名单：${preview.blockedUsersCount} 用户 · ${preview.blockedTopicsCount} 话题")
        add("本地数据：${preview.localFollowCount} 关注 · ${preview.favCount} 收藏 · ${preview.historyCount} 历史 · ${preview.searchHistoryCount} 搜索")
        add("更新设置：${preview.githubSourceCount} 个 GitHub 源 · ${preview.ignoredUpdateCount} 条忽略更新")
        if (preview.kind == BackupKind.Full) {
            val accountLine = if (preview.activeAccountName != null) {
                "账号凭证：${preview.accountCount} 个（当前：${preview.activeAccountName}）"
            } else {
                "账号凭证：${preview.accountCount} 个"
            }
            add(accountLine)
            add("注意：将覆盖当前登录账号凭证与设备标识。")
        } else {
            add("不含登录凭证与设备标识，仅覆盖设置与本地数据。")
        }
    }
    OverlayAlertDialog(
        buttonColors = appDialogButtonColors(),
        show = true,
        title = if (preview.kind == BackupKind.Full) "确认导入完整配置？" else "确认导入配置？",
        summary = lines.joinToString("\n"),
        confirmText = "导入并覆盖",
        cancelText = "取消",
        onConfirm = onConfirm,
        onCancel = onCancel,
    )
}
