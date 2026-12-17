package app.awavenue.c001apk.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.MessageInputAction
import io.github.suqi8.coui.kmp.basic.MessageInputBar
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.rememberCouiImeInsets
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Filter
import io.github.suqi8.coui.kmp.icon.extended.Ok
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The 筛选 ball in the bar's leading slot. It owns the tab's three-dot menu, anchored above
 * itself: 筛选 is a leaf that opens the name/package field, 排序 is a cascading row whose second
 * level lists each order with 正序 and 倒序.
 */
@Composable
fun AppFilterBall(
    filter: AppFilterState,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val entries = remember(filter.query, filter.sort, filter.ascending) {
        listOf(
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "筛选",
                        summary = filter.query.ifBlank { null },
                        onClick = {
                            filter.menuOpen = false
                            filter.searchOpen = true
                        },
                    ),
                ),
            ),
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "排序",
                        summary = "${filter.sort.label} · ${if (filter.ascending) "正序" else "倒序"}",
                        children = AppSort.entries.flatMap { sort ->
                            listOf(true, false).map { ascending ->
                                DropdownItem(
                                    text = sort.label,
                                    summary = if (ascending) "正序" else "倒序",
                                    selected = filter.sort == sort && filter.ascending == ascending,
                                    onClick = {
                                        filter.sort = sort
                                        filter.ascending = ascending
                                    },
                                )
                            }
                        },
                    ),
                ),
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = { filter.menuOpen = true },
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            COUIIcons.Filter,
            contentDescription = "筛选应用",
            tint = if (filter.active) {
                COUITheme.colorScheme.primary
            } else {
                COUITheme.colorScheme.onSurface
            },
        )
        OverlayCascadingListPopup(
            show = filter.menuOpen,
            entries = entries,
            alignment = PopupPositionProvider.Align.BottomStart,
            onDismissRequest = { filter.menuOpen = false },
        )
    }
}

/**
 * The name/package field the menu's 筛选 row opens. Uses COUI's floating capsule [MessageInputBar]
 * over the window's IME insets so it rides cleanly above the keyboard and blurs the list behind it.
 */
@Composable
fun AppFilterSearchPanel(
    filter: AppFilterState,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val field = rememberTextFieldState(filter.query)
    LaunchedEffect(filter.query) {
        if (field.text.toString() != filter.query) {
            field.edit { replace(0, length, filter.query) }
        }
    }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }
            .distinctUntilChanged()
            .collect { current ->
                if (current != filter.query) {
                    filter.query = current
                }
            }
    }

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val closePanel: () -> Unit = {
        keyboard?.hide()
        focusManager.clearFocus()
        filter.searchOpen = false
    }

    BackHandler(enabled = filter.searchOpen, onBack = closePanel)

    // The row is tapped to type, so the field takes focus as soon as the panel has entered; a
    // request on a zero-size node would leave the keyboard closed.
    LaunchedEffect(filter.searchOpen) {
        if (filter.searchOpen) {
            delay(160)
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        } else {
            keyboard?.hide()
            focusManager.clearFocus()
        }
    }

    AnimatedVisibility(
        visible = filter.searchOpen,
        modifier = modifier,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(120)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(rememberCouiImeInsets()),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.12f))
                    .then(
                        if (filter.searchOpen) {
                            Modifier.clickable(interactionSource = null, indication = null, onClick = closePanel)
                        } else {
                            Modifier
                        },
                    ),
            )
            val clearPainter = rememberVectorPainter(COUIIcons.Close)
            val okPainter = rememberVectorPainter(COUIIcons.Ok)
            val hasText = field.text.isNotEmpty()
            MessageInputBar(
                state = field,
                onSubmit = closePanel,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .focusRequester(focusRequester),
                backdrop = backdrop,
                placeholder = "筛选应用名或包名",
                lineLimits = TextFieldLineLimits.SingleLine,
                trailingAction = if (hasText) {
                    MessageInputAction(
                        icon = clearPainter,
                        contentDescription = "清空",
                        onClick = {
                            field.edit { replace(0, length, "") }
                            filter.query = ""
                        },
                    )
                } else {
                    null
                },
                primaryAction = MessageInputAction(
                    icon = okPainter,
                    contentDescription = "完成",
                    onClick = closePanel,
                ),
            )
        }
    }
}
