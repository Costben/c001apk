package app.awavenue.c001apk.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.data.DarkMode
import app.awavenue.c001apk.data.ImageBrowseQuality
import app.awavenue.c001apk.data.SeedColors
import app.awavenue.c001apk.ui.LocalApp
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.SliderDefaults
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.SliderPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import kotlin.math.roundToInt
import java.util.Locale

/** The discrete scale steps 字体大小 snaps to. */
private val fontScaleSteps = listOf(0.8f, 0.85f, 0.9f, 0.95f, 1f, 1.05f, 1.1f, 1.15f, 1.2f, 1.25f, 1.3f)

/** The 深色模式 options in the order the Flutter dropdown lists them. */
private val darkModes = listOf(DarkMode.Off, DarkMode.On, DarkMode.System)

/** 默认 keeps COUI's own blue instead of the first seed, so its dot shows that blue. */
private val defaultAccent = Color(0xFF0080FF)

/** 主题、字号与媒体显示。 */
@Composable
fun SettingsAppearanceScreen() {
    val settings = LocalApp.current.settings

    // 字体大小 drags against a local draft and only commits on release: the scale is applied by
    // swapping LocalDensity, so committing mid-drag re-measures the whole page on every step and
    // the drag stalls.
    var fontScaleDraft by remember { mutableFloatStateOf(settings.fontScale) }
    LaunchedEffect(settings.fontScale) { fontScaleDraft = settings.fontScale }

    // Each 主题颜色 option carries a dot in the seed it applies, so the list reads as swatches.
    val seedColorEntry = remember(settings.seedColor) {
        DropdownEntry(
            items = SeedColors.labels.mapIndexed { index, label ->
                DropdownItem(
                    text = label,
                    selected = index == settings.seedColor,
                    onClick = { settings.updateSeedColor(index) },
                    icon = { iconModifier ->
                        val color = if (index == 0) defaultAccent else SeedColors.colorAt(index)
                        SeedColorSwatch(color, iconModifier)
                    },
                )
            },
        )
    }

    SettingsSubPage(title = "外观", scrollKey = "settings-appearance") {
        item {
            SmallTitle("主题")
            SettingsGroupCard {
                SwitchPreference(
                    title = "动态取色",
                    checked = settings.dynamicColor,
                    onCheckedChange = settings::updateDynamicColor,
                    cardListPosition = CardListPosition.Head,
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                )
                OverlayDropdownPreference(
                    entry = seedColorEntry,
                    title = "主题颜色",
                    cardListPosition = CardListPosition.Middle,
                    enabled = !settings.dynamicColor,
                    maxHeight = 380.dp,
                )
                SwitchPreference(
                    title = "莫奈取色",
                    summary = "开启后将主题色衍生至容器与控件，关闭时仅更改强调色",
                    checked = settings.monetColoring,
                    onCheckedChange = settings::updateMonetColoring,
                    cardListPosition = CardListPosition.Middle,
                )
                OverlayDropdownPreference(
                    title = "深色模式",
                    items = darkModes.map { it.label },
                    selectedIndex = darkModes.indexOf(settings.darkMode),
                    onSelectedIndexChange = { settings.updateDarkMode(darkModes[it]) },
                    cardListPosition = CardListPosition.Tail,
                )
            }
        }
        item {
            SmallTitle("显示")
            SettingsGroupCard {
                SliderPreference(
                    title = "字体大小",
                    value = fontScaleDraft,
                    onValueChange = { fontScaleDraft = it },
                    onValueChangeFinished = {
                        val snapped = (fontScaleDraft * 20f).roundToInt() / 20f
                        if (snapped != settings.fontScale) settings.updateFontScale(snapped)
                    },
                    cardListPosition = CardListPosition.Head,
                    valueText = "${scaleText(fontScaleDraft)}x",
                    valueRange = fontScaleSteps.first()..fontScaleSteps.last(),
                    steps = fontScaleSteps.size - 2,
                    hapticEffect = if (settings.hapticFeedback) {
                        SliderDefaults.SliderHapticEffect.Step
                    } else {
                        SliderDefaults.SliderHapticEffect.None
                    },
                    showKeyPoints = true,
                )
                SwitchPreference(
                    title = "显示表情",
                    checked = settings.showEmoji,
                    onCheckedChange = settings::updateShowEmoji,
                    cardListPosition = CardListPosition.Middle,
                )
                OverlayDropdownPreference(
                    title = "浏览图片",
                    items = ImageBrowseQuality.entries.map { it.label },
                    selectedIndex = ImageBrowseQuality.entries.indexOf(settings.imageBrowseQuality),
                    onSelectedIndexChange = {
                        settings.updateImageBrowseQuality(ImageBrowseQuality.entries[it])
                    },
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "实况图自动播放",
                    summary = "进入或滑动到实况图时自动播放一次，结束后仅支持长按重播",
                    checked = settings.livePhotoAutoPlay,
                    onCheckedChange = settings::updateLivePhotoAutoPlay,
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "实况图播放声音",
                    summary = "播放实况图时同步播放附带的视频声音",
                    checked = settings.livePhotoSound,
                    onCheckedChange = settings::updateLivePhotoSound,
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "HDR 图片显示",
                    summary = "在支持的屏幕上以高动态范围显示 HDR 图片",
                    checked = settings.hdrImageDisplay,
                    onCheckedChange = settings::updateHdrImageDisplay,
                    cardListPosition = CardListPosition.Tail,
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
                )
            }
        }
    }
}

/** A filled dot in [color], used as the leading slot of a 主题颜色 option. */
@Composable
private fun SeedColorSwatch(color: Color, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

private fun scaleText(value: Float): String = String.format(Locale.US, "%.2f", value)
