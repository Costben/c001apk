package app.awavenue.c001apk.ui.feed.reply

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.awavenue.c001apk.ui.text.EmojiFiles
import coil3.compose.AsyncImage
import kotlin.math.roundToInt

private val EmojiTokenRegex = Regex("\\[[^\\[\\]\\n]{1,64}\\]")

// A full-width non-space placeholder: a run of them wraps like text, where a space would be
// hung at the end of a line and leave the following emoji outside it.
private const val EMOJI_SLOT_CHAR = '\u3007'

internal data class ParsedEmojiSpan(
    val origStart: Int,
    val origEnd: Int,
    val transOffset: Int,
    val file: String,
    val code: String,
)

internal data class EmojiTransformResult(
    val transformed: AnnotatedString,
    val spans: List<ParsedEmojiSpan>,
    val offsetMapping: OffsetMapping,
)

/**
 * Replaces every `[表情]` code the bundled emoji table knows with one transparent placeholder and
 * records where each landed, so [EmojiInlineOverlay] can pin the image onto its slot. Codes the
 * table does not carry stay plain text.
 */
internal fun parseEmojiTransform(
    text: String,
    slotFontSize: TextUnit,
): EmojiTransformResult {
    if (text.isEmpty() || '[' !in text) {
        return EmojiTransformResult(AnnotatedString(text), emptyList(), OffsetMapping.Identity)
    }

    val spans = ArrayList<ParsedEmojiSpan>()
    val builder = AnnotatedString.Builder()
    var cursor = 0
    EmojiTokenRegex.findAll(text).forEach { match ->
        val file = EmojiFiles[match.value] ?: return@forEach
        if (match.range.first > cursor) {
            builder.append(text.substring(cursor, match.range.first))
        }
        val transOffset = builder.length
        builder.pushStyle(SpanStyle(color = androidx.compose.ui.graphics.Color.Transparent, fontSize = slotFontSize))
        builder.append(EMOJI_SLOT_CHAR)
        builder.pop()
        spans += ParsedEmojiSpan(
            origStart = match.range.first,
            origEnd = match.range.last + 1,
            transOffset = transOffset,
            file = file,
            code = match.value,
        )
        cursor = match.range.last + 1
    }
    if (spans.isEmpty()) {
        return EmojiTransformResult(AnnotatedString(text), emptyList(), OffsetMapping.Identity)
    }
    if (cursor < text.length) {
        builder.append(text.substring(cursor))
    }

    val transformed = builder.toAnnotatedString()
    val origLen = text.length
    val transLen = transformed.length
    val mapping = object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int {
            val o = offset.coerceIn(0, origLen)
            var delta = 0
            for (span in spans) {
                if (o <= span.origStart) break
                if (o < span.origEnd) return (span.transOffset + 1).coerceIn(0, transLen)
                delta += (span.origEnd - span.origStart) - 1
            }
            return (o - delta).coerceIn(0, transLen)
        }

        override fun transformedToOriginal(offset: Int): Int {
            val t = offset.coerceIn(0, transLen)
            var delta = 0
            for (span in spans) {
                if (t <= span.transOffset) break
                delta += (span.origEnd - span.origStart) - 1
            }
            return (t + delta).coerceIn(0, origLen)
        }
    }
    return EmojiTransformResult(transformed, spans, mapping)
}

/**
 * Backspace that lands on the `]` of a whole `[表情]` code removes the code instead of leaving a
 * broken half of it behind.
 */
internal fun deleteWholeEmojiOnBackspace(
    oldValue: TextFieldValue,
    newValue: TextFieldValue,
): TextFieldValue {
    if (!oldValue.selection.collapsed || !newValue.selection.collapsed) return newValue
    if (newValue.text.length != oldValue.text.length - 1) return newValue
    val delIdx = newValue.selection.start
    if (delIdx !in oldValue.text.indices || oldValue.text[delIdx] != ']') return newValue
    if (oldValue.text.substring(0, delIdx) != newValue.text.substring(0, delIdx)) return newValue
    if (oldValue.text.substring(delIdx + 1) != newValue.text.substring(delIdx)) return newValue

    val searchStart = (delIdx - 63).coerceAtLeast(0)
    val openIdx = oldValue.text.lastIndexOf('[', startIndex = delIdx - 1)
    if (openIdx < searchStart || openIdx < 0) return newValue
    val token = oldValue.text.substring(openIdx, delIdx + 1)
    if (token !in EmojiFiles) return newValue
    return TextFieldValue(
        text = oldValue.text.removeRange(openIdx, delIdx + 1),
        selection = androidx.compose.ui.text.TextRange(openIdx),
    )
}

/** Draws each parsed emoji over the placeholder its transform left in the field. */
@Composable
internal fun EmojiInlineOverlay(
    parsed: EmojiTransformResult,
    layout: TextLayoutResult?,
) {
    if (parsed.spans.isEmpty() ||
        layout == null ||
        layout.layoutInput.text.text != parsed.transformed.text
    ) {
        return
    }
    val density = LocalDensity.current
    parsed.spans.forEach { span ->
        if (span.transOffset in 0 until layout.layoutInput.text.length) {
            val box = layout.getBoundingBox(span.transOffset)
            val slotW = (box.right - box.left).coerceAtLeast(1f)
            val slotH = (box.bottom - box.top).coerceAtLeast(1f)
            val iconPx = (minOf(slotW, slotH) * 0.92f).roundToInt().coerceAtLeast(1)
            val offsetX = (box.left + (slotW - iconPx) / 2f).roundToInt()
            val offsetY = (box.top + (slotH - iconPx) / 2f).roundToInt()
            val iconDp = with(density) { iconPx.toDp() }
            val model = remember(span.file) { "file:///android_asset/emojis/${span.file}" }
            Box(Modifier.offset { IntOffset(offsetX, offsetY) }) {
                AsyncImage(
                    model = model,
                    contentDescription = span.code,
                    modifier = Modifier.size(iconDp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}

/** Inserts [token] at the caret; null when the result would pass [maxLength]. */
internal fun insertTokenInDraft(
    current: TextFieldValue,
    token: String,
    maxLength: Int,
): TextFieldValue? {
    val start = current.selection.min.coerceIn(0, current.text.length)
    val end = current.selection.max.coerceIn(start, current.text.length)
    val merged = current.text.replaceRange(start, end, token)
    if (merged.length > maxLength) return null
    return TextFieldValue(merged, androidx.compose.ui.text.TextRange(start + token.length))
}

/** The font size the placeholder slot is laid out at: one emoji square inside the line. */
internal val EmojiSlotFontSize = 20.sp
