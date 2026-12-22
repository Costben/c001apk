package app.awavenue.c001apk.ui.layout

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.nav.Route
import io.github.suqi8.coui.kmp.blur.LayerBackdrop

const val WideLayoutMinWidthDp = 600
const val MinWideFeedColumns = 1
const val MaxWideFeedColumns = 4
const val DefaultWideFeedColumns = 2

const val MinPinchZoomSensitivity = 20
const val MaxPinchZoomSensitivity = 150
const val DefaultPinchZoomSensitivity = 65

/** 宽屏 / 横屏下信息流与关注页的排版模式；「我的」「通知」「设置」等页在宽屏下始终双栏。 */
enum class WideFeedLayoutMode(val key: String, val label: String) {
    Waterfall("waterfall", "瀑布流"),
    DualPane("dual_pane", "双栏"),
    ;

    val summary: String
        get() = when (this) {
            Waterfall -> "多列瀑布流，详情左右分栏"
            DualPane -> "左侧列表、右侧正文"
        }

    companion object {
        fun fromKey(key: String?): WideFeedLayoutMode =
            entries.firstOrNull { it.key == key } ?: Waterfall
    }
}

/** 宽屏双指缩放切换列数时的步进模式。 */
enum class PinchStepMode(
    val code: Int,
    val label: String,
    val summary: String,
) {
    OneByOne(
        0,
        "单次切换",
        "每次双指缩放最多切换 1 列，松手后再继续切换下一列",
    ),
    Continuous(
        1,
        "连续切换",
        "单次双指缩放不松手即可连续跨越多个列数",
    ),
    ;

    companion object {
        fun fromCode(
            code: Int,
            default: PinchStepMode = OneByOne,
        ): PinchStepMode = entries.firstOrNull { it.code == code } ?: default
    }
}

/** 宽屏双指缩放切换列数时的动效风格（默认 ColorOS 17 相册原生版，其余可在实验室体验）。 */
enum class PinchReflowStyle(
    val code: Int,
    val label: String,
    val summary: String,
) {
    ClassicBounce(
        0,
        "高弹原版（中点适应）",
        "围绕双指中点缩放回弹 + 卡片错峰过冲弹簧，锁定手指标的卡片不跑偏",
    ),
    GentleElastic(
        1,
        "温柔弹性版（中点适应）",
        "围绕双指中点 ±5% 轻柔跟手，全卡同步低过冲温柔落位并锚定当前卡片",
    ),
    MicroSync(
        2,
        "微跟手同步版（中点适应）",
        "围绕双指中点 ±6% 实时微跟手与轻拖动，换列后无回弹同步平滑落位",
    ),
    LinearNoBounce(
        3,
        "零回弹直线版（中点适应）",
        "无外层缩放，临界阻尼直线滑移落位，同时锁定双指中点卡片不跳位置",
    ),
    FocalContinuous(
        4,
        "焦点中心连续重排",
        "以两指中点为绝对中心向四周发散/聚拢，逐卡实时跟随手指连续过渡并锁定焦点",
    ),
    Dokar3Continuous(
        5,
        "逐卡跟手重排",
        "跟随手指进度 0→100% 逐卡位移与等比缩放，松手按捏合速度自动吸附或回弹",
    ),
    AldefyBreath(
        6,
        "呼吸淡入切换",
        "带防抖死区与 15% 张开灵敏度补偿，围绕双指中点 ±10% 呼吸缩放并柔淡入换列",
    ),
    UiKitTransition(
        7,
        "平滑过渡插值",
        "实时插值两套格子坐标与尺寸并减速停稳",
    ),
    ColorOsGallery(
        8,
        "ColorOS 17 相册原生版",
        "双指平滑滤波与中心锚点整块缩放 + COUIEase 交叉过渡，前快后柔停稳无过冲",
    ),
    ;

    val isContinuous: Boolean
        get() = this == FocalContinuous || this == Dokar3Continuous || this == UiKitTransition

    companion object {
        fun fromCode(
            code: Int,
            default: PinchReflowStyle = ColorOsGallery,
        ): PinchReflowStyle = entries.firstOrNull { it.code == code } ?: default
    }
}

enum class AppOrientation {
    Portrait,
    Unspecified,
}

/** 根窗口尺寸、方向与大屏状态，供瀑布流、双栏与折叠屏适配读取。 */
@Immutable
data class ScreenConfig(
    val screenWidth: Dp = 390.dp,
    val screenHeight: Dp = 844.dp,
    val isLandscape: Boolean = false,
    val isWide: Boolean = false,
    val isLargeDisplay: Boolean = false,
) {
    val screenWidthDp: Int get() = screenWidth.value.toInt()
    val screenHeightDp: Int get() = screenHeight.value.toInt()
}

val LocalScreenConfig = staticCompositionLocalOf { ScreenConfig() }

/** 当前页面是否寄宿在双栏布局的右侧分栏内；为 true 时内部不再二次拆栏。 */
val LocalInDetailPane = staticCompositionLocalOf { false }

/** 当前折叠屏半折书本态活跃的竖向折痕左右边界 (leftDp, rightDp)；平铺态与常规设备为 null。 */
val LocalActiveDivisionGap = staticCompositionLocalOf<Pair<Float, Float>?> { null }

/** 根据宽屏布局与折叠屏模式解析默认屏幕方向。 */
fun resolveAppOrientation(
    allowLandscape: Boolean,
    foldableMode: Boolean,
    isLargeDisplay: Boolean,
): AppOrientation = when {
    !allowLandscape -> AppOrientation.Portrait
    foldableMode && !isLargeDisplay -> AppOrientation.Portrait
    else -> AppOrientation.Unspecified
}

/** 根据窗口宽度、宽屏布局开关与折叠屏模式判断是否启用宽屏排版。 */
fun resolveEffectiveWide(
    windowWidthDp: Float,
    allowLandscape: Boolean,
    foldableMode: Boolean,
    isLargeDisplay: Boolean,
): Boolean {
    if (!allowLandscape) return false
    if (foldableMode && !isLargeDisplay) return false
    return windowWidthDp >= WideLayoutMinWidthDp
}

/** 夹紧宽屏瀑布流列数到有效范围（1~4 列）。 */
fun resolveWaterfallColumns(configuredColumns: Int): Int =
    configuredColumns.coerceIn(MinWideFeedColumns, MaxWideFeedColumns)

/** 根据宽度自适应推荐列数（未显式指定时使用）。 */
fun adaptiveGridColumns(
    screenConfig: ScreenConfig,
    portraitColumns: Int = 1,
    minCardWidthDp: Int = 280,
    maxColumns: Int = MaxWideFeedColumns,
): Int {
    if (!screenConfig.isWide) return portraitColumns.coerceIn(MinWideFeedColumns, maxColumns)
    val computed = (screenConfig.screenWidthDp / minCardWidthDp.coerceAtLeast(1))
    return computed.coerceIn(MinWideFeedColumns, maxColumns)
}

/** 解析当前宽屏/折叠屏状态下实际生效的列数。 */
fun resolveEffectiveFeedColumns(
    screenConfig: ScreenConfig,
    foldableMode: Boolean,
    landscapeColumns: Int,
    foldableColumns: Int,
): Int {
    if (!screenConfig.isWide) return 1
    return if (foldableMode && screenConfig.isLargeDisplay) {
        resolveWaterfallColumns(foldableColumns)
    } else {
        resolveWaterfallColumns(landscapeColumns)
    }
}

/** 当前列表是否启用瀑布流多列排版（仅宽屏、瀑布流模式、且未寄宿于右侧分栏内时生效）。 */
fun shouldUseWaterfallFeed(
    isWide: Boolean,
    mode: WideFeedLayoutMode,
    inDetailPane: Boolean = false,
): Boolean = isWide && !inDetailPane && mode == WideFeedLayoutMode.Waterfall

/**
 * 根容器是否启用左右双栏。
 *
 * 宽屏布局模式只作用于信息流主页（首页 / 关注）；
 * 「我的」「通知」「收藏」「历史」「草稿」「下载」「更新」等页在宽屏下始终支持双栏，
 * 「设置」页在宽屏下由自身独立双顶栏双栏渲染。
 */
fun resolveDualPane(
    isWide: Boolean,
    mode: WideFeedLayoutMode,
    isFeedTab: Boolean,
    isSelfSplitTab: Boolean = false,
): Boolean = isWide && !isSelfSplitTab && (!isFeedTab || mode == WideFeedLayoutMode.DualPane)

/** 详情页是否拆分为左正文、右评论区的宽屏分栏。 */
fun shouldSplitDetailScreen(
    isWide: Boolean,
    inDetailPane: Boolean,
    mode: WideFeedLayoutMode,
): Boolean = isWide && !inDetailPane && mode == WideFeedLayoutMode.Waterfall

/** 双栏模式下主壳底部导航栏的水平放置位置。 */
enum class DualPaneBottomBarPlacement {
    WindowCenter,
    LeftPaneCenter,
}

/**
 * 双栏模式下左侧栏能完整容纳带双侧附件悬浮底栏（3 个主标签 + 双侧 56dp 附件球及间距）的最小宽度。
 * 固定开销为外边距 16×2 + 双侧附件 (56+12)×2 + 胶囊内边距 12×2 + 项间距 8×2 = 208dp，
 * 320dp 可为每个主标签保留约 37dp 宽度，避免竖屏平板或较窄宽屏上标签与图标严重挤压。
 */
const val MinDualPaneBottomBarLeftPaneWidthDp = 320f

fun shouldAutoCenterNarrowDualPaneBottomBar(leftPaneWidthDp: Float): Boolean =
    leftPaneWidthDp < MinDualPaneBottomBarLeftPaneWidthDp

/** 右侧分栏中的页面是否自带底部栏、输入框或底栏预览，决定主壳底栏是否退回左侧栏居中。 */
fun Route.hasOwnBottomBarInDetailPane(): Boolean = when (this) {
    is Route.Chat,
    is Route.Reply2Reply,
    Route.SettingsBottomBar,
    -> true
    else -> false
}

/**
 * 解析双栏模式下主壳悬浮底栏的水平位置：
 * - 非双栏或右侧无页面时，始终全窗居中；
 * - 默认（[alwaysCentered] = false）且左栏 ≥ [MinDualPaneBottomBarLeftPaneWidthDp] 时，留在左栏居中；
 * - 左栏 < [MinDualPaneBottomBarLeftPaneWidthDp] 或 [alwaysCentered] = true 时，
 *   右侧无自有底栏则全窗居中，右侧有自有底栏则退回左栏避让。
 */
fun resolveDualPaneBottomBarPlacement(
    dualPaneLayout: Boolean,
    topRightPaneRoute: Route?,
    alwaysCentered: Boolean = false,
    leftPaneWidthDp: Float = Float.POSITIVE_INFINITY,
): DualPaneBottomBarPlacement {
    if (!dualPaneLayout || topRightPaneRoute == null) return DualPaneBottomBarPlacement.WindowCenter
    if (!alwaysCentered && !shouldAutoCenterNarrowDualPaneBottomBar(leftPaneWidthDp)) {
        return DualPaneBottomBarPlacement.LeftPaneCenter
    }
    return if (topRightPaneRoute.hasOwnBottomBarInDetailPane()) {
        DualPaneBottomBarPlacement.LeftPaneCenter
    } else {
        DualPaneBottomBarPlacement.WindowCenter
    }
}

/** 双栏模式下将左侧主壳悬浮底栏提升到全窗层渲染的宿主。 */
@Stable
class DualPaneBottomBarHost {
    var content by mutableStateOf<(@Composable () -> Unit)?>(null)
    var leftPaneBackdrop by mutableStateOf<LayerBackdrop?>(null)
    var barHeightPx by mutableIntStateOf(0)
}

val LocalDualPaneBottomBarHost = staticCompositionLocalOf<DualPaneBottomBarHost?> { null }

/** 双栏底栏全窗居中时为右侧无自有底栏的页面补充的底部滚动留白。 */
val LocalDualPaneBottomBarClearance = staticCompositionLocalOf { 0.dp }

/** 宽屏双栏模式下仍须全屏覆盖展示的路由。 */
fun Route.isFullscreenOnlyRoute(): Boolean = when (this) {
    Route.Main,
    Route.Login,
    Route.TemplateImport,
    is Route.ImageView,
    is Route.Web,
    is Route.Copy,
    -> true
    else -> false
}

/** 横屏/宽屏左右安全区（刘海/挖孔与侧边导航手势条）的水平内边距。 */
@Composable
fun rememberHorizontalSafePadding(): PaddingValues {
    val direction = LocalLayoutDirection.current
    val insets = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .union(WindowInsets.statusBars)
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()
    return if (direction == LayoutDirection.Rtl) {
        PaddingValues(
            start = insets.calculateRightPadding(direction),
            end = insets.calculateLeftPadding(direction),
        )
    } else {
        PaddingValues(
            start = insets.calculateLeftPadding(direction),
            end = insets.calculateRightPadding(direction),
        )
    }
}

/** 宽屏单列居中留白，同时保留左右安全区。 */
@Composable
fun rememberSingleColumnHorizontalPadding(
    basePadding: Dp = 12.dp,
    maxContentWidth: Dp = 720.dp,
): PaddingValues {
    val safe = rememberHorizontalSafePadding()
    val direction = LocalLayoutDirection.current
    val config = LocalScreenConfig.current
    val extra = if (config.isWide && config.screenWidth > maxContentWidth) {
        (config.screenWidth - maxContentWidth) / 2f
    } else {
        0.dp
    }
    return PaddingValues(
        start = maxOf(basePadding + safe.calculateLeftPadding(direction), extra),
        end = maxOf(basePadding + safe.calculateRightPadding(direction), extra),
    )
}

/** 根据列数与折痕间距解析瀑布流水平间距。 */
fun resolveGridHorizontalSpacing(
    columns: Int,
    divisionGap: Pair<Float, Float>?,
): Dp = when {
    divisionGap != null && columns == 2 -> (divisionGap.second - divisionGap.first).coerceAtLeast(10f).dp
    columns >= 4 -> 6.dp
    columns >= 3 -> 8.dp
    else -> 10.dp
}
