package app.awavenue.c001apk.ui.feed.reply

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.LocalTransitionFastGlass
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.BlendColorEntry
import io.github.suqi8.coui.kmp.blur.BlurBlendMode
import io.github.suqi8.coui.kmp.blur.BlurDefaults
import io.github.suqi8.coui.kmp.blur.DelegatingBackdrop
import io.github.suqi8.coui.kmp.blur.InternalCouiBlurApi
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.isBlurEnabled
import io.github.suqi8.coui.kmp.blur.textureBlur
import io.github.suqi8.coui.kmp.shader.isRuntimeShaderSupported
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.max
import kotlin.math.roundToInt

/** Ported from BiliCO's COUI capsule `MessageInputBar` & caustic/rim helpers. */
@Immutable
internal data class CouiMessageInputAction(
    val icon: Painter,
    val contentDescription: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val tint: Color? = null,
)

@Immutable
internal data class CouiMessageInputBarColors(
    val content: Color,
    val hint: Color,
    val cursor: Color,
    val pressedIcon: Color,
)

private val HeaderExpandEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)

internal object CouiMessageInputBarDefaults {
    val cornerRadius = 24.dp
    val minHeight = 50.dp
    private val maxSingleLineCapsuleHeight = 54.dp

    @Composable
    fun shape(): Shape {
        val squircleEnabled = isSquircleEnabled()
        return remember(squircleEnabled) {
            ComposerCapsuleShape(
                maxCapsuleHeight = maxSingleLineCapsuleHeight,
                multiLineRadius = cornerRadius,
                squircleEnabled = squircleEnabled,
            )
        }
    }

    val surfacePadding = PaddingValues(start = 16.dp, top = 28.dp, end = 16.dp, bottom = 16.dp)
    internal val surfaceGradientTop = 6.dp
    internal val leadingActionSize = 40.dp
    internal val actionSize = 48.dp
    internal val iconSize = 24.dp
    internal val textStartWithLeadingAction = 46.dp
    internal val textStart = 16.dp
    internal val textEnd = 16.dp
    internal val textActionSpacing = 4.dp
    internal val leadingActionStart = 6.dp
    internal val leadingActionBottom = 5.dp
    internal val actionsEnd = 2.dp
    internal val actionsBottom = 1.dp
    internal val headerEditorMinHeight = 44.dp
    internal val headerTextPadding = 10.dp
    internal val actionSpacing = (-10).dp
    internal val textPadding = 14.dp
    internal val placeholderOffsetY = (-0.5).dp
    internal const val actionDurationMillis = 280
    internal const val hiddenIconScale = 0.8f
    internal const val blurRadius = 25f

    internal fun backgroundColor(dark: Boolean): Color = Color(if (dark) 0xFA1E1E1E else 0xFAFAFAFA)

    @Composable
    internal fun surfaceColors(
        dark: Boolean,
        blurEnabled: Boolean,
        surfaceColor: Color = COUITheme.colorScheme.surface,
    ): List<Color> {
        val background = COUITheme.colorScheme.background
        return remember(dark, blurEnabled, surfaceColor, background) {
            when {
                dark && !blurEnabled -> listOf(surfaceColor, surfaceColor)
                dark -> listOf(Color.Transparent, surfaceColor.copy(alpha = 0.8f))
                blurEnabled -> listOf(surfaceColor.copy(alpha = 0f), surfaceColor)
                else -> listOf(Color(0x00C2C2C2), surfaceColor.copy(alpha = 0.8f))
            }
        }
    }

    @Composable
    fun colors(dark: Boolean = COUITheme.colorScheme.background.luminance() < 0.5f): CouiMessageInputBarColors {
        val scheme = COUITheme.colorScheme
        return CouiMessageInputBarColors(
            content = scheme.onSurface,
            hint = scheme.onSurface.copy(alpha = if (dark) 0.3f else 0.26f),
            cursor = scheme.primary,
            pressedIcon = scheme.onSurface.copy(alpha = 138f / 255f),
        )
    }

    @Composable
    fun textStyle(): TextStyle {
        val density = LocalDensity.current
        val base = COUITheme.textStyles.body1
        return remember(density, base) {
            val baseLineHeightPx = with(density) {
                if (base.lineHeight.isSp) base.lineHeight.toPx() else 16.sp.toPx() * 1.158f
            }
            base.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = with(density) { (baseLineHeightPx + 3.dp.toPx()).toSp() },
            )
        }
    }

    @Composable
    fun placeholderStyle(): TextStyle {
        val base = COUITheme.textStyles.body1
        return remember(base) {
            base.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }

    internal fun blendColors(dark: Boolean): List<BlendColorEntry> = if (dark) {
        listOf(
            BlendColorEntry(Color(0x80666666), BlurBlendMode.Overlay),
            BlendColorEntry(Color(0xB3262626), BlurBlendMode.Luminosity),
        )
    } else {
        listOf(
            BlendColorEntry(Color(0xB3666666), BlurBlendMode.ColorDodge),
            BlendColorEntry(Color(0x99F5F5F5), BlurBlendMode.Luminosity),
        )
    }
}

@Composable
internal fun MessageInputBar(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    dark: Boolean = COUITheme.colorScheme.background.luminance() < 0.5f,
    backdrop: Backdrop? = LocalBackdrop.current,
    colors: CouiMessageInputBarColors = CouiMessageInputBarDefaults.colors(dark),
    shape: Shape = CouiMessageInputBarDefaults.shape(),
    surfaceColor: Color = COUITheme.colorScheme.surface,
    surfacePadding: PaddingValues = CouiMessageInputBarDefaults.surfacePadding,
    textStyle: TextStyle = TextStyle.Default,
    placeholder: String = "",
    placeholderStyle: TextStyle = TextStyle.Default,
    placeholderMaxLines: Int = 1,
    placeholderOverflow: TextOverflow = TextOverflow.Ellipsis,
    maxLines: Int = 4,
    header: (@Composable () -> Unit)? = null,
    leadingAction: CouiMessageInputAction? = null,
    trailingActions: List<CouiMessageInputAction> = emptyList(),
    primaryAction: CouiMessageInputAction? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    visualTransformation: VisualTransformation = VisualTransformation.None,
    offsetMapping: OffsetMapping = OffsetMapping.Identity,
    textOverlay: (@Composable BoxScope.(TextLayoutResult?) -> Unit)? = null,
) {
    require(placeholderMaxLines > 0) { "placeholderMaxLines must be > 0" }
    val blurEnabled = isRuntimeShaderSupported() && isBlurEnabled() && backdrop != null && !LocalTransitionFastGlass.current
    val density = LocalDensity.current
    var ownsFocus by remember { mutableStateOf(false) }
    var multiline by remember { mutableStateOf(false) }

    val hasHeader = header != null
    var retainedHeader by remember { mutableStateOf(header) }
    if (header != null) retainedHeader = header
    val headerProgress by animateFloatAsState(
        targetValue = if (hasHeader) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = HeaderExpandEasing),
        label = "headerProgress",
    )
    LaunchedEffect(hasHeader, headerProgress) {
        if (!hasHeader && headerProgress == 0f) retainedHeader = null
    }

    val leadingVisible = leadingAction != null
    val leadingPresence by animateFloatAsState(
        targetValue = if (leadingVisible) 1f else 0f,
        animationSpec = tween(durationMillis = CouiMessageInputBarDefaults.actionDurationMillis, easing = FastOutSlowInEasing),
        label = "leadingPresence",
    )
    val primaryVisible = primaryAction != null
    val primaryPresence by animateFloatAsState(
        targetValue = if (primaryVisible) 1f else 0f,
        animationSpec = tween(durationMillis = CouiMessageInputBarDefaults.actionDurationMillis, easing = FastOutSlowInEasing),
        label = "primaryPresence",
    )

    val textPadding = if (hasHeader) CouiMessageInputBarDefaults.headerTextPadding else CouiMessageInputBarDefaults.textPadding
    val editorMinHeight = if (hasHeader) CouiMessageInputBarDefaults.headerEditorMinHeight else CouiMessageInputBarDefaults.minHeight
    val actionsRowHeight = editorMinHeight
    val actionsBottom = if (hasHeader) 0.dp else CouiMessageInputBarDefaults.actionsBottom

    val textStart by animateDpAsState(
        targetValue = if (leadingVisible) {
            CouiMessageInputBarDefaults.textStartWithLeadingAction
        } else {
            CouiMessageInputBarDefaults.textStart
        },
        animationSpec = tween(durationMillis = CouiMessageInputBarDefaults.actionDurationMillis, easing = FastOutSlowInEasing),
        label = "textStart",
    )
    val slotCount = trailingActions.size + (if (primaryVisible) 1 else 0)
    val targetTextEnd = if (slotCount == 0) {
        CouiMessageInputBarDefaults.textEnd
    } else {
        val slotStep = CouiMessageInputBarDefaults.actionSize + CouiMessageInputBarDefaults.actionSpacing
        CouiMessageInputBarDefaults.actionsEnd +
            CouiMessageInputBarDefaults.actionSize +
            slotStep * (slotCount - 1) +
            CouiMessageInputBarDefaults.textActionSpacing
    }
    val textEnd by animateDpAsState(
        targetValue = targetTextEnd,
        animationSpec = tween(durationMillis = CouiMessageInputBarDefaults.actionDurationMillis, easing = FastOutSlowInEasing),
        label = "textEnd",
    )

    val contentColor = if (enabled) colors.content else colors.content.copy(alpha = colors.content.alpha * 0.38f)
    val resolvedTextStyle = CouiMessageInputBarDefaults.textStyle().merge(textStyle).copy(color = contentColor)
    val resolvedPlaceholderStyle = CouiMessageInputBarDefaults.placeholderStyle().merge(placeholderStyle).copy(color = colors.hint)
    val lineHeightDp = with(density) {
        if (resolvedTextStyle.lineHeight.isSp) resolvedTextStyle.lineHeight.toDp() else 22.dp
    }
    val maxEditorHeight = (lineHeightDp * maxLines + textPadding * 2).coerceAtLeast(editorMinHeight)
    val scrollState = rememberScrollState()
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(value.selection, textLayout, viewportHeightPx) {
        val layout = textLayout ?: return@LaunchedEffect
        if (viewportHeightPx <= 0) return@LaunchedEffect
        val transLen = layout.layoutInput.text.length
        val transCursor = offsetMapping.originalToTransformed(value.selection.end).coerceIn(0, transLen)
        val cursorRect = layout.getCursorRect(transCursor)
        val padPx = with(density) { textPadding.roundToPx() }
        val visibleTop = scrollState.value
        val visibleBottom = visibleTop + viewportHeightPx
        val targetTop = (cursorRect.top + padPx - 4).toInt()
        val targetBottom = (cursorRect.bottom + padPx * 2 + 4).toInt()
        when {
            targetTop < visibleTop -> scrollState.scrollTo(targetTop.coerceAtLeast(0))
            targetBottom > visibleBottom -> scrollState.scrollTo((targetBottom - viewportHeightPx).coerceAtLeast(0))
        }
    }

    MessageInputBarSurface(
        modifier = modifier,
        backdrop = backdrop,
        colors = CouiMessageInputBarDefaults.surfaceColors(dark, blurEnabled, surfaceColor),
    ) { surfaceBackdrop ->
        val capsuleModifier = Modifier
            .padding(surfacePadding)
            .fillMaxWidth()
            .heightIn(min = CouiMessageInputBarDefaults.minHeight)
            .dropShadow(shape) {
                radius = 20.dp.toPx()
                color = Color.Black
                offset = Offset(0f, 4.9.dp.toPx())
                alpha = if (dark) 0.36f else 0.12f
            }
            .then(if (dark && blurEnabled) Modifier.chipTabCausticLight() else Modifier)
            .then(
                if (blurEnabled && surfaceBackdrop != null) {
                    Modifier.textureBlur(
                        backdrop = surfaceBackdrop,
                        shape = shape,
                        blurRadius = CouiMessageInputBarDefaults.blurRadius,
                        colors = BlurDefaults.blurColors(blendColors = CouiMessageInputBarDefaults.blendColors(dark)),
                        highlight = null,
                    )
                } else {
                    Modifier.background(CouiMessageInputBarDefaults.backgroundColor(dark), shape)
                },
            )
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this@drawWithCache)
                val silhouette = Path().apply { addOutline(outline) }
                onDrawWithContent {
                    clipPath(silhouette) {
                        drawChipTabCheckedRim(silhouette = silhouette, isDark = dark)
                        this@onDrawWithContent.drawContent()
                    }
                }
            }
            .clip(shape)

        Column(modifier = capsuleModifier) {
            val currentHeader = retainedHeader
            if (currentHeader != null) {
                AnimatedHeaderLane(progress = headerProgress) {
                    currentHeader()
                }
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = textStart, end = textEnd)
                        .heightIn(min = editorMinHeight, max = maxEditorHeight)
                        .onSizeChanged { viewportHeightPx = it.height }
                        .verticalScroll(scrollState),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { ownsFocus = it.hasFocus },
                        enabled = enabled,
                        textStyle = resolvedTextStyle,
                        interactionSource = interactionSource,
                        cursorBrush = SolidColor(colors.cursor),
                        minLines = 1,
                        maxLines = Int.MAX_VALUE,
                        visualTransformation = visualTransformation,
                        onTextLayout = { result ->
                            textLayout = result
                            multiline = result.lineCount > 1
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (enabled) onSubmit() }),
                        decorationBox = { field ->
                            Box(
                                modifier = Modifier.heightIn(min = editorMinHeight),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = textPadding),
                                ) {
                                    field()
                                    textOverlay?.invoke(this, textLayout)
                                }
                                if (value.text.isEmpty() && placeholder.isNotEmpty()) {
                                    BasicText(
                                        text = placeholder,
                                        modifier = Modifier.graphicsLayer {
                                            translationY = CouiMessageInputBarDefaults.placeholderOffsetY.toPx()
                                        },
                                        style = resolvedPlaceholderStyle,
                                        maxLines = placeholderMaxLines,
                                        overflow = placeholderOverflow,
                                    )
                                }
                            }
                        },
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .width(textStart)
                        .height(actionsRowHeight)
                        .clipToBounds(),
                ) {
                    MessageAction(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .wrapContentSize(Alignment.BottomStart, unbounded = true)
                            .padding(
                                start = CouiMessageInputBarDefaults.leadingActionStart,
                                bottom = if (hasHeader) 2.dp else CouiMessageInputBarDefaults.leadingActionBottom,
                            )
                            .size(CouiMessageInputBarDefaults.leadingActionSize),
                        action = leadingAction,
                        color = colors.content,
                        enabled = enabled,
                        visible = leadingVisible,
                        presence = leadingPresence,
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .width(textEnd)
                        .height(actionsRowHeight)
                        .clipToBounds(),
                ) {
                    val slotStep = CouiMessageInputBarDefaults.actionSize + CouiMessageInputBarDefaults.actionSpacing
                    trailingActions.forEachIndexed { index, action ->
                        val reverseIndex = trailingActions.lastIndex - index
                        val shift = -slotStep * (reverseIndex + primaryPresence)
                        MessageAction(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .wrapContentSize(Alignment.BottomEnd, unbounded = true)
                                .padding(
                                    end = CouiMessageInputBarDefaults.actionsEnd,
                                    bottom = actionsBottom,
                                )
                                .offset(x = shift)
                                .size(CouiMessageInputBarDefaults.actionSize),
                            action = action,
                            color = action.tint ?: colors.content,
                            enabled = enabled,
                            visible = true,
                            presence = 1f,
                        )
                    }
                    MessageAction(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .wrapContentSize(Alignment.BottomEnd, unbounded = true)
                            .padding(
                                end = CouiMessageInputBarDefaults.actionsEnd,
                                bottom = actionsBottom,
                            )
                            .size(CouiMessageInputBarDefaults.actionSize),
                        action = primaryAction,
                        color = primaryAction?.tint ?: colors.content,
                        enabled = enabled,
                        visible = primaryVisible,
                        presence = primaryPresence,
                        pressedColor = colors.pressedIcon,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedHeaderLane(
    progress: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = {
            Box(modifier = Modifier.graphicsLayer { alpha = progress }) {
                content()
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds(),
    ) { measurables, constraints ->
        val placeable = measurables.first().measure(
            constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity),
        )
        val laneHeight = (placeable.height * progress.coerceIn(0f, 1f)).roundToInt()
        layout(constraints.maxWidth, laneHeight) {
            placeable.placeRelative(0, laneHeight - placeable.height)
        }
    }
}

@Composable
private fun MessageAction(
    modifier: Modifier,
    action: CouiMessageInputAction?,
    color: Color,
    enabled: Boolean,
    visible: Boolean,
    presence: Float,
    pressedColor: Color = color,
) {
    var retainedAction by remember { mutableStateOf(action) }
    val displayedAction = action ?: retainedAction
    SideEffect { retainedAction = if (visible || presence > 0f) displayedAction else null }
    if (displayedAction == null || (!visible && presence == 0f)) return
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val actionEnabled = enabled && displayedAction.enabled
    val interactionModifier = if (visible) {
        Modifier
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = actionEnabled,
                role = Role.Button,
                onClick = displayedAction.onClick,
            )
            .semantics { contentDescription = displayedAction.contentDescription }
    } else {
        Modifier.clearAndSetSemantics {}
    }
    val resolvedColor = displayedAction.tint ?: color
    val resolvedPressed = displayedAction.tint?.copy(alpha = 138f / 255f) ?: pressedColor
    val tint = if (!actionEnabled) {
        resolvedColor.copy(alpha = resolvedColor.alpha * 0.38f)
    } else if (pressed) {
        resolvedPressed
    } else {
        resolvedColor
    }
    Box(modifier = modifier.then(interactionModifier), contentAlignment = Alignment.Center) {
        Icon(
            painter = displayedAction.icon,
            contentDescription = null,
            modifier = Modifier
                .size(CouiMessageInputBarDefaults.iconSize)
                .graphicsLayer {
                    alpha = presence
                    scaleX = CouiMessageInputBarDefaults.hiddenIconScale +
                        (1f - CouiMessageInputBarDefaults.hiddenIconScale) * presence
                    scaleY = scaleX
                },
            tint = tint,
        )
    }
}

@Composable
private fun MessageInputBarSurface(
    modifier: Modifier,
    backdrop: Backdrop?,
    colors: List<Color>,
    content: @Composable (Backdrop?) -> Unit,
) {
    val veiledBackdrop = if (backdrop != null) {
        remember(backdrop, colors) {
            MessageInputVeiledBackdrop(upstreamBackdrop = backdrop, colors = colors)
        }
    } else {
        null
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                veiledBackdrop?.surfaceCoordinates = coords
                veiledBackdrop?.surfaceHeightPx = coords.size.height
            },
    ) {
        Spacer(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val top = CouiMessageInputBarDefaults.surfaceGradientTop.toPx().coerceAtMost(size.height)
                    val bottom = size.height
                    val gradient = Brush.verticalGradient(colors, startY = top, endY = bottom)
                    onDrawBehind {
                        if (bottom > top) {
                            drawRect(gradient, topLeft = Offset(0f, top), size = Size(size.width, bottom - top))
                        }
                    }
                },
        )
        content(veiledBackdrop ?: backdrop)
    }
}

@OptIn(InternalCouiBlurApi::class)
private class MessageInputVeiledBackdrop(
    override val upstreamBackdrop: Backdrop,
    private val colors: List<Color>,
) : DelegatingBackdrop {

    var surfaceCoordinates: LayoutCoordinates? = null
    var surfaceHeightPx: Int = 0

    override val isCoordinatesDependent: Boolean
        get() = upstreamBackdrop.isCoordinatesDependent

    override val offsetResidualX: Float
        get() = upstreamBackdrop.offsetResidualX

    override val offsetResidualY: Float
        get() = upstreamBackdrop.offsetResidualY

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Int,
    ) {
        with(upstreamBackdrop) {
            drawBackdrop(
                density = density,
                coordinates = coordinates,
                layerBlock = layerBlock,
                downscaleFactor = downscaleFactor,
            )
        }
        val surfaceCoords = surfaceCoordinates
        val surfaceHeight = surfaceHeightPx
        if (surfaceCoords == null || !surfaceCoords.isAttached || coordinates == null || !coordinates.isAttached || surfaceHeight <= 0) {
            return
        }
        val offsetInSurfaceY = try {
            surfaceCoords.localPositionOf(coordinates, Offset.Zero).y
        } catch (_: Exception) {
            return
        }
        val inv = if (downscaleFactor > 1) 1f / downscaleFactor else 1f
        val topPx = with(density) { CouiMessageInputBarDefaults.surfaceGradientTop.toPx() }
            .coerceAtMost(surfaceHeight.toFloat())
        val startY = (topPx - offsetInSurfaceY) * inv
        val endY = (surfaceHeight.toFloat() - offsetInSurfaceY) * inv
        if (endY <= startY + 0.5f) return

        val margin = maxOf(size.width, size.height) * 2f + 256f
        val brush = Brush.verticalGradient(
            colors = colors,
            startY = startY,
            endY = endY,
            tileMode = TileMode.Clamp,
        )
        drawRect(
            brush = brush,
            topLeft = Offset(-margin, -margin),
            size = Size(size.width + margin * 2f, size.height + margin * 2f),
        )
    }
}

internal class ComposerCapsuleShape(
    private val maxCapsuleHeight: Dp = 44.dp,
    private val multiLineRadius: Dp = 18.dp,
    private val squircleEnabled: Boolean = true,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val capsuleMaxPx = with(density) { maxCapsuleHeight.toPx() }
        val effectiveRadius = if (size.height <= capsuleMaxPx) null else multiLineRadius
        return CapsuleOutlineShape(
            cornerRadius = effectiveRadius,
            squircleEnabled = squircleEnabled,
        ).createOutline(size, layoutDirection, density)
    }

    override fun equals(other: Any?): Boolean = other is ComposerCapsuleShape &&
        other.maxCapsuleHeight == maxCapsuleHeight &&
        other.multiLineRadius == multiLineRadius &&
        other.squircleEnabled == squircleEnabled

    override fun hashCode(): Int {
        var result = maxCapsuleHeight.hashCode()
        result = 31 * result + multiLineRadius.hashCode()
        result = 31 * result + squircleEnabled.hashCode()
        return result
    }
}

private val ChipTabRimWidthLight = 0.8.dp
private val ChipTabRimWidthDark = 0.55.dp
private val ChipTabRimBleedWidth = 0.52.dp
private const val CHIP_TAB_RIM_BLEED = 0.15f
private const val CHIP_TAB_RIM_BLEED_DARK = 0.05f
private val ChipTabBottomRampLight = 1.03.dp
private val ChipTabBottomSolidLight = 1.03.dp
private val ChipTabBottomRampDark = 0.78.dp
private const val CHIP_TAB_BOTTOM_ALPHA_DARK = 0.15f
private const val CHIP_TAB_BOTTOM_ALPHA_LIGHT = 0.72f
private val ChipTabSideShadeWidth = 15.5.dp
private const val CHIP_TAB_SIDE_SHADE_ALPHA = 0.016f
private const val CHIP_TAB_SIDE_LIGHT_ALPHA = 0.15f

private val ChipTabRimStopsLight: Array<Pair<Float, Float>> = arrayOf(
    0.000f to 1.00f, 0.048f to 1.00f, 0.097f to 0.95f, 0.145f to 0.78f,
    0.194f to 0.55f, 0.242f to 0.32f, 0.290f to 0.12f, 0.355f to 0.02f,
    0.420f to 0.00f, 0.560f to 0.00f, 0.620f to 0.05f, 0.680f to 0.15f,
    0.740f to 0.40f, 0.800f to 0.66f, 0.870f to 0.90f, 0.930f to 1.00f,
    1.000f to 1.00f,
)

private val ChipTabRimStopsDark: Array<Pair<Float, Float>> = arrayOf(
    0.000f to 0.270f, 0.016f to 0.270f, 0.032f to 0.160f, 0.048f to 0.125f,
    0.065f to 0.100f, 0.081f to 0.078f, 0.097f to 0.055f, 0.113f to 0.050f,
    0.161f to 0.028f, 0.226f to 0.011f, 0.274f to 0.000f, 0.440f to 0.000f,
    0.540f to 0.006f, 0.605f to 0.011f, 0.669f to 0.022f, 0.734f to 0.033f,
    0.798f to 0.050f, 0.831f to 0.061f, 0.895f to 0.083f, 0.927f to 0.111f,
    0.976f to 0.167f, 1.000f to 0.206f,
)

internal fun DrawScope.drawChipTabCheckedRim(silhouette: Path, isDark: Boolean) {
    val width = size.width
    val height = size.height
    if (width <= 0f || height <= 0f) return

    if (!isDark) {
        val side = ChipTabSideShadeWidth.toPx().coerceAtMost(width / 2f)
        if (side > 0f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black.copy(alpha = CHIP_TAB_SIDE_SHADE_ALPHA), Color.Transparent),
                    startX = 0f,
                    endX = side,
                ),
                size = Size(side, height),
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = CHIP_TAB_SIDE_LIGHT_ALPHA)),
                    startX = width - side,
                    endX = width,
                ),
                topLeft = Offset(width - side, 0f),
                size = Size(side, height),
            )
        }
    }

    val rim = (if (isDark) ChipTabRimWidthDark else ChipTabRimWidthLight).toPx().coerceAtMost(height / 4f)
    if (rim > 0f) {
        val stops = if (isDark) ChipTabRimStopsDark else ChipTabRimStopsLight
        fun rimBrush(scale: (Float) -> Float) = Brush.verticalGradient(
            colorStops = Array(stops.size) { index ->
                stops[index].first to Color.White.copy(alpha = scale(stops[index].second))
            },
            startY = 0f,
            endY = height,
        )
        val bleed = if (isDark) CHIP_TAB_RIM_BLEED_DARK else CHIP_TAB_RIM_BLEED
        drawPath(
            path = silhouette,
            brush = rimBrush { a -> a * bleed },
            style = Stroke(width = rim * 2f + ChipTabRimBleedWidth.toPx() * 2f),
        )
        drawPath(
            path = silhouette,
            brush = rimBrush { a -> a * (1f - bleed) / (1f - a * bleed) },
            style = Stroke(width = rim * 2f),
        )
    }

    val solid = (if (isDark) 0.dp else ChipTabBottomSolidLight).toPx()
    val base = max(solid, rim)
    val ramp = (if (isDark) ChipTabBottomRampDark else ChipTabBottomRampLight).toPx()
        .coerceAtMost((height - base).coerceAtLeast(0f))
    val rampAlpha = if (isDark) CHIP_TAB_BOTTOM_ALPHA_DARK else CHIP_TAB_BOTTOM_ALPHA_LIGHT
    if (ramp > 0f) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = rampAlpha)),
                startY = height - base - ramp,
                endY = height - base,
            ),
            topLeft = Offset(0f, height - base - ramp),
            size = Size(width, ramp),
        )
    }
    if (solid > 0f) {
        drawRect(
            color = Color.White,
            topLeft = Offset(0f, height - solid),
            size = Size(width, solid),
        )
    }
}

private val ChipTabCausticDark = Color(0x33FFFFFF)
private val ChipTabCausticBottomOffset = 4.299988.dp
private val ChipTabCausticSdfWidth = 9.22998.dp

private const val CHIP_TAB_CAUSTIC_AGSL = """
uniform float2 in_half;
uniform float in_corner;
uniform float in_bottom;
uniform float in_sdf;
uniform float4 in_color;
uniform float3 in_background;
float RBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
}
half4 main(float2 pos) {
    float2 pos_optics = pos - in_half - float2(0.0, in_bottom * 0.5);
    float2 halfSizeOptics = in_half + float2(0.0, in_bottom * 0.5);
    float sdf = min(in_sdf, min(in_half.x, in_half.y));
    if (in_color.a <= 0.001 || sdf <= 0.0 || any(greaterThan(abs(pos_optics), halfSizeOptics))) {
        return half4(0.0);
    }
    halfSizeOptics = max(halfSizeOptics - sdf, float2(0.0));
    float cornerOptics = min(in_corner, min(halfSizeOptics.x, halfSizeOptics.y));
    float opticsSdf = RBox(pos_optics, halfSizeOptics, cornerOptics);
    float value = smoothstep(sdf, 0.0, opticsSdf);
    float fade = smoothstep(halfSizeOptics.y + sdf, -halfSizeOptics.y - sdf, -pos_optics.y);
    value *= fade > 0.0 ? pow(fade, 18.0) : 0.0;
    value = (value > 0.0 ? pow(value, 0.6) : 0.0) * 0.6 + 0.4 * value;
    float gray = clamp((dot(float3(0.299, 0.587, 0.114), in_background) - 0.45) * 0.6, 0.0, 1.0);
    float alpha = in_color.a * value * (1.0 - gray) * (1.0 - gray);
    return half4(in_color.rgb * alpha, alpha);
}
"""

@Composable
internal fun Modifier.chipTabCausticLight(): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val shader = remember { runCatching { RuntimeShader(CHIP_TAB_CAUSTIC_AGSL) }.getOrNull() }
        ?: return this
    val background = COUITheme.colorScheme.background
    return drawBehind {
        val halfW = size.width / 2f
        val halfH = size.height / 2f
        if (halfW <= 0f || halfH <= 0f) return@drawBehind
        val bottom = ChipTabCausticBottomOffset.toPx().toInt().toFloat()
        val sdf = ChipTabCausticSdfWidth.toPx().toInt().toFloat()
        val cornerPx = (size.minDimension / 2f) * 1.41421356f
        shader.setFloatUniform("in_half", halfW, halfH)
        shader.setFloatUniform("in_corner", cornerPx)
        shader.setFloatUniform("in_bottom", bottom)
        shader.setFloatUniform("in_sdf", sdf)
        shader.setFloatUniform(
            "in_color",
            ChipTabCausticDark.red,
            ChipTabCausticDark.green,
            ChipTabCausticDark.blue,
            ChipTabCausticDark.alpha,
        )
        shader.setFloatUniform("in_background", background.red, background.green, background.blue)
        drawRect(
            brush = ShaderBrush(shader),
            size = Size(size.width, size.height + bottom),
            blendMode = BlendMode.Plus,
        )
    }
}

internal val EmojiIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Emoji",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = addPathNodes(
                "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2z" +
                    "M12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z" +
                    "M15.5,11c0.83,0 1.5,-0.67 1.5,-1.5S16.33,8 15.5,8 14,8.67 14,9.5s0.67,1.5 1.5,1.5z" +
                    "M8.5,11c0.83,0 1.5,-0.67 1.5,-1.5S9.33,8 8.5,8 7,8.67 7,9.5 7.67,11 8.5,11z" +
                    "M12,17.5c2.33,0 4.31,-1.46 5.11,-3.5H6.89c0.8,2.04 2.78,3.5 5.11,3.5z",
            ),
            fill = SolidColor(Color.Black),
        )
    }.build()
}

internal val MessageSendFilledIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MessageSendFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = addPathNodes(
                "M12,1C18.075,1 23,5.925 23,12C23,18.075 18.075,23 12,23C5.925,23 1,18.075 1,12" +
                    "C1,5.925 5.925,1 12,1ZM12.273,6.57C11.999,6.57 11.735,6.684 11.546,6.884" +
                    "L7.88,10.764C7.501,11.165 7.519,11.797 7.92,12.177C8.321,12.556 8.954,12.538 " +
                    "9.333,12.137L11.273,10.083V16.37C11.273,16.922 11.721,17.37 12.273,17.37" +
                    "C12.826,17.37 13.273,16.922 13.273,16.37V10.084L15.213,12.137" +
                    "C15.592,12.538 16.226,12.556 16.627,12.177C17.028,11.797 17.046,11.165 " +
                    "16.667,10.764L13,6.884C12.811,6.684 12.548,6.57 12.273,6.57Z",
            ),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color.Black),
        )
    }.build()
}
