package app.awavenue.c001apk.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.awavenue.c001apk.BuildConfig
import app.awavenue.c001apk.data.AppRelease
import app.awavenue.c001apk.data.AppVersion
import app.awavenue.c001apk.data.UpdateResult
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.TopBarIconButton
import app.awavenue.c001apk.ui.common.rememberHapticClick
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.CircularProgressIndicator
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.theme.COUITheme
import java.time.Instant
import java.time.ZoneId

@Composable
fun SettingsChangelogScreen() {
    val app = LocalApp.current
    val currentVersion = remember { AppVersion.parseBuild(BuildConfig.VERSION_NAME) }
    val acceptPrerelease = app.settings.acceptPrereleaseUpdates

    var releases by remember { mutableStateOf<List<AppRelease>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var previewRelease by remember { mutableStateOf<AppRelease?>(null) }

    LaunchedEffect(reload, acceptPrerelease) {
        error = null
        app.updates.fetchReleases(includePrerelease = acceptPrerelease)
            .onSuccess { releases = it }
            .onFailure {
                releases = null
                error = it.message ?: "获取更新日志失败"
            }
    }

    SettingsSubPage(
        title = "更新日志",
        scrollKey = "settings-changelog",
        actions = {
            TopBarIconButton(onClick = rememberHapticClick { reload++ }) {
                Icon(COUIIcons.Refresh, contentDescription = "刷新", modifier = Modifier.size(24.dp))
            }
        },
    ) {
        val list = releases
        when {
            error != null -> item(key = "error") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    cornerRadius = CardDefaults.GroupCornerRadius,
                    insideMargin = PaddingValues(16.dp),
                    weight = CardDefaults.GroupWeight,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = error.orEmpty(),
                            fontSize = 13.sp,
                            color = COUITheme.colorScheme.onSurfaceSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        TextButton(
                            text = "重试",
                            onClick = rememberHapticClick { reload++ },
                            colors = ButtonDefaults.textButtonColors(
                                textColor = COUITheme.colorScheme.primary,
                            ),
                        )
                    }
                }
            }

            list == null -> item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillParentMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            list.isEmpty() -> item(key = "empty") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    cornerRadius = CardDefaults.GroupCornerRadius,
                    insideMargin = PaddingValues(16.dp),
                    weight = CardDefaults.GroupWeight,
                ) {
                    Text(
                        text = if (acceptPrerelease) {
                            "暂无已发布的版本记录"
                        } else {
                            "暂无正式版发布记录（可在设置中开启「接收预发布版本」）"
                        },
                        fontSize = 13.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                    )
                }
            }

            else -> {
                item(key = "top-spacer") {
                    Spacer(Modifier.height(10.dp))
                }
                items(list, key = { it.version.toString() }) { release ->
                    ReleaseCard(
                        release = release,
                        isCurrent = currentVersion != null && release.version == currentVersion,
                        onPreview = { previewRelease = release },
                    )
                }
            }
        }
    }

    previewRelease?.let { release ->
        AppUpdateDialog(
            update = UpdateResult.Available(release, BuildConfig.VERSION_NAME),
            preview = true,
            onDismiss = { previewRelease = null },
        )
    }
}

@Composable
private fun ReleaseCard(
    release: AppRelease,
    isCurrent: Boolean,
    onPreview: () -> Unit,
) {
    val dateLabel = remember(release.publishedAt) {
        release.publishedAt?.let { epoch ->
            Instant.ofEpochSecond(epoch)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .toString()
        } ?: ""
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 8.dp),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        weight = CardDefaults.GroupWeight,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "v${release.version}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                if (isCurrent) Tag("当前版本")
                if (release.version.preRelease != null) Tag("预发布")
                Spacer(Modifier.weight(1f))
                if (dateLabel.isNotEmpty()) {
                    Text(
                        text = dateLabel,
                        fontSize = 11.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                    )
                }
            }
            if (release.notes.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                MarkdownText(release.notes)
            }
            Spacer(Modifier.height(10.dp))
            TextButton(
                text = "预览更新弹窗",
                onClick = rememberHapticClick(onClick = onPreview),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(
                    textColor = COUITheme.colorScheme.primary,
                ),
            )
        }
    }
}

@Composable
private fun Tag(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        color = COUITheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp),
    )
}
