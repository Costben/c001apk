package app.awavenue.c001apk.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.awavenue.c001apk.data.normalizeHomeTabOrder
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppIcons
import app.awavenue.c001apk.ui.common.appDialogButtonColors
import app.awavenue.c001apk.ui.common.rememberCapsuleShape
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.common.rememberSquircleShape
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Switch
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.roundToInt

/**
 * 编辑首页 tab：支持拖左侧手柄调整顺序、切换显示/隐藏（至少保留一个可见 tab），
 * 以及点选其中一项作为固定启动首页。所有改动仅在点击确定后写入设置。
 */
@Composable
fun HomeTabEditorDialog(
    order: List<String>,
    hidden: Set<String>,
    defaultHomeTab: String,
    onConfirm: (order: List<String>, hidden: Set<String>, defaultHomeTab: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val hapticsOn = LocalApp.current.settings.hapticFeedback
    val hapticFeedback = LocalHapticFeedback.current
    val tabByName = remember { HomeTab.entries.associateBy { it.name } }

    var draftOrder by remember { mutableStateOf(normalizeHomeTabOrder(order)) }
    var draftHidden by remember { mutableStateOf(hidden) }
    var draftDefault by remember {
        mutableStateOf(resolveDefaultHomeTab(defaultHomeTab, draftOrder, draftHidden))
    }

    var draggingName by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(0f) }

    val visibleCount = draftOrder.count { it !in draftHidden }
    val scrollState = rememberScrollState()

    fun setTabVisible(name: String, visible: Boolean) {
        val wasVisible = name !in draftHidden
        if (wasVisible == visible) return
        // Hiding the last visible tab would leave the home screen with no page.
        if (!visible && visibleCount <= 1) return
        val nextHidden = if (visible) draftHidden - name else draftHidden + name
        draftHidden = nextHidden
        if (draftDefault in nextHidden) {
            draftDefault = resolveDefaultHomeTab(draftDefault, draftOrder, nextHidden)
        }
    }

    var visible by remember { mutableStateOf(false) }
    var pendingConfirm by remember { mutableStateOf<Triple<List<String>, Set<String>, String>?>(null) }
    LaunchedEffect(Unit) { visible = true }
    val dismiss = { visible = false }

    val onCancelClick = rememberHapticClick(enabled = visible) { dismiss() }
    val onConfirmClick = rememberHapticClick(enabled = visible) {
        val resolvedDefault = resolveDefaultHomeTab(draftDefault, draftOrder, draftHidden)
        pendingConfirm = Triple(draftOrder, draftHidden, resolvedDefault)
        dismiss()
    }

    OverlayDialog(
        show = visible,
        title = "编辑首页 tab",
        summary = "拖动左侧手柄排序，点选首页图标设为启动页，长按 tab 栏可再次编辑",
        onDismissRequest = dismiss,
        onDismissFinished = {
            val result = pendingConfirm
            if (result != null) {
                onConfirm(result.first, result.second, result.third)
            } else {
                onDismiss()
            }
        },
    ) {
        Column(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(scrollState, enabled = draggingName == null),
            ) {
                draftOrder.forEach { name ->
                    val tab = tabByName[name] ?: return@forEach
                    // Key by tab name so moving rows preserves the active drag pointerInput coroutine.
                    key(name) {
                        val checked = name !in draftHidden
                        val canToggle = !checked || visibleCount > 1
                        val isDefault = name == draftDefault && checked
                        val isDragging = draggingName == name

                        val currentOrder by rememberUpdatedState(draftOrder)
                        val currentRowHeight by rememberUpdatedState(rowHeightPx)
                        val currentHapticsOn by rememberUpdatedState(hapticsOn)

                        val onSelectDefault = rememberHapticClick(enabled = checked && !isDefault) {
                            if (checked) draftDefault = name
                        }
                        val onRowToggle = rememberHapticClick(enabled = canToggle) {
                            setTabVisible(name, !checked)
                        }

                        val rowShape = rememberSquircleShape(14.dp)
                        val pillShape = rememberCapsuleShape()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 1f else 0f)
                                .onSizeChanged { size ->
                                    if (size.height > 0) rowHeightPx = size.height.toFloat()
                                }
                                .graphicsLayer {
                                    translationY = if (isDragging) dragOffsetY else 0f
                                    scaleX = if (isDragging) 1.02f else 1f
                                    scaleY = if (isDragging) 1.02f else 1f
                                }
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .clip(rowShape)
                                .background(
                                    if (isDragging) {
                                        COUITheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .clickable(
                                    enabled = canToggle,
                                    onClick = onRowToggle,
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .semantics { contentDescription = "拖动调整${tab.label}顺序" }
                                    .pointerInput(name) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                draggingName = name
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
                                                val curIdx = currentOrder.indexOf(name)
                                                if (curIdx < 0) return@detectVerticalDragGestures
                                                val deltaSteps = (dragOffsetY / stepHeight).roundToInt()
                                                val targetIdx = (curIdx + deltaSteps).coerceIn(0, currentOrder.lastIndex)
                                                if (targetIdx != curIdx) {
                                                    val next = currentOrder.toMutableList()
                                                    val moved = next.removeAt(curIdx)
                                                    next.add(targetIdx, moved)
                                                    draftOrder = next
                                                    dragOffsetY -= (targetIdx - curIdx) * stepHeight
                                                    if (currentHapticsOn) {
                                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                                    }
                                                } else {
                                                    if (curIdx == 0 && dragOffsetY < 0f) {
                                                        dragOffsetY = dragOffsetY.coerceAtLeast(-stepHeight * 0.25f)
                                                    } else if (curIdx == currentOrder.lastIndex && dragOffsetY > 0f) {
                                                        dragOffsetY = dragOffsetY.coerceAtMost(stepHeight * 0.25f)
                                                    }
                                                }
                                            },
                                            onDragEnd = {
                                                draggingName = null
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingName = null
                                                dragOffsetY = 0f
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

                            Spacer(Modifier.width(4.dp))

                            Text(
                                text = tab.label,
                                modifier = Modifier
                                    .weight(1f)
                                    .alpha(if (checked) 1f else 0.5f),
                            )

                            Row(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .clip(pillShape)
                                    .background(
                                        if (isDefault) {
                                            COUITheme.colorScheme.primary.copy(alpha = 0.12f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable(
                                        enabled = checked && !isDefault,
                                        role = Role.RadioButton,
                                        onClick = onSelectDefault,
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .alpha(if (checked) 1f else 0.3f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = if (isDefault) AppIcons.HomeFilled else AppIcons.HomeOutlined,
                                    contentDescription = if (isDefault) "${tab.label}已设为首页" else "设${tab.label}为首页",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isDefault) {
                                        COUITheme.colorScheme.primary
                                    } else {
                                        COUITheme.colorScheme.onSurfaceVariantSummary
                                    },
                                )
                                if (isDefault) {
                                    Text(
                                        text = "首页",
                                        style = COUITheme.textStyles.footnote1,
                                        color = COUITheme.colorScheme.primary,
                                    )
                                }
                            }

                            Switch(
                                checked = checked,
                                onCheckedChange = { next -> setTabVisible(name, next) },
                                enabled = canToggle,
                            )
                        }
                    }
                }
            }
            if (visibleCount == 1) {
                Text(
                    "至少保留一个 tab",
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    style = COUITheme.textStyles.footnote1,
                )
            }
            DialogButtonBar(
                negative = DialogButtonBarAction(text = "取消", onClick = onCancelClick),
                positive = DialogButtonBarAction(
                    text = "确定",
                    recommended = true,
                    onClick = onConfirmClick,
                ),
                colors = appDialogButtonColors(),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

private fun resolveDefaultHomeTab(
    preferred: String,
    order: List<String>,
    hidden: Set<String>,
): String {
    val visible = order.filterNot { it in hidden }.ifEmpty { order }
    return preferred.takeIf { it in visible }
        ?: HomeTab.Feed.name.takeIf { it in visible }
        ?: visible.first()
}
