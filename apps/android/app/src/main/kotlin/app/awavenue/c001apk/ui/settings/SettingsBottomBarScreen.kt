package app.awavenue.c001apk.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppIcons
import app.awavenue.c001apk.ui.common.TopBarIconButton
import app.awavenue.c001apk.ui.common.rememberCapsuleShape
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.rememberSquircleShape
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.main.BottomBarEntry
import app.awavenue.c001apk.ui.main.DEFAULT_BOTTOM_BAR_ITEM_NAMES
import app.awavenue.c001apk.ui.main.MIDDLE_CAPSULE_MAX_ITEMS
import app.awavenue.c001apk.ui.main.bottomBarSlotTag
import app.awavenue.c001apk.ui.main.canDisableBottomBarEntry
import app.awavenue.c001apk.ui.main.icon
import app.awavenue.c001apk.ui.main.resolveBottomBarEntries
import app.awavenue.c001apk.ui.main.selectedIcon
import app.awavenue.c001apk.ui.main.splitBottomBarSlots
import app.awavenue.c001apk.ui.theme.rememberChromeDensity
import io.github.suqi8.coui.kmp.basic.BottomFloatingAccessoryNavigationBar
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarDefaults
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarItem
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.LocalPlatformBottomBarMaterialEnabled
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.Switch
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Undo
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.roundToInt

/**
 * 底栏编辑：支持开启任意数量常用入口（可添加 10+ 项）。前 3 项位于中间底栏（主页固定在前 3 项），
 * 第 4 项位于左下角融合球，第 5 项及超出项位于右下角融合球与更多菜单。底部固定实时预览。
 */
@Composable
fun SettingsBottomBarScreen() {
    val app = LocalApp.current
    val settings = app.settings
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val hapticsOn = settings.hapticFeedback

    val persistedNames = settings.bottomBarItems
    // Keep a single MutableState instance across recompositions so active pointerInput gestures
    // always read and write the live list instead of a stale pre-commit state object.
    var draftNames by remember { mutableStateOf(persistedNames) }
    var draggingName by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    var previewMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(persistedNames) {
        if (draggingName == null && draftNames != persistedNames) {
            draftNames = persistedNames
        }
    }

    val enabledEntries = remember(draftNames) { resolveBottomBarEntries(draftNames) }
    val slots = remember(enabledEntries) { splitBottomBarSlots(enabledEntries) }
    val enabledNameSet = remember(enabledEntries) { enabledEntries.mapTo(HashSet()) { it.name } }
    val availableEntries = remember(enabledNameSet) {
        BottomBarEntry.entries.filterNot { it.name in enabledNameSet }
    }
    val canReset = persistedNames != DEFAULT_BOTTOM_BAR_ITEM_NAMES
    val pillShape = rememberCapsuleShape()

    fun toggleEntry(entry: BottomBarEntry, enable: Boolean) {
        if (enable) {
            val next = draftNames + entry.name
            draftNames = next
            settings.updateBottomBarItems(next)
        } else {
            if (entry.pinned) return
            if (!canDisableBottomBarEntry(draftNames, entry)) {
                context.toast("至少保留「我的」或「设置」以进入设置页")
                return
            }
            val next = draftNames.filterNot { it == entry.name }
            draftNames = next
            settings.updateBottomBarItems(next)
        }
    }

    SettingsSubPage(
        title = "底栏编辑",
        scrollKey = "settings-bottom-bar",
        userScrollEnabled = draggingName == null,
        actions = {
            TopBarIconButton(
                enabled = canReset,
                onClick = rememberHapticClick(enabled = canReset) {
                    settings.resetBottomBarItems()
                },
            ) {
                Icon(
                    imageVector = COUIIcons.Undo,
                    contentDescription = "恢复默认",
                    tint = if (canReset) {
                        COUITheme.colorScheme.onSurface
                    } else {
                        COUITheme.colorScheme.onSurfaceVariantActions
                    },
                )
            }
        },
        bottomBar = {
            val barDensity = rememberChromeDensity()
            CompositionLocalProvider(
                LocalDensity provides barDensity,
                LocalPlatformBottomBarMaterialEnabled provides false,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = BottomFloatingNavigationBarDefaults.navigationBarPadding()),
                ) {
                    BottomFloatingAccessoryNavigationBar(
                        startAccessoryVisible = slots.leftBall != null,
                        startAccessory = {
                            slots.leftBall?.let { left ->
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = left.icon,
                                        contentDescription = left.label,
                                        tint = COUITheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        },
                        endAccessoryVisible = slots.overflow.isNotEmpty(),
                        endAccessory = {
                            if (slots.overflow.isNotEmpty()) {
                                val single = slots.overflow.singleOrNull()
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable(
                                            interactionSource = null,
                                            indication = null,
                                            role = Role.Button,
                                            onClick = rememberHapticClick {
                                                if (slots.overflow.size > 1) previewMenuOpen = true
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = single?.icon ?: COUIIcons.More,
                                        contentDescription = single?.label ?: "更多功能",
                                        tint = COUITheme.colorScheme.onSurface,
                                    )
                                    if (slots.overflow.size > 1) {
                                        OverlayListPopup(
                                            show = previewMenuOpen,
                                            alignment = PopupPositionProvider.Align.BottomEnd,
                                            onDismissRequest = { previewMenuOpen = false },
                                        ) {
                                            ListPopupColumn {
                                                slots.overflow.forEachIndexed { index, entry ->
                                                    DropdownImpl(
                                                        item = DropdownItem(
                                                            text = entry.label,
                                                            icon = { iconModifier ->
                                                                Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                    Icon(
                                                                        imageVector = entry.icon,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(20.dp),
                                                                        tint = COUITheme.colorScheme.onSurface,
                                                                    )
                                                                }
                                                            },
                                                        ),
                                                        optionSize = slots.overflow.size,
                                                        isSelected = false,
                                                        index = index,
                                                        groupKey = "bottom-bar-preview-overflow",
                                                        role = Role.Button,
                                                        onSelectedIndexChange = { previewMenuOpen = false },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    ) {
                        slots.middle.forEach { entry ->
                            key(entry.name) {
                                BottomFloatingNavigationBarItem(
                                    selected = entry == BottomBarEntry.Home,
                                    onClick = {},
                                    icon = entry.icon,
                                    selectedIcon = entry.selectedIcon,
                                    label = entry.label,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) {
        item(key = "enabled") {
            SmallTitle("已启用 ${enabledEntries.size} 项（拖动左侧手柄排序）")
            SettingsGroupCard {
                Column(Modifier.fillMaxWidth()) {
                    enabledEntries.forEachIndexed { index, entry ->
                        key(entry.name) {
                            val isDragging = draggingName == entry.name
                            val canTurnOff = canDisableBottomBarEntry(draftNames, entry)
                            val slotTag = bottomBarSlotTag(index, enabledEntries.size)
                            val currentRowHeight by rememberUpdatedState(rowHeightPx)
                            val currentHapticsOn by rememberUpdatedState(hapticsOn)
                            val rowShape = rememberSquircleShape(14.dp)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .onSizeChanged { size ->
                                        if (size.height > 0) rowHeightPx = size.height.toFloat()
                                    }
                                    .graphicsLayer {
                                        translationY = if (isDragging) dragOffsetY else 0f
                                        scaleX = if (isDragging) 1.015f else 1f
                                        scaleY = if (isDragging) 1.015f else 1f
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(rowShape)
                                    .background(
                                        if (isDragging) {
                                            COUITheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 44.dp, height = 44.dp)
                                        .semantics { contentDescription = "拖动调整${entry.label}顺序" }
                                        .pointerInput(entry.name) {
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    draggingName = entry.name
                                                    dragOffsetY = 0f
                                                    if (currentHapticsOn) {
                                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                                    }
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val stepHeight = currentRowHeight
                                                    if (stepHeight <= 0f) return@detectVerticalDragGestures
                                                    dragOffsetY += dragAmount
                                                    val curIdx = draftNames.indexOf(entry.name)
                                                    if (curIdx < 0) return@detectVerticalDragGestures
                                                    val maxIdx = if (entry == BottomBarEntry.Home) {
                                                        minOf(MIDDLE_CAPSULE_MAX_ITEMS - 1, draftNames.lastIndex)
                                                    } else {
                                                        draftNames.lastIndex
                                                    }
                                                    val deltaSteps = (dragOffsetY / stepHeight).roundToInt()
                                                    val targetIdx = (curIdx + deltaSteps).coerceIn(0, maxIdx)
                                                    if (targetIdx != curIdx) {
                                                        val next = draftNames.toMutableList()
                                                        val moved = next.removeAt(curIdx)
                                                        next.add(targetIdx, moved)
                                                        val homeIdx = next.indexOf(BottomBarEntry.Home.name)
                                                        if (homeIdx >= MIDDLE_CAPSULE_MAX_ITEMS) {
                                                            val cap = MIDDLE_CAPSULE_MAX_ITEMS - 1
                                                            val safeSlot = if (cap == targetIdx) (cap - 1).coerceAtLeast(0) else cap
                                                            next.removeAt(homeIdx)
                                                            next.add(safeSlot, BottomBarEntry.Home.name)
                                                        }
                                                        draftNames = next
                                                        dragOffsetY -= (targetIdx - curIdx) * stepHeight
                                                        if (currentHapticsOn) {
                                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                                        }
                                                    } else {
                                                        if (curIdx == 0 && dragOffsetY < 0f) {
                                                            dragOffsetY = 0f
                                                        } else if (curIdx == maxIdx && dragOffsetY > 0f) {
                                                            dragOffsetY = 0f
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    draggingName = null
                                                    dragOffsetY = 0f
                                                    settings.updateBottomBarItems(draftNames)
                                                },
                                                onDragCancel = {
                                                    draggingName = null
                                                    dragOffsetY = 0f
                                                    draftNames = settings.bottomBarItems
                                                },
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = AppIcons.DragHandle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (isDragging) {
                                            COUITheme.colorScheme.primary
                                        } else {
                                            COUITheme.colorScheme.onSurfaceVariantSummary
                                        },
                                    )
                                }

                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = COUITheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = entry.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(pillShape)
                                                .background(COUITheme.colorScheme.primary.copy(alpha = 0.12f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = slotTag,
                                                style = COUITheme.textStyles.footnote1,
                                                color = COUITheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    Text(
                                        text = entry.summary,
                                        style = COUITheme.textStyles.footnote1,
                                        color = COUITheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Switch(
                                    checked = true,
                                    onCheckedChange = { next ->
                                        if (!next) toggleEntry(entry, enable = false)
                                    },
                                    enabled = !entry.pinned && canTurnOff,
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = "前 3 项居中展示（主页固定在底栏前 3 项），第 4 项为左融合球，第 5 项及更多收入右融合球；「我的」与「设置」至少保留一项。",
                style = COUITheme.textStyles.footnote1,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }

        if (availableEntries.isNotEmpty()) {
            item(key = "available") {
                SmallTitle("可添加的常用功能")
                SettingsGroupCard {
                    Column(Modifier.fillMaxWidth()) {
                        availableEntries.forEach { entry ->
                            key(entry.name) {
                                val onAddClick = rememberHapticClick {
                                    toggleEntry(entry, enable = true)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onAddClick)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = entry.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                        tint = COUITheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = entry.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = entry.summary,
                                            style = COUITheme.textStyles.footnote1,
                                            color = COUITheme.colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Switch(
                                        checked = false,
                                        onCheckedChange = { next ->
                                            if (next) toggleEntry(entry, enable = true)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
