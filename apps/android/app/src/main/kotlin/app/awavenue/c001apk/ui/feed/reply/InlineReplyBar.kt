package app.awavenue.c001apk.ui.feed.reply

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.common.AppIcons
import app.awavenue.c001apk.ui.feed.detail.SelectedImage
import coil3.compose.AsyncImage
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Photos
import io.github.suqi8.coui.kmp.icon.extended.Send
import io.github.suqi8.coui.kmp.theme.COUITheme
import java.io.File

/** What the inline bar is answering: the reply row the user tapped, or nothing for the thread root. */
internal data class InlineReplyTarget(val id: String, val username: String)

/**
 * The reply thread's own composer: a real capsule input that sits at the bottom of the page, with
 * the reply target, the picked pictures and the emoji drawer stacked above it.
 *
 * The full publish panel stays where it is — a new feed, an edit and a feed comment all still open
 * the sheet. This bar only answers a reply, which is the one thing a thread page needs without
 * covering the thread it is answering.
 */
@Composable
internal fun InlineReplyBar(
    draft: TextFieldValue,
    onDraftChange: (TextFieldValue) -> Unit,
    target: InlineReplyTarget?,
    onClearTarget: () -> Unit,
    pictures: List<SelectedImage>,
    onRemovePicture: (Int) -> Unit,
    onPickImage: () -> Unit,
    emojiOpen: Boolean,
    onToggleEmoji: () -> Unit,
    onPickEmoji: (String) -> Unit,
    sending: Boolean,
    onSend: () -> Unit,
    focusRequester: FocusRequester,
    focusTick: Int,
    interactionSource: MutableInteractionSource,
    panelBackground: androidx.compose.ui.graphics.Color,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
) {
    val scheme = COUITheme.colorScheme
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val parsed = remember(draft.text) { parseEmojiTransform(draft.text, EmojiSlotFontSize) }
    val visualTransformation = remember {
        VisualTransformation { annotated ->
            val result = parseEmojiTransform(annotated.text, EmojiSlotFontSize)
            TransformedText(result.transformed, result.offsetMapping)
        }
    }
    val emojiPainter = rememberVectorPainter(AppIcons.EmojiEmotions)
    val photoPainter = rememberVectorPainter(COUIIcons.Photos)
    val sendPainter = rememberVectorPainter(COUIIcons.Send)
    val canSend = draft.text.isNotBlank() && !sending

    val submit: () -> Unit = {
        if (canSend) {
            keyboard?.hide()
            onSend()
        }
    }

    // A tap on 回复 asks for the keyboard; the tick is what tells this apart from the bar simply
    // being on screen, so opening the page never grabs the keyboard on its own.
    LaunchedEffect(focusTick) {
        if (focusTick == 0) return@LaunchedEffect
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (pictures.isNotEmpty()) {
            PickedPicturesRow(
                pictures = pictures,
                onRemove = onRemovePicture,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
            )
        }
        MessageInputBar(
            value = draft,
            onValueChange = { next -> onDraftChange(deleteWholeEmojiOnBackspace(draft, next)) },
            onSubmit = submit,
            backdrop = backdrop,
            surfaceColor = panelBackground,
            surfacePadding = PaddingValues(
                start = 12.dp,
                top = if (pictures.isNotEmpty()) 6.dp else 20.dp,
                end = 12.dp,
                bottom = if (emojiOpen) 8.dp else bottomPadding,
            ),
            placeholder = if (target == null) "发一条友善的回复" else "回复 @${target.username}",
            header = target?.let { current ->
                {
                    ReplyTargetInlineHeader(
                        username = current.username,
                        onClear = onClearTarget,
                    )
                }
            },
            trailingActions = listOf(
                CouiMessageInputAction(
                    icon = emojiPainter,
                    contentDescription = "表情",
                    onClick = onToggleEmoji,
                    tint = if (emojiOpen) scheme.primary else null,
                ),
                CouiMessageInputAction(
                    icon = photoPainter,
                    contentDescription = "图片",
                    onClick = onPickImage,
                ),
            ),
            primaryAction = if (draft.text.isNotEmpty()) {
                CouiMessageInputAction(
                    icon = sendPainter,
                    contentDescription = "发送",
                    onClick = submit,
                    enabled = canSend,
                )
            } else {
                null
            },
            focusRequester = focusRequester,
            interactionSource = interactionSource,
            visualTransformation = visualTransformation,
            offsetMapping = parsed.offsetMapping,
            textOverlay = { layout -> EmojiInlineOverlay(parsed, layout) },
        )
        InlineEmojiDrawer(
            visible = emojiOpen,
            panelBackground = panelBackground,
            onPick = onPickEmoji,
            bottomPadding = bottomPadding,
        )
    }
}

@Composable
private fun ReplyTargetInlineHeader(username: String, onClear: () -> Unit) {
    val scheme = COUITheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 9.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "回复 ",
                style = COUITheme.textStyles.footnote2,
                color = scheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
            Text(
                text = "@$username",
                style = COUITheme.textStyles.footnote2,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClear),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = COUIIcons.Close,
                contentDescription = "取消回复",
                modifier = Modifier.size(14.dp),
                tint = scheme.onSurfaceVariantSummary,
            )
        }
    }
}

/** The picked pictures waiting to be sent, each with its own remove button. */
@Composable
private fun PickedPicturesRow(
    pictures: List<SelectedImage>,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        pictures.forEachIndexed { index, picture ->
            if (index > 0) Spacer(Modifier.width(8.dp))
            Box(Modifier.size(64.dp)) {
                AsyncImage(
                    model = picture.remoteUrl ?: File(picture.path),
                    contentDescription = null,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(app.awavenue.c001apk.ui.common.rememberSquircleShape(10.dp)),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(scheme.surface.copy(alpha = 0.8f))
                        .clickable { onRemove(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = COUIIcons.Close,
                        contentDescription = "移除",
                        modifier = Modifier.size(14.dp),
                        tint = scheme.onSurface,
                    )
                }
            }
        }
    }
}

/**
 * The emoji drawer under the bar. It carries its own opaque background and a divider so the list
 * behind it does not show through, and it swallows taps so the list under it does not react.
 */
@Composable
private fun InlineEmojiDrawer(
    visible: Boolean,
    panelBackground: androidx.compose.ui.graphics.Color,
    onPick: (String) -> Unit,
    bottomPadding: Dp,
) {
    AnimatedVisibility(visible = visible) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(panelBackground)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            HorizontalDivider(thickness = 0.5.dp, color = COUITheme.colorScheme.dividerLine)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = bottomPadding),
            ) {
                EmojiPanel(
                    modifier = Modifier.height(212.dp).padding(top = 8.dp),
                    onPick = onPick,
                )
            }
        }
    }
}
