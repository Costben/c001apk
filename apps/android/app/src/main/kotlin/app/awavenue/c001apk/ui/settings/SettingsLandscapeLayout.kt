package app.awavenue.c001apk.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.common.ReturnTopController
import app.awavenue.c001apk.ui.common.TopBarIconButton
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.rememberHapticClick
import app.awavenue.c001apk.ui.layout.LocalActiveDivisionGap
import app.awavenue.c001apk.ui.layout.LocalInDetailPane
import app.awavenue.c001apk.ui.layout.rememberHorizontalSafePadding
import app.awavenue.c001apk.ui.nav.LocalAppBarBounds
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.rememberPageListState
import app.awavenue.c001apk.ui.nav.rememberPageScrollBehavior
import io.github.suqi8.coui.kmp.anim.COUIMoveEase
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListDetailViewDefaults
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.COUISemanticIconTint
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal data class SettingsPaneCategory(
    val key: String,
    val title: String,
    val icon: ImageVector,
    val tint: COUISemanticIconTint,
    val content: @Composable () -> Unit,
)

private data class SettingsDetailTarget(
    val key: String,
    val order: Int,
)

/**
 * 宽屏设置双栏布局（迁移自 BiliCO COUI ListDetailView 独立双顶栏方案）：
 * 左栏具备独立顶栏与毛玻璃背板、弹性滑动选中胶囊；
 * 中间使用 COUI 0.33dp 分割线（半折折叠屏自动避让折痕）；
 * 右栏以方向感知滑入淡出动画直接承载对应设置页（各自保留独立顶栏且自动隐藏返回箭头）。
 */
@Composable
internal fun SettingsLandscapeSplitScreen(
    categories: List<SettingsPaneCategory>,
    outerPadding: PaddingValues,
    showBackButton: Boolean,
    returnTop: ReturnTopController?,
    barSlot: Int?,
    actions: @Composable RowScope.() -> Unit,
) {
    val navigator = LocalNavigator.current
    val defaultKey = categories.firstOrNull { it.key == "appearance" }?.key
        ?: categories.firstOrNull()?.key.orEmpty()
    var selectedKey by rememberSaveable { mutableStateOf(defaultKey) }
    val activeIndex = categories.indexOfFirst { it.key == selectedKey }.let { if (it >= 0) it else 0 }
    val activeCategory = categories.getOrNull(activeIndex)
    val resolvedKey = activeCategory?.key.orEmpty()

    val pageColor = AppBarBlurOverlayDefaults.containerColor()
    val scheme = COUITheme.colorScheme
    val safePadding = rememberHorizontalSafePadding()
    val layoutDirection = LocalLayoutDirection.current
    val leftSafePadding = safePadding.calculateLeftPadding(layoutDirection)
    val rightSafePadding = safePadding.calculateRightPadding(layoutDirection)
    val divisionGap = LocalActiveDivisionGap.current

    val leftBackdrop = rememberGlassBackdrop()
    val scrollBehavior = rememberPageScrollBehavior("settings-landscape-left")
    val listState = rememberPageListState("settings-landscape-left")
    val appBarBounds = LocalAppBarBounds.current

    BindScrollToTop(listState)
    if (returnTop != null) {
        LaunchedEffect(listState, returnTop) {
            returnTop.events.collect {
                if (listState.firstVisibleItemIndex > 20) listState.scrollToItem(20)
                listState.animateScrollToItem(0)
            }
        }
    }

    val target = remember(resolvedKey, activeIndex) {
        SettingsDetailTarget(key = resolvedKey, order = activeIndex)
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(pageColor)) {
        val mainWidth = if (divisionGap != null) {
            divisionGap.first.dp
        } else {
            (maxWidth * 0.36f).coerceIn(ListDetailViewDefaults.MinMainWidth, 388.dp)
        }
        val dividerGapWidth = if (divisionGap != null) {
            (divisionGap.second - divisionGap.first).coerceAtLeast(1f).dp
        } else {
            1.dp
        }

        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(mainWidth).fillMaxHeight()) {
                Scaffold(
                    edgeToEdge = true,
                    containerColor = pageColor,
                    topBar = {
                        CompositionLocalProvider(LocalBackdrop provides leftBackdrop) {
                            SmallTopAppBar(
                                title = "设置",
                                modifier = if (barSlot != null) {
                                    Modifier.onGloballyPositioned {
                                        appBarBounds.report(barSlot, it.positionInRoot().y + it.size.height.toFloat())
                                    }
                                } else {
                                    Modifier
                                },
                                gradientGlass = true,
                                scrollBehavior = scrollBehavior,
                                navigationIcon = if (showBackButton) {
                                    {
                                        TopBarIconButton(onClick = rememberHapticClick { navigator.pop() }) {
                                            Icon(COUIIcons.ChevronBackward, contentDescription = "返回")
                                        }
                                    }
                                } else {
                                    {}
                                },
                                actions = actions,
                            )
                        }
                    },
                ) { innerPadding ->
                    val bottomPadding = maxOf(
                        innerPadding.calculateBottomPadding(),
                        outerPadding.calculateBottomPadding(),
                    )
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .glassSource(leftBackdrop)
                            .overScrollVertical()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = PaddingValues(
                            start = 12.dp + leftSafePadding,
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            end = 12.dp,
                            bottom = bottomPadding + 16.dp,
                        ),
                    ) {
                        item(key = "primary-categories") {
                            SettingsPrimaryCategoryCard(
                                categories = categories,
                                selectedKey = resolvedKey,
                                onSelectKey = { selectedKey = it },
                            )
                        }
                    }
                }
            }

            if (divisionGap != null) {
                Spacer(Modifier.width(dividerGapWidth).fillMaxHeight())
            } else {
                Box(
                    Modifier
                        .width(dividerGapWidth)
                        .fillMaxHeight()
                        .background(scheme.dividerLine),
                )
            }

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(end = rightSafePadding)
                    .background(pageColor),
            ) {
                AnimatedContent(
                    targetState = target,
                    contentKey = { it.key },
                    transitionSpec = {
                        val movingDown = targetState.order >= initialState.order
                        val enterOffset: (Int) -> Int = { height ->
                            val delta = (height * 0.03f).roundToInt().coerceIn(14, 34)
                            if (movingDown) delta else -delta
                        }
                        val exitOffset: (Int) -> Int = { height ->
                            val delta = (height * 0.02f).roundToInt().coerceIn(8, 22)
                            if (movingDown) -delta else delta
                        }
                        (fadeIn(
                            animationSpec = tween(durationMillis = 240, easing = COUIMoveEase),
                        ) + slideInVertically(
                            animationSpec = tween(durationMillis = 300, easing = COUIMoveEase),
                            initialOffsetY = enterOffset,
                        )) togetherWith (fadeOut(
                            animationSpec = tween(durationMillis = 150, easing = COUIMoveEase),
                        ) + slideOutVertically(
                            animationSpec = tween(durationMillis = 200, easing = COUIMoveEase),
                            targetOffsetY = exitOffset,
                        )) using SizeTransform(clip = true)
                    },
                    label = "settings_landscape_detail_switch",
                    modifier = Modifier.fillMaxSize(),
                ) { pane ->
                    val category = categories.firstOrNull { it.key == pane.key }
                    if (category != null) {
                        CompositionLocalProvider(
                            LocalSettingsEmbeddedPane provides true,
                            LocalSettingsEmbeddedBottomPadding provides outerPadding.calculateBottomPadding(),
                            LocalInDetailPane provides true,
                        ) {
                            category.content()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPrimaryCategoryCard(
    categories: List<SettingsPaneCategory>,
    selectedKey: String,
    onSelectKey: (String) -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val rowBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val indicatorTop = remember { Animatable(0f) }
    val indicatorHeight = remember { Animatable(0f) }
    var indicatorReady by remember { mutableStateOf(false) }

    val activeBounds = if (selectedKey.isNotEmpty()) rowBounds[selectedKey] else null
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (indicatorReady && activeBounds != null) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = COUIMoveEase),
        label = "settings_category_indicator_alpha",
    )

    LaunchedEffect(activeBounds) {
        val (targetTop, targetHeight) = activeBounds ?: return@LaunchedEffect
        if (!indicatorReady) {
            indicatorTop.snapTo(targetTop)
            indicatorHeight.snapTo(targetHeight)
            indicatorReady = true
        } else {
            launch {
                indicatorTop.animateTo(
                    targetValue = targetTop,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                )
            }
            launch {
                indicatorHeight.animateTo(
                    targetValue = targetHeight,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                )
            }
        }
    }

    val itemShape = remember {
        SquircleShape(
            cornerRadius = (CardDefaults.GroupCornerRadius - 6.dp).coerceAtLeast(12.dp),
            capsuleCircleBlend = false,
            weight = CardDefaults.GroupWeight,
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(6.dp),
        weight = CardDefaults.GroupWeight,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (indicatorReady && indicatorHeight.value > 0f && indicatorAlpha > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(0, indicatorTop.value.roundToInt()) }
                        .height(with(density) { indicatorHeight.value.toDp() })
                        .graphicsLayer { alpha = indicatorAlpha }
                        .clip(itemShape)
                        .background(scheme.primary.copy(alpha = 0.12f)),
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                categories.forEach { category ->
                    val selected = category.key == selectedKey
                    val interactionSource = remember(category.key) { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (pressed) 0.975f else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "settings_category_press_scale",
                    )
                    val pressOverlayAlpha by animateFloatAsState(
                        targetValue = if (pressed && !selected) 0.05f else 0f,
                        animationSpec = tween(durationMillis = 120),
                        label = "settings_category_press_alpha",
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (selected) scheme.primary else scheme.onSurface,
                        animationSpec = tween(durationMillis = 200, easing = COUIMoveEase),
                        label = "settings_category_text_color",
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                val top = coords.positionInParent().y
                                val height = coords.size.height.toFloat()
                                val existing = rowBounds[category.key]
                                if (existing == null || existing.first != top || existing.second != height) {
                                    rowBounds[category.key] = top to height
                                }
                            }
                            .graphicsLayer {
                                scaleX = pressScale
                                scaleY = pressScale
                            }
                            .clip(itemShape)
                            .background(scheme.onSurface.copy(alpha = pressOverlayAlpha))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelectKey(category.key) },
                            )
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = category.tint.resolve(isDark),
                        )
                        Text(
                            text = category.title,
                            style = COUITheme.textStyles.headline1,
                            fontWeight = FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
