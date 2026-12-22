package app.awavenue.c001apk.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.layout.MaxPinchZoomSensitivity
import app.awavenue.c001apk.ui.layout.MaxWideFeedColumns
import app.awavenue.c001apk.ui.layout.MinPinchZoomSensitivity
import app.awavenue.c001apk.ui.layout.MinWideFeedColumns
import app.awavenue.c001apk.ui.layout.PinchStepMode
import app.awavenue.c001apk.ui.layout.WideFeedLayoutMode
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.SliderDefaults
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.SliderPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.roundToInt

private val ColumnOptions = (MinWideFeedColumns..MaxWideFeedColumns).map { "$it 列" }
private val LayoutModeOptions = WideFeedLayoutMode.entries.map { it.label }
private val PinchStepModeOptions = PinchStepMode.entries.map { it.label }

/** 宽屏模式：横屏开关、折叠屏模式、瀑布流 / 双栏布局与双指缩放列数设置。 */
@Composable
fun SettingsWideScreen() {
    val settings = LocalApp.current.settings
    var sensitivityDraft by remember { mutableFloatStateOf(settings.pinchZoomSensitivity.toFloat()) }
    LaunchedEffect(settings.pinchZoomSensitivity) {
        sensitivityDraft = settings.pinchZoomSensitivity.toFloat()
    }
    val waterfallActive = settings.allowLandscape && settings.wideFeedLayoutMode == WideFeedLayoutMode.Waterfall

    SettingsSubPage(title = "宽屏模式", scrollKey = "settings-wide-screen") {
        item {
            Text(
                text = "折叠屏模式开启后，外屏保持竖屏并禁用宽屏排版；展开后恢复横屏并使用独立列数。宽屏布局模式作用于首页与关注页，我的、通知、设置等页在宽屏下始终使用双栏。",
                style = COUITheme.textStyles.footnote1,
                color = COUITheme.colorScheme.onSurfaceSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
        item {
            SmallTitle("基础布局")
            SettingsGroupCard {
                SwitchPreference(
                    title = "宽屏布局",
                    summary = "开启后允许横屏与宽屏排版",
                    checked = settings.allowLandscape,
                    onCheckedChange = settings::updateAllowLandscape,
                    cardListPosition = CardListPosition.Head,
                )
                OverlayDropdownPreference(
                    title = "宽屏信息流布局",
                    summary = settings.wideFeedLayoutMode.summary,
                    items = LayoutModeOptions,
                    selectedIndex = WideFeedLayoutMode.entries.indexOf(settings.wideFeedLayoutMode).coerceAtLeast(0),
                    enabled = settings.allowLandscape,
                    onSelectedIndexChange = { index ->
                        WideFeedLayoutMode.entries.getOrNull(index)?.let(settings::updateWideFeedLayoutMode)
                    },
                    cardListPosition = CardListPosition.Middle,
                )
                OverlayDropdownPreference(
                    title = "宽屏信息流列数",
                    summary = if (waterfallActive || !settings.allowLandscape) "瀑布流模式下每行显示的卡片列数" else "仅瀑布流模式生效",
                    items = ColumnOptions,
                    selectedIndex = (settings.landscapeFeedColumns - MinWideFeedColumns)
                        .coerceIn(0, ColumnOptions.lastIndex),
                    enabled = waterfallActive,
                    onSelectedIndexChange = { index ->
                        settings.updateLandscapeFeedColumns(MinWideFeedColumns + index)
                    },
                    cardListPosition = CardListPosition.Middle,
                )
                OverlayDropdownPreference(
                    title = "宽屏关注列数",
                    summary = if (waterfallActive || !settings.allowLandscape) "瀑布流模式下关注页每行显示的卡片列数" else "仅瀑布流模式生效",
                    items = ColumnOptions,
                    selectedIndex = (settings.landscapeFollowColumns - MinWideFeedColumns)
                        .coerceIn(0, ColumnOptions.lastIndex),
                    enabled = waterfallActive,
                    onSelectedIndexChange = { index ->
                        settings.updateLandscapeFollowColumns(MinWideFeedColumns + index)
                    },
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "宽屏底栏始终居中",
                    summary = "双栏模式下底栏保持全窗居中（聊天、回复与底栏编辑页自动避让）",
                    checked = settings.wideBottomBarAlwaysCentered,
                    enabled = settings.allowLandscape,
                    onCheckedChange = settings::updateWideBottomBarAlwaysCentered,
                    cardListPosition = CardListPosition.Middle,
                )
                SwitchPreference(
                    title = "折叠屏模式",
                    summary = "外屏保持竖屏；展开后恢复宽屏并使用独立列数",
                    checked = settings.foldableMode,
                    onCheckedChange = settings::updateFoldableMode,
                    enabled = settings.allowLandscape,
                    cardListPosition = if (settings.foldableMode && settings.allowLandscape) {
                        CardListPosition.Middle
                    } else {
                        CardListPosition.Tail
                    },
                )
                AnimatedVisibility(
                    visible = settings.foldableMode && settings.allowLandscape,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        OverlayDropdownPreference(
                            title = "折叠屏信息流列数",
                            summary = "展开态瀑布流模式下首页每行显示的列数",
                            items = ColumnOptions,
                            selectedIndex = (settings.foldableFeedColumns - MinWideFeedColumns)
                                .coerceIn(0, ColumnOptions.lastIndex),
                            enabled = waterfallActive,
                            onSelectedIndexChange = { index ->
                                settings.updateFoldableFeedColumns(MinWideFeedColumns + index)
                            },
                            cardListPosition = CardListPosition.Middle,
                        )
                        OverlayDropdownPreference(
                            title = "折叠屏关注列数",
                            summary = "展开态瀑布流模式下关注页每行显示的列数",
                            items = ColumnOptions,
                            selectedIndex = (settings.foldableFollowColumns - MinWideFeedColumns)
                                .coerceIn(0, ColumnOptions.lastIndex),
                            enabled = waterfallActive,
                            onSelectedIndexChange = { index ->
                                settings.updateFoldableFollowColumns(MinWideFeedColumns + index)
                            },
                            cardListPosition = CardListPosition.Tail,
                        )
                    }
                }
            }
        }
        item {
            SmallTitle("双指缩放列数")
            SettingsGroupCard {
                SwitchPreference(
                    title = "双指缩放列数",
                    summary = "在宽屏瀑布流页面使用双指捏合切换列数",
                    checked = settings.pinchZoomEnabled,
                    onCheckedChange = settings::updatePinchZoomEnabled,
                    enabled = settings.allowLandscape,
                    cardListPosition = if (settings.pinchZoomEnabled) {
                        CardListPosition.Head
                    } else {
                        CardListPosition.Full
                    },
                )
                AnimatedVisibility(
                    visible = settings.pinchZoomEnabled,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            title = "卡片重排",
                            summary = "切列时保留卡片位移重排动画；关闭则仅整体缩放淡入",
                            checked = settings.pinchCardReflowEnabled,
                            onCheckedChange = settings::updatePinchCardReflowEnabled,
                            enabled = settings.allowLandscape,
                            cardListPosition = CardListPosition.Middle,
                        )
                        OverlayDropdownPreference(
                            title = "切换模式",
                            summary = settings.pinchStepMode.summary,
                            items = PinchStepModeOptions,
                            selectedIndex = PinchStepMode.entries.indexOf(settings.pinchStepMode).coerceAtLeast(0),
                            enabled = settings.allowLandscape,
                            onSelectedIndexChange = { index ->
                                PinchStepMode.entries.getOrNull(index)?.let(settings::updatePinchStepMode)
                            },
                            cardListPosition = CardListPosition.Middle,
                        )
                        SliderPreference(
                            title = "灵敏度",
                            summary = "数值越小越稳，越大切换越快",
                            value = sensitivityDraft,
                            onValueChange = { sensitivityDraft = it },
                            onValueChangeFinished = {
                                val next = sensitivityDraft.roundToInt()
                                    .coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity)
                                settings.updatePinchZoomSensitivity(next)
                            },
                            valueText = "${sensitivityDraft.roundToInt()}%",
                            valueRange = MinPinchZoomSensitivity.toFloat()..MaxPinchZoomSensitivity.toFloat(),
                            enabled = settings.allowLandscape,
                            hapticEffect = if (settings.hapticFeedback) {
                                SliderDefaults.SliderHapticEffect.Step
                            } else {
                                SliderDefaults.SliderHapticEffect.None
                            },
                            cardListPosition = CardListPosition.Tail,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}
