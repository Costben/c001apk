package app.awavenue.c001apk.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.awavenue.c001apk.platform.ApkDownloadState
import app.awavenue.c001apk.ui.common.AppIcons
import app.awavenue.c001apk.ui.common.rememberHapticClick
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.InstallLoadProgress
import io.github.suqi8.coui.kmp.basic.InstallLoadStyle
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.LoadProgressState
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.roundToInt

internal data class DownloadSourceOption(
    val id: String,
    val label: String,
    val versionSummary: String,
    val selected: Boolean,
)

/**
 * Compact ColorOS flat capsule action button (`64dp × 28dp`) that renders download progress
 * directly inside the capsule with two-pass accent/white text contrast.
 */
@Composable
internal fun ApkDownloadPill(
    state: ApkDownloadState,
    idleText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loadState: LoadProgressState
    val progress: Int
    val label: String

    when (state) {
        ApkDownloadState.Idle -> {
            loadState = LoadProgressState.Default
            progress = 0
            label = idleText
        }

        is ApkDownloadState.Resolving -> {
            loadState = LoadProgressState.Wait
            progress = 0
            label = "等待"
        }

        is ApkDownloadState.Downloading -> {
            if (state.progress >= 0f) {
                loadState = LoadProgressState.Loading
                progress = (state.progress * 100f).roundToInt().coerceIn(0, 100)
                label = "$progress%"
            } else {
                // Keep fill at 0% until Content-Length arrives so the spring never advances and retreats.
                loadState = LoadProgressState.Wait
                progress = 0
                label = "连接中"
            }
        }

        is ApkDownloadState.ReadyToInstall -> {
            loadState = LoadProgressState.Default
            progress = 100
            label = "安装"
        }

        is ApkDownloadState.Failed -> {
            loadState = LoadProgressState.Fail
            progress = 0
            label = "重试"
        }
    }

    InstallLoadProgress(
        onClick = onClick,
        modifier = modifier
            .width(64.dp)
            .height(28.dp),
        state = loadState,
        progress = progress,
        max = 100,
        text = label,
        style = InstallLoadStyle.Default,
        hapticFeedback = true,
        downloadingContentDescription = "下载中 $label，点击取消",
    )
}

/**
 * Unified COUI split capsule (`更新 | ⌄` / `下载 | ⌄`) with an internal divider and a crisp
 * chevron segment for temporarily switching the download source across all app cards.
 */
@Composable
internal fun SplitApkDownloadPill(
    state: ApkDownloadState,
    idleText: String,
    onClick: () -> Unit,
    options: List<DownloadSourceOption>,
    onSelectSource: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showUnifiedSplit = state is ApkDownloadState.Idle || state is ApkDownloadState.Failed
    if (!showUnifiedSplit || options.isEmpty()) {
        ApkDownloadPill(
            state = state,
            idleText = idleText,
            onClick = onClick,
            modifier = modifier.width(74.dp),
        )
        return
    }

    var menuOpen by remember { mutableStateOf(false) }
    val isFailed = state is ApkDownloadState.Failed
    val tintColor = if (isFailed) COUITheme.colorScheme.error else COUITheme.colorScheme.primary
    val containerColor = tintColor.copy(alpha = 0.13f)
    val dividerColor = tintColor.copy(alpha = 0.24f)
    val primaryLabel = if (isFailed) "重试" else idleText

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .height(28.dp)
                .clip(CircleShape)
                .background(containerColor),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .clickable(
                        role = Role.Button,
                        onClick = rememberHapticClick(onClick = onClick),
                    )
                    .padding(start = 12.dp, end = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = primaryLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = tintColor,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(14.dp)
                    .background(dividerColor),
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .clickable(
                        role = Role.Button,
                        onClick = rememberHapticClick { menuOpen = true },
                    )
                    .padding(start = 6.dp, end = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    AppIcons.ChevronDown,
                    contentDescription = "切换本次下载源",
                    modifier = Modifier.size(13.dp),
                    tint = tintColor,
                )
            }
        }

        OverlayListPopup(
            show = menuOpen,
            alignment = PopupPositionProvider.Align.End,
            onDismissRequest = { menuOpen = false },
        ) {
            ListPopupColumn {
                options.forEachIndexed { index, option ->
                    DropdownImpl(
                        item = DropdownItem(
                            text = option.label,
                            summary = option.versionSummary.ifBlank { null },
                        ),
                        optionSize = options.size,
                        isSelected = option.selected,
                        index = index,
                        groupKey = "download-source-picker",
                        role = Role.RadioButton,
                        onSelectedIndexChange = {
                            menuOpen = false
                            onSelectSource(option.id)
                        },
                    )
                }
            }
        }
    }
}
