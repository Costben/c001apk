package app.awavenue.c001apk.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import app.awavenue.c001apk.data.stores.StoreSource
import app.awavenue.c001apk.ui.home.HomeTab
import app.awavenue.c001apk.ui.layout.DefaultPinchZoomSensitivity
import app.awavenue.c001apk.ui.layout.DefaultWideFeedColumns
import app.awavenue.c001apk.ui.layout.MaxPinchZoomSensitivity
import app.awavenue.c001apk.ui.layout.MaxWideFeedColumns
import app.awavenue.c001apk.ui.layout.MinPinchZoomSensitivity
import app.awavenue.c001apk.ui.layout.MinWideFeedColumns
import app.awavenue.c001apk.ui.layout.PinchReflowStyle
import app.awavenue.c001apk.ui.layout.PinchStepMode
import app.awavenue.c001apk.ui.layout.WideFeedLayoutMode
import app.awavenue.c001apk.ui.main.DEFAULT_BOTTOM_BAR_ITEM_NAMES
import app.awavenue.c001apk.ui.main.BottomBarEntry
import app.awavenue.c001apk.ui.main.normalizeBottomBarItems
import app.awavenue.c001apk.ui.main.parseBottomBarItems
import app.awavenue.c001apk.ui.main.resolveBottomBarEntries

enum class DarkMode(val label: String) { System("跟随系统"), Off("始终关闭"), On("始终开启") }

/** How many rows the 浏览历史 card on 我的 shows: a short preview, or the whole list. */
enum class HistoryCardMode(val label: String) { Compact("缩略展开"), Full("完整展开") }

/** 看图页默认加载画质：默认（适配屏幕尺寸） / 原图。 */
enum class ImageBrowseQuality(val key: String, val label: String) {
    Default("default", "默认"),
    Original("original", "原图"),
    ;

    companion object {
        fun fromKey(key: String?): ImageBrowseQuality =
            entries.firstOrNull { it.key == key } ?: Default
    }
}

/**
 * 返回上一级时露出的页面怎么处理。
 * - [Coui]：与 ColorOS 系统一致：整页横滑返回压黑遮罩，卡片缩回模糊 + 冷灰蓝遮罩 + 轻微缩小。
 * - [DimOnly]：所有返回只压一层黑遮罩，不模糊、不缩放。
 * - [None]：上一级保持原样。
 */
enum class BackRevealEffect(val key: String, val label: String) {
    Coui("coui", "COUI 风格"),
    DimOnly("dim", "仅压暗"),
    None("none", "无"),
    ;

    companion object {
        fun fromKey(key: String?): BackRevealEffect = entries.firstOrNull { it.key == key } ?: Coui
    }
}

/**
 * Persistent settings and the API device profile. Values are Compose state so screens
 * recompose when a setting changes; writes go straight to SharedPreferences.
 *
 * The keys mirror the Flutter client's `SettingsBoxKey`, minus the ones whose UI is commented
 * out upstream (image quality, image dimension, square corners).
 */
class AppSettings(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var darkMode by mutableStateOf(DarkMode.entries.getOrElse(prefs.getInt(KEY_DARK_MODE, 0)) { DarkMode.System })
        private set

    /** Dynamic colour (Material You). When off, [seedColor] picks the palette. */
    var dynamicColor by mutableStateOf(prefs.getBoolean(KEY_DYNAMIC_COLOR, true))
        private set

    var seedColor by mutableIntStateOf(prefs.getInt(KEY_SEED_COLOR, 0))
        private set

    /** Whether to derive a full Monet tonal palette instead of applying the chosen color to accents only. */
    var monetColoring by mutableStateOf(prefs.getBoolean(KEY_MONET_COLORING, false))
        private set

    var fontScale by mutableFloatStateOf(prefs.getFloat(KEY_FONT_SCALE, 1f))
        private set

    /**
     * The startup home tab by name, so adding or dropping a tab never lands on the wrong one.
     * Updated from the tab editor ("首页选择"), not on routine tab swipes.
     */
    var homeTab by mutableStateOf(readHomeTab())
        private set

    /**
     * Ordered list of [HomeTab.name] values. Unknown names are dropped and any newly added
     * [HomeTab] entries not yet saved are appended in declaration order.
     */
    var homeTabOrder by mutableStateOf(readHomeTabOrder())
        private set

    /**
     * Hidden home tabs.
     */
    var hiddenHomeTabs by mutableStateOf(readHiddenHomeTabs())
        private set

    /**
     * Ordered list of enabled [BottomBarEntry.name] items on the floating bottom bar.
     */
    var bottomBarItems by mutableStateOf(readBottomBarItems())
        private set

    /**
     * What the 关注 page shows: 0 all / 1 user / 2 topic / 3 product / 4 app / 5 the local list. An
     * explicit category from the old 关注内容 setting carries over; when unset it defaults to 全部关注.
     */
    var followSelection by mutableIntStateOf(readFollowSelection())
        private set

    var openInBrowser by mutableStateOf(prefs.getBoolean(KEY_OPEN_IN_BROWSER, false))
        private set

    /** Whether back follows the finger and reveals the page underneath. Off keeps a plain pop. */
    var predictiveBack by mutableStateOf(prefs.getBoolean(KEY_PREDICTIVE_BACK, true))
        private set

    /** Whether card-origin predictive back follows finger XY and flings along the release direction. */
    var predictiveBackCardFling by mutableStateOf(prefs.getBoolean(KEY_PREDICTIVE_BACK_CARD_FLING, false))
        private set

    /** Whether image-viewer predictive back follows finger XY and flings along the release direction. */
    var predictiveBackImageFling by mutableStateOf(prefs.getBoolean(KEY_PREDICTIVE_BACK_IMAGE_FLING, false))
        private set

    /** 返回上一级时露出页面的遮罩 / 模糊风格。 */
    var backRevealEffect by mutableStateOf(BackRevealEffect.fromKey(prefs.getString(KEY_BACK_REVEAL_EFFECT, null)))
        private set

    var recordHistory by mutableStateOf(prefs.getBoolean(KEY_RECORD_HISTORY, true))
        private set

    var historyCardMode by mutableStateOf(
        HistoryCardMode.entries.getOrElse(prefs.getInt(KEY_HISTORY_CARD_MODE, 0)) { HistoryCardMode.Compact },
    )
        private set

    var showEmoji by mutableStateOf(prefs.getBoolean(KEY_SHOW_EMOJI, true))
        private set

    /** 看图页默认加载画质：默认（适配屏幕尺寸） / 原图。 */
    var imageBrowseQuality by mutableStateOf(
        ImageBrowseQuality.fromKey(prefs.getString(KEY_IMAGE_BROWSE_QUALITY, null)),
    )
        private set

    /** 实况图滑动自动播放：开启后进入或滑动到实况图时自动播放一次，结束后仅支持长按重播。默认开。 */
    var livePhotoAutoPlay by mutableStateOf(prefs.getBoolean(KEY_LIVE_PHOTO_AUTO_PLAY, true))
        private set

    /** 实况图声音播放：开启后播放实况图附带的视频声音，关闭时静音播放。默认开。 */
    var livePhotoSound by mutableStateOf(prefs.getBoolean(KEY_LIVE_PHOTO_SOUND, true))
        private set

    /** 图片 HDR 高动态范围显示：开启后在支持的屏幕上以 HDR 渲染 Ultra HDR / Gainmap 图片。默认开。 */
    var hdrImageDisplay by mutableStateOf(prefs.getBoolean(KEY_HDR_IMAGE_DISPLAY, true))
        private set

    /**
     * The header cards of the 动态 stream. Hiding one only drops it while drawing; the fetched page
     * keeps it, so turning it back on needs no refresh.
     */
    var showHomeCarousel by mutableStateOf(prefs.getBoolean(KEY_SHOW_HOME_CAROUSEL, true))
        private set

    var showHomeChannels by mutableStateOf(prefs.getBoolean(KEY_SHOW_HOME_CHANNELS, true))
        private set

    var showHomeTopics by mutableStateOf(prefs.getBoolean(KEY_SHOW_HOME_TOPICS, true))
        private set

    var singleRowHomeTopBar by mutableStateOf(prefs.getBoolean(KEY_SINGLE_ROW_HOME_TOP_BAR, false))
        private set

    /** 宽屏布局总开关：开启后允许横屏与宽屏排版（双栏 / 瀑布流）。 */
    var allowLandscape by mutableStateOf(prefs.getBoolean(KEY_ALLOW_LANDSCAPE, true))
        private set

    /** 折叠屏模式：开启后外屏保持竖屏并禁用宽屏排版；展开后恢复横屏与独立折叠屏列数。 */
    var foldableMode by mutableStateOf(prefs.getBoolean(KEY_FOLDABLE_MODE, false))
        private set

    /** 宽屏下首页与关注页的布局模式（瀑布流 / 双栏）。 */
    var wideFeedLayoutMode by mutableStateOf(
        WideFeedLayoutMode.fromKey(prefs.getString(KEY_WIDE_FEED_LAYOUT_MODE, null)),
    )
        private set

    /** 宽屏双栏模式下底部导航栏是否始终全窗居中（右侧分栏自带底栏/输入栏的页面仍自动避让回左栏）。 */
    var wideBottomBarAlwaysCentered by mutableStateOf(prefs.getBoolean(KEY_WIDE_BOTTOM_BAR_ALWAYS_CENTERED, false))
        private set

    /** 宽屏瀑布流信息流列数（1~4）。 */
    var landscapeFeedColumns by mutableIntStateOf(
        prefs.getInt(KEY_LANDSCAPE_FEED_COLUMNS, DefaultWideFeedColumns)
            .coerceIn(MinWideFeedColumns, MaxWideFeedColumns),
    )
        private set

    /** 宽屏瀑布流关注页列数（1~4）。 */
    var landscapeFollowColumns by mutableIntStateOf(
        prefs.getInt(KEY_LANDSCAPE_FOLLOW_COLUMNS, DefaultWideFeedColumns)
            .coerceIn(MinWideFeedColumns, MaxWideFeedColumns),
    )
        private set

    /** 折叠屏展开态信息流列数（1~4）。 */
    var foldableFeedColumns by mutableIntStateOf(
        prefs.getInt(KEY_FOLDABLE_FEED_COLUMNS, DefaultWideFeedColumns)
            .coerceIn(MinWideFeedColumns, MaxWideFeedColumns),
    )
        private set

    /** 折叠屏展开态关注页列数（1~4）。 */
    var foldableFollowColumns by mutableIntStateOf(
        prefs.getInt(KEY_FOLDABLE_FOLLOW_COLUMNS, DefaultWideFeedColumns)
            .coerceIn(MinWideFeedColumns, MaxWideFeedColumns),
    )
        private set

    /** 宽屏瀑布流双指缩放切换列数总开关。 */
    var pinchZoomEnabled by mutableStateOf(prefs.getBoolean(KEY_PINCH_ZOOM_ENABLED, true))
        private set

    /** 双指缩放切列时是否保留卡片位移动画。 */
    var pinchCardReflowEnabled by mutableStateOf(prefs.getBoolean(KEY_PINCH_CARD_REFLOW_ENABLED, true))
        private set

    /** 双指缩放切列步进模式：单次切换 / 连续切换。 */
    var pinchStepMode by mutableStateOf(
        PinchStepMode.fromCode(prefs.getInt(KEY_PINCH_STEP_MODE, PinchStepMode.OneByOne.code)),
    )
        private set

    /** 双指缩放灵敏度（20~150%）。 */
    var pinchZoomSensitivity by mutableIntStateOf(
        prefs.getInt(KEY_PINCH_ZOOM_SENSITIVITY, DefaultPinchZoomSensitivity)
            .coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity),
    )
        private set

    /** 双指缩放动效风格（默认 ColorOS 17 相册原生版，可在实验室切换）。 */
    var pinchReflowStyle by mutableStateOf(
        PinchReflowStyle.fromCode(prefs.getInt(KEY_PINCH_REFLOW_STYLE, PinchReflowStyle.ColorOsGallery.code)),
    )
        private set

    var hapticFeedback by mutableStateOf(prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true))
        private set

    var customHaptics by mutableStateOf(prefs.getBoolean(KEY_CUSTOM_HAPTICS, false))
        private set

    var reverseHapticEffects by mutableStateOf(prefs.getBoolean(KEY_REVERSE_HAPTIC_EFFECTS, false))
        private set

    var hapticStrength by mutableStateOf(HapticStrength.fromName(prefs.getString(KEY_HAPTIC_STRENGTH, null)))
        private set

    /** Installed-app updates on the 应用 tab, not this client's own. */
    var checkUpdate by mutableStateOf(prefs.getBoolean(KEY_CHECK_UPDATE, true))
        private set

    /** Whether to draw an accent badge dot on the bottom-right update ball when app updates exist. */
    var appUpdateBadge by mutableStateOf(prefs.getBoolean(KEY_APP_UPDATE_BADGE, true))
        private set

    /** Whether the update ball badge shows the numeric update count instead of a plain dot. */
    var appUpdateBadgeCount by mutableStateOf(prefs.getBoolean(KEY_APP_UPDATE_BADGE_COUNT, false))
        private set

    /** Whether installed-app update checks query Coolapk. */
    var coolapkUpdateSource by mutableStateOf(prefs.getBoolean(KEY_COOLAPK_UPDATE_SOURCE, true))
        private set

    /** Enabled anonymous third-party store IDs for installed-app updates. */
    var enabledStoreSources by mutableStateOf(readEnabledStoreSources())
        private set

    /** This client's own release check, once per cold start. */
    var autoCheckAppUpdate by mutableStateOf(prefs.getBoolean(KEY_AUTO_CHECK_APP_UPDATE, true))
        private set

    /** Whether update checks may offer pre-release builds. Stable only by default. */
    var acceptPrereleaseUpdates by mutableStateOf(prefs.getBoolean(KEY_ACCEPT_PRERELEASE_UPDATES, false))
        private set

    /** Whether to download APK and trigger installation in-app instead of opening browser. */
    var inAppUpdate by mutableStateOf(prefs.getBoolean(KEY_IN_APP_UPDATE, true))
        private set

    var preferredInstallerPackage by mutableStateOf(
        prefs.getString(KEY_PREFERRED_INSTALLER_PACKAGE, "").orEmpty(),
    )
        private set

    var shizukuInstall by mutableStateOf(prefs.getBoolean(KEY_SHIZUKU_INSTALL, false))
        private set

    /**
     * Whether a downloaded APK whose signing certificate differs from the installed app skips the
     * signature check, keeps the file, and goes straight to the installer.
     */
    var ignoreSignatureVerification by mutableStateOf(
        prefs.getBoolean(KEY_IGNORE_SIGNATURE_VERIFICATION, false),
    )
        private set

    var showMineDrafts by mutableStateOf(prefs.getBoolean(KEY_SHOW_MINE_DRAFTS, true))
        private set

    var showMineFollow by mutableStateOf(prefs.getBoolean(KEY_SHOW_MINE_FOLLOW, true))
        private set

    var skippedAppUpdateVersion by mutableStateOf(prefs.getString(KEY_SKIPPED_APP_UPDATE, "").orEmpty())
        private set

    var szlmId by mutableStateOf(prefs.getString(KEY_SZLM_ID, "").orEmpty())
        private set

    /** Whether the first-launch guide has been seen and dismissed. */
    var onboardingDone by mutableStateOf(prefs.getBoolean(KEY_ONBOARDING_DONE, false))
        private set

    /** Whether credential-including full config backup/restore has been unlocked in Settings. */
    var fullBackupUnlocked by mutableStateOf(prefs.getBoolean(KEY_FULL_BACKUP_UNLOCKED, false))
        private set

    val installTime: String
    var deviceParams by mutableStateOf(
        readDeviceParams()?.takeIf { it.versionCode == Protocol.VERSION_CODE }
            ?: DeviceParams.generate(szlmId).also(::writeDeviceParams),
    )
        private set

    init {
        val storedInstallTime = prefs.getString(KEY_INSTALL_TIME, null)
        installTime = storedInstallTime ?: System.currentTimeMillis().toString()
        if (storedInstallTime == null) prefs.edit { putString(KEY_INSTALL_TIME, installTime) }
    }

    fun updateDarkMode(value: DarkMode) = put { putInt(KEY_DARK_MODE, value.ordinal) }.also { darkMode = value }

    fun updateDynamicColor(value: Boolean) = put { putBoolean(KEY_DYNAMIC_COLOR, value) }.also { dynamicColor = value }

    fun updateSeedColor(value: Int) = put { putInt(KEY_SEED_COLOR, value) }.also { seedColor = value }

    fun updateMonetColoring(value: Boolean) = put { putBoolean(KEY_MONET_COLORING, value) }.also { monetColoring = value }

    fun updateFontScale(value: Float) = put { putFloat(KEY_FONT_SCALE, value) }.also { fontScale = value }

    fun updateHomeTab(value: String) {
        val normalized = value.takeIf { it in HOME_TAB_NAMES } ?: HomeTab.Feed.name
        put { putString(KEY_HOME_TAB_NAME, normalized) }
        homeTab = normalized
    }

    /** Persists [value] in order, dropping unknown names and appending any missing [HomeTab]s. */
    fun updateHomeTabOrder(value: List<String>) {
        val normalized = normalizeHomeTabOrder(value)
        put { putString(KEY_HOME_TAB_ORDER, normalized.joinToString(",")) }
        homeTabOrder = normalized
    }

    /** All [HomeTab]s in the user's persisted order. */
    fun allOrderedHomeTabs(): List<HomeTab> = orderedAllHomeTabs(homeTabOrder)

    /** Visible [HomeTab]s in the user's persisted order; falls back to all ordered tabs if all hidden. */
    fun orderedHomeTabs(): List<HomeTab> = orderedVisibleHomeTabs(homeTabOrder, hiddenHomeTabs)

    /** Stores [value] by name, dropping anything that is not a current [HomeTab]. */
    fun updateHiddenHomeTabs(value: Set<String>) {
        val normalized = value.filterTo(mutableSetOf()) { it in HOME_TAB_NAMES }
        put { putString(KEY_HIDDEN_HOME_TABS, normalized.joinToString(",")) }
        hiddenHomeTabs = normalized
    }

    fun updateBottomBarItems(value: List<String>) {
        val normalized = normalizeBottomBarItems(value)
        put { putString(KEY_BOTTOM_BAR_ITEMS, normalized.joinToString(",")) }
        bottomBarItems = normalized
    }

    fun resetBottomBarItems() = updateBottomBarItems(DEFAULT_BOTTOM_BAR_ITEM_NAMES)

    fun resolvedBottomBarEntries(): List<BottomBarEntry> = resolveBottomBarEntries(bottomBarItems)

    fun updateFollowSelection(value: Int) = put { putInt(KEY_FOLLOW_SELECTION, value) }.also { followSelection = value }

    fun updateOpenInBrowser(value: Boolean) = put { putBoolean(KEY_OPEN_IN_BROWSER, value) }.also { openInBrowser = value }

    fun updatePredictiveBack(value: Boolean) =
        put { putBoolean(KEY_PREDICTIVE_BACK, value) }.also { predictiveBack = value }

    fun updatePredictiveBackCardFling(value: Boolean) =
        put { putBoolean(KEY_PREDICTIVE_BACK_CARD_FLING, value) }.also { predictiveBackCardFling = value }

    fun updatePredictiveBackImageFling(value: Boolean) =
        put { putBoolean(KEY_PREDICTIVE_BACK_IMAGE_FLING, value) }.also { predictiveBackImageFling = value }

    fun updateBackRevealEffect(value: BackRevealEffect) =
        put { putString(KEY_BACK_REVEAL_EFFECT, value.key) }.also { backRevealEffect = value }

    fun updateRecordHistory(value: Boolean) = put { putBoolean(KEY_RECORD_HISTORY, value) }.also { recordHistory = value }

    fun updateHistoryCardMode(value: HistoryCardMode) =
        put { putInt(KEY_HISTORY_CARD_MODE, value.ordinal) }.also { historyCardMode = value }

    fun updateShowEmoji(value: Boolean) = put { putBoolean(KEY_SHOW_EMOJI, value) }.also { showEmoji = value }

    fun updateImageBrowseQuality(value: ImageBrowseQuality) =
        put { putString(KEY_IMAGE_BROWSE_QUALITY, value.key) }.also { imageBrowseQuality = value }

    fun updateLivePhotoAutoPlay(value: Boolean) =
        put { putBoolean(KEY_LIVE_PHOTO_AUTO_PLAY, value) }.also { livePhotoAutoPlay = value }

    fun updateLivePhotoSound(value: Boolean) =
        put { putBoolean(KEY_LIVE_PHOTO_SOUND, value) }.also { livePhotoSound = value }

    fun updateHdrImageDisplay(value: Boolean) =
        put { putBoolean(KEY_HDR_IMAGE_DISPLAY, value) }.also { hdrImageDisplay = value }

    fun updateShowHomeCarousel(value: Boolean) =
        put { putBoolean(KEY_SHOW_HOME_CAROUSEL, value) }.also { showHomeCarousel = value }

    fun updateShowHomeChannels(value: Boolean) =
        put { putBoolean(KEY_SHOW_HOME_CHANNELS, value) }.also { showHomeChannels = value }

    fun updateShowHomeTopics(value: Boolean) =
        put { putBoolean(KEY_SHOW_HOME_TOPICS, value) }.also { showHomeTopics = value }

    fun updateSingleRowHomeTopBar(value: Boolean) =
        put { putBoolean(KEY_SINGLE_ROW_HOME_TOP_BAR, value) }.also { singleRowHomeTopBar = value }

    fun updateAllowLandscape(value: Boolean) =
        put { putBoolean(KEY_ALLOW_LANDSCAPE, value) }.also { allowLandscape = value }

    fun updateFoldableMode(value: Boolean) =
        put { putBoolean(KEY_FOLDABLE_MODE, value) }.also { foldableMode = value }

    fun updateWideFeedLayoutMode(value: WideFeedLayoutMode) =
        put { putString(KEY_WIDE_FEED_LAYOUT_MODE, value.key) }.also { wideFeedLayoutMode = value }

    fun updateWideBottomBarAlwaysCentered(value: Boolean) =
        put { putBoolean(KEY_WIDE_BOTTOM_BAR_ALWAYS_CENTERED, value) }.also { wideBottomBarAlwaysCentered = value }

    fun updateLandscapeFeedColumns(value: Int) {
        val resolved = value.coerceIn(MinWideFeedColumns, MaxWideFeedColumns)
        put { putInt(KEY_LANDSCAPE_FEED_COLUMNS, resolved) }
        landscapeFeedColumns = resolved
    }

    fun updateLandscapeFollowColumns(value: Int) {
        val resolved = value.coerceIn(MinWideFeedColumns, MaxWideFeedColumns)
        put { putInt(KEY_LANDSCAPE_FOLLOW_COLUMNS, resolved) }
        landscapeFollowColumns = resolved
    }

    fun updateFoldableFeedColumns(value: Int) {
        val resolved = value.coerceIn(MinWideFeedColumns, MaxWideFeedColumns)
        put { putInt(KEY_FOLDABLE_FEED_COLUMNS, resolved) }
        foldableFeedColumns = resolved
    }

    fun updateFoldableFollowColumns(value: Int) {
        val resolved = value.coerceIn(MinWideFeedColumns, MaxWideFeedColumns)
        put { putInt(KEY_FOLDABLE_FOLLOW_COLUMNS, resolved) }
        foldableFollowColumns = resolved
    }

    fun updatePinchZoomEnabled(value: Boolean) =
        put { putBoolean(KEY_PINCH_ZOOM_ENABLED, value) }.also { pinchZoomEnabled = value }

    fun updatePinchCardReflowEnabled(value: Boolean) =
        put { putBoolean(KEY_PINCH_CARD_REFLOW_ENABLED, value) }.also { pinchCardReflowEnabled = value }

    fun updatePinchStepMode(value: PinchStepMode) =
        put { putInt(KEY_PINCH_STEP_MODE, value.code) }.also { pinchStepMode = value }

    fun updatePinchZoomSensitivity(value: Int) {
        val resolved = value.coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity)
        put { putInt(KEY_PINCH_ZOOM_SENSITIVITY, resolved) }
        pinchZoomSensitivity = resolved
    }

    fun updatePinchReflowStyle(value: PinchReflowStyle) =
        put { putInt(KEY_PINCH_REFLOW_STYLE, value.code) }.also { pinchReflowStyle = value }

    fun updateHapticFeedback(value: Boolean) =
        put { putBoolean(KEY_HAPTIC_FEEDBACK, value) }.also { hapticFeedback = value }

    fun updateCustomHaptics(value: Boolean) =
        put { putBoolean(KEY_CUSTOM_HAPTICS, value) }.also { customHaptics = value }

    fun updateReverseHapticEffects(value: Boolean) =
        put { putBoolean(KEY_REVERSE_HAPTIC_EFFECTS, value) }.also { reverseHapticEffects = value }

    fun updateHapticStrength(value: HapticStrength) =
        put { putString(KEY_HAPTIC_STRENGTH, value.name) }.also { hapticStrength = value }

    fun updateCheckUpdate(value: Boolean) = put { putBoolean(KEY_CHECK_UPDATE, value) }.also { checkUpdate = value }

    fun updateAppUpdateBadge(value: Boolean) =
        put { putBoolean(KEY_APP_UPDATE_BADGE, value) }.also { appUpdateBadge = value }

    fun updateAppUpdateBadgeCount(value: Boolean) =
        put { putBoolean(KEY_APP_UPDATE_BADGE_COUNT, value) }.also { appUpdateBadgeCount = value }

    fun updateCoolapkUpdateSource(value: Boolean) =
        put { putBoolean(KEY_COOLAPK_UPDATE_SOURCE, value) }.also { coolapkUpdateSource = value }

    fun updateEnabledStoreSources(value: Set<String>) {
        val normalized = value.filterTo(linkedSetOf()) { StoreSource.fromId(it) != null }
        put { putString(KEY_ENABLED_STORE_SOURCES, normalized.joinToString(",")) }
        enabledStoreSources = normalized
    }

    fun setStoreSourceEnabled(source: StoreSource, enabled: Boolean) {
        val next = enabledStoreSources.toMutableSet()
        if (enabled) next += source.id else next -= source.id
        updateEnabledStoreSources(next)
    }

    fun updateAutoCheckAppUpdate(value: Boolean) =
        put { putBoolean(KEY_AUTO_CHECK_APP_UPDATE, value) }.also { autoCheckAppUpdate = value }

    fun updateAcceptPrereleaseUpdates(value: Boolean) =
        put { putBoolean(KEY_ACCEPT_PRERELEASE_UPDATES, value) }.also { acceptPrereleaseUpdates = value }

    fun updateInAppUpdate(value: Boolean) =
        put { putBoolean(KEY_IN_APP_UPDATE, value) }.also { inAppUpdate = value }

    fun updatePreferredInstallerPackage(value: String) =
        put { putString(KEY_PREFERRED_INSTALLER_PACKAGE, value) }.also { preferredInstallerPackage = value }

    fun updateShizukuInstall(value: Boolean) =
        put { putBoolean(KEY_SHIZUKU_INSTALL, value) }.also { shizukuInstall = value }

    fun updateIgnoreSignatureVerification(value: Boolean) =
        put { putBoolean(KEY_IGNORE_SIGNATURE_VERIFICATION, value) }.also {
            ignoreSignatureVerification = value
        }

    fun updateShowMineDrafts(value: Boolean) =
        put { putBoolean(KEY_SHOW_MINE_DRAFTS, value) }.also { showMineDrafts = value }

    fun updateShowMineFollow(value: Boolean) =
        put { putBoolean(KEY_SHOW_MINE_FOLLOW, value) }.also { showMineFollow = value }

    fun skipAppUpdate(version: String) =
        put { putString(KEY_SKIPPED_APP_UPDATE, version) }.also { skippedAppUpdateVersion = version }

    fun updateSzlmId(value: String) {
        szlmId = value
        prefs.edit { putString(KEY_SZLM_ID, value) }
        deviceParams = deviceParams.reissueXAppDevice(value).also(::writeDeviceParams)
    }

    fun completeOnboarding() {
        if (onboardingDone) return
        put { putBoolean(KEY_ONBOARDING_DONE, true) }
        onboardingDone = true
    }

    /** Shows the first-launch guide again from 设置, without touching the saved device token. */
    fun restartOnboarding() {
        put { putBoolean(KEY_ONBOARDING_DONE, false) }
        onboardingDone = false
    }

    fun updateFullBackupUnlocked(value: Boolean) =
        put { putBoolean(KEY_FULL_BACKUP_UNLOCKED, value) }.also { fullBackupUnlocked = value }

    /** Rebuilds the spoofed device profile, and with it the user agent and `X-App-Device`. */
    fun regenerateDeviceParams() {
        deviceParams = DeviceParams.generate(szlmId).also(::writeDeviceParams)
    }

    fun exportPreferenceEntries(includeDeviceIdentity: Boolean): JsonObject {
        val excluded = excludedBackupKeys(includeDeviceIdentity)
        val entries = prefs.all.entries
            .filter { (key, value) -> key !in excluded && value != null }
            .sortedBy { it.key }
        return JsonObject(
            entries.associate { (key, value) ->
                val encoded = encodePrefValue(value) ?: return@associate key to null
                key to encoded
            }.filterValues { it != null }.mapValues { it.value!! },
        )
    }

    fun applyPreferenceEntries(entries: JsonObject, includeDeviceIdentity: Boolean) {
        val excluded = excludedBackupKeys(includeDeviceIdentity)
        val editor = prefs.edit()
        for (existingKey in prefs.all.keys) {
            if (existingKey !in excluded) editor.remove(existingKey)
        }
        for ((key, raw) in entries) {
            if (key in excluded) continue
            val obj = raw as? JsonObject ?: continue
            val type = (obj["t"] as? JsonPrimitive)?.contentOrNull ?: continue
            val value = obj["v"] as? JsonPrimitive ?: continue
            when (type) {
                "b" -> value.booleanOrNull?.let { editor.putBoolean(key, it) }
                "i" -> value.intOrNull?.let { editor.putInt(key, it) }
                "l" -> value.longOrNull?.let { editor.putLong(key, it) }
                "f" -> value.floatOrNull?.let { editor.putFloat(key, it) }
                "s" -> if (value.isString) editor.putString(key, value.content)
            }
        }
        editor.commit()
        reloadFromPrefs()
    }

    private fun reloadFromPrefs() {
        darkMode = DarkMode.entries.getOrElse(prefs.getInt(KEY_DARK_MODE, 0)) { DarkMode.System }
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
        seedColor = prefs.getInt(KEY_SEED_COLOR, 0)
        monetColoring = prefs.getBoolean(KEY_MONET_COLORING, false)
        fontScale = prefs.getFloat(KEY_FONT_SCALE, 1f)
        homeTab = readHomeTab()
        homeTabOrder = readHomeTabOrder()
        hiddenHomeTabs = readHiddenHomeTabs()
        bottomBarItems = readBottomBarItems()
        followSelection = readFollowSelection()
        openInBrowser = prefs.getBoolean(KEY_OPEN_IN_BROWSER, false)
        predictiveBack = prefs.getBoolean(KEY_PREDICTIVE_BACK, true)
        predictiveBackCardFling = prefs.getBoolean(KEY_PREDICTIVE_BACK_CARD_FLING, false)
        predictiveBackImageFling = prefs.getBoolean(KEY_PREDICTIVE_BACK_IMAGE_FLING, false)
        backRevealEffect = BackRevealEffect.fromKey(prefs.getString(KEY_BACK_REVEAL_EFFECT, null))
        recordHistory = prefs.getBoolean(KEY_RECORD_HISTORY, true)
        historyCardMode = HistoryCardMode.entries.getOrElse(prefs.getInt(KEY_HISTORY_CARD_MODE, 0)) { HistoryCardMode.Compact }
        showEmoji = prefs.getBoolean(KEY_SHOW_EMOJI, true)
        imageBrowseQuality = ImageBrowseQuality.fromKey(prefs.getString(KEY_IMAGE_BROWSE_QUALITY, null))
        livePhotoAutoPlay = prefs.getBoolean(KEY_LIVE_PHOTO_AUTO_PLAY, true)
        livePhotoSound = prefs.getBoolean(KEY_LIVE_PHOTO_SOUND, true)
        hdrImageDisplay = prefs.getBoolean(KEY_HDR_IMAGE_DISPLAY, true)
        showHomeCarousel = prefs.getBoolean(KEY_SHOW_HOME_CAROUSEL, true)
        showHomeChannels = prefs.getBoolean(KEY_SHOW_HOME_CHANNELS, true)
        showHomeTopics = prefs.getBoolean(KEY_SHOW_HOME_TOPICS, true)
        singleRowHomeTopBar = prefs.getBoolean(KEY_SINGLE_ROW_HOME_TOP_BAR, false)
        allowLandscape = prefs.getBoolean(KEY_ALLOW_LANDSCAPE, true)
        foldableMode = prefs.getBoolean(KEY_FOLDABLE_MODE, false)
        wideFeedLayoutMode = WideFeedLayoutMode.fromKey(prefs.getString(KEY_WIDE_FEED_LAYOUT_MODE, null))
        wideBottomBarAlwaysCentered = prefs.getBoolean(KEY_WIDE_BOTTOM_BAR_ALWAYS_CENTERED, false)
        landscapeFeedColumns = prefs.getInt(KEY_LANDSCAPE_FEED_COLUMNS, DefaultWideFeedColumns)
            .coerceIn(MinWideFeedColumns, MaxWideFeedColumns)
        landscapeFollowColumns = prefs.getInt(KEY_LANDSCAPE_FOLLOW_COLUMNS, DefaultWideFeedColumns)
            .coerceIn(MinWideFeedColumns, MaxWideFeedColumns)
        foldableFeedColumns = prefs.getInt(KEY_FOLDABLE_FEED_COLUMNS, DefaultWideFeedColumns)
            .coerceIn(MinWideFeedColumns, MaxWideFeedColumns)
        foldableFollowColumns = prefs.getInt(KEY_FOLDABLE_FOLLOW_COLUMNS, DefaultWideFeedColumns)
            .coerceIn(MinWideFeedColumns, MaxWideFeedColumns)
        pinchZoomEnabled = prefs.getBoolean(KEY_PINCH_ZOOM_ENABLED, true)
        pinchCardReflowEnabled = prefs.getBoolean(KEY_PINCH_CARD_REFLOW_ENABLED, true)
        pinchStepMode = PinchStepMode.fromCode(prefs.getInt(KEY_PINCH_STEP_MODE, PinchStepMode.OneByOne.code))
        pinchZoomSensitivity = prefs.getInt(KEY_PINCH_ZOOM_SENSITIVITY, DefaultPinchZoomSensitivity)
            .coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity)
        pinchReflowStyle = PinchReflowStyle.fromCode(prefs.getInt(KEY_PINCH_REFLOW_STYLE, PinchReflowStyle.ColorOsGallery.code))
        hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true)
        customHaptics = prefs.getBoolean(KEY_CUSTOM_HAPTICS, false)
        reverseHapticEffects = prefs.getBoolean(KEY_REVERSE_HAPTIC_EFFECTS, false)
        hapticStrength = HapticStrength.fromName(prefs.getString(KEY_HAPTIC_STRENGTH, null))
        checkUpdate = prefs.getBoolean(KEY_CHECK_UPDATE, true)
        appUpdateBadge = prefs.getBoolean(KEY_APP_UPDATE_BADGE, true)
        appUpdateBadgeCount = prefs.getBoolean(KEY_APP_UPDATE_BADGE_COUNT, false)
        coolapkUpdateSource = prefs.getBoolean(KEY_COOLAPK_UPDATE_SOURCE, true)
        enabledStoreSources = readEnabledStoreSources()
        autoCheckAppUpdate = prefs.getBoolean(KEY_AUTO_CHECK_APP_UPDATE, true)
        acceptPrereleaseUpdates = prefs.getBoolean(KEY_ACCEPT_PRERELEASE_UPDATES, false)
        inAppUpdate = prefs.getBoolean(KEY_IN_APP_UPDATE, true)
        preferredInstallerPackage = prefs.getString(KEY_PREFERRED_INSTALLER_PACKAGE, "").orEmpty()
        shizukuInstall = prefs.getBoolean(KEY_SHIZUKU_INSTALL, false)
        ignoreSignatureVerification = prefs.getBoolean(KEY_IGNORE_SIGNATURE_VERIFICATION, false)
        showMineDrafts = prefs.getBoolean(KEY_SHOW_MINE_DRAFTS, true)
        showMineFollow = prefs.getBoolean(KEY_SHOW_MINE_FOLLOW, true)
        skippedAppUpdateVersion = prefs.getString(KEY_SKIPPED_APP_UPDATE, "").orEmpty()
        szlmId = prefs.getString(KEY_SZLM_ID, "").orEmpty()
        onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        fullBackupUnlocked = prefs.getBoolean(KEY_FULL_BACKUP_UNLOCKED, false)
        deviceParams = readDeviceParams()?.takeIf { it.versionCode == Protocol.VERSION_CODE }
            ?: DeviceParams.generate(szlmId).also(::writeDeviceParams)
    }

    private fun readHomeTab(): String {
        val saved = prefs.getString(KEY_HOME_TAB_NAME, null)
            ?: LEGACY_HOME_TABS.getOrNull(prefs.getInt(KEY_HOME_TAB, 2))
        return saved?.takeIf { it in HOME_TAB_NAMES } ?: HomeTab.Feed.name
    }

    private fun readHomeTabOrder(): List<String> =
        parseHomeTabOrder(prefs.getString(KEY_HOME_TAB_ORDER, null))

    private fun readHiddenHomeTabs(): Set<String> =
        prefs.getString(KEY_HIDDEN_HOME_TABS, null)
            ?.split(',')
            ?.filter { it in HOME_TAB_NAMES }
            ?.toSet()
            .orEmpty()

    private fun readBottomBarItems(): List<String> =
        parseBottomBarItems(prefs.getString(KEY_BOTTOM_BAR_ITEMS, null))

    private fun readFollowSelection(): Int =
        prefs.getInt(KEY_FOLLOW_SELECTION, prefs.getInt(KEY_FOLLOW_TYPE, 0).takeIf { it in 0..4 } ?: 0)

    private fun readEnabledStoreSources(): Set<String> =
        prefs.getString(KEY_ENABLED_STORE_SOURCES, null)?.let { raw ->
            val current = raw.split(',').filterTo(linkedSetOf()) { StoreSource.fromId(it) != null }
            val migratedVer = prefs.getInt(KEY_STORE_SOURCES_VERSION, 1)
            if (migratedVer < CURRENT_STORE_SOURCES_VERSION) {
                val newlyAdded = StoreSource.DEFAULT_IDS - V1_STORE_IDS
                val merged = (current + newlyAdded).filterTo(linkedSetOf()) { StoreSource.fromId(it) != null }
                prefs.edit {
                    putString(KEY_ENABLED_STORE_SOURCES, merged.joinToString(","))
                    putInt(KEY_STORE_SOURCES_VERSION, CURRENT_STORE_SOURCES_VERSION)
                }
                merged
            } else {
                current
            }
        } ?: StoreSource.DEFAULT_IDS.also {
            prefs.edit { putInt(KEY_STORE_SOURCES_VERSION, CURRENT_STORE_SOURCES_VERSION) }
        }

    private fun excludedBackupKeys(includeDeviceIdentity: Boolean): Set<String> =
        if (includeDeviceIdentity) {
            setOf(KEY_FULL_BACKUP_UNLOCKED, KEY_INSTALL_TIME)
        } else {
            setOf(KEY_FULL_BACKUP_UNLOCKED, KEY_INSTALL_TIME, KEY_SZLM_ID) + DEVICE_KEYS
        }

    private fun encodePrefValue(value: Any?): JsonObject? {
        val (type, primitive) = when (value) {
            is Boolean -> "b" to JsonPrimitive(value)
            is Int -> "i" to JsonPrimitive(value)
            is Long -> "l" to JsonPrimitive(value)
            is Float -> "f" to JsonPrimitive(value)
            is String -> "s" to JsonPrimitive(value)
            else -> return null
        }
        return JsonObject(mapOf("t" to JsonPrimitive(type), "v" to primitive))
    }

    /** [updateXAppDevice] re-derives the token that encodes manufacturer, brand, model and build. */
    fun updateDeviceParams(
        updateXAppDevice: Boolean = false,
        transform: (DeviceParams) -> DeviceParams,
    ) {
        val next = transform(deviceParams)
        deviceParams = (if (updateXAppDevice) next.reissueXAppDevice(szlmId) else next).also(::writeDeviceParams)
    }

    private fun put(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
    }

    private fun readDeviceParams(): DeviceParams? {
        val values = DEVICE_KEYS.map { prefs.getString(it, null) ?: return null }
        return DeviceParams(
            versionName = values[0],
            apiVersion = values[1],
            versionCode = values[2],
            manufacturer = values[3],
            brand = values[4],
            model = values[5],
            buildNumber = values[6],
            sdkInt = values[7],
            androidVersion = values[8],
            xAppDevice = values[9],
        )
    }

    private fun writeDeviceParams(params: DeviceParams) {
        val values = with(params) {
            listOf(versionName, apiVersion, versionCode, manufacturer, brand, model, buildNumber, sdkInt, androidVersion, xAppDevice)
        }
        prefs.edit { DEVICE_KEYS.zip(values).forEach { (key, value) -> putString(key, value) } }
    }

    private inline fun SharedPreferences.edit(block: SharedPreferences.Editor.() -> Unit) {
        edit().apply(block).apply()
    }

    private companion object {
        const val KEY_DARK_MODE = "darkMode"
        const val KEY_DYNAMIC_COLOR = "dynamicColor"
        const val KEY_SEED_COLOR = "staticColor"
        const val KEY_MONET_COLORING = "monetColoring"
        const val KEY_FONT_SCALE = "fontScale"
        const val KEY_HOME_TAB = "homeTab"
        const val KEY_HOME_TAB_NAME = "homeTabName"
        const val KEY_HOME_TAB_ORDER = "homeTabOrder"
        const val KEY_HIDDEN_HOME_TABS = "hiddenHomeTabs"
        const val KEY_BOTTOM_BAR_ITEMS = "bottomBarItems"
        /** The tab names [KEY_HIDDEN_HOME_TABS] and [KEY_HOME_TAB_ORDER] may contain. */
        val HOME_TAB_NAMES = HomeTab.entries.mapTo(mutableSetOf()) { it.name }
        val DEFAULT_HOME_TAB_ORDER = HomeTab.entries.map { it.name }
        /** The tab order the index under [KEY_HOME_TAB] was saved against, 关注 still first. */
        val LEGACY_HOME_TABS = listOf("Follow", "App", "Feed", "Hot", "Topic", "Product", "CoolPic")
        const val KEY_FOLLOW_TYPE = "followType"
        const val KEY_FOLLOW_SELECTION = "followFeedSelectionV1"
        const val KEY_OPEN_IN_BROWSER = "openInBrowser"
        const val KEY_PREDICTIVE_BACK = "predictiveBack"
        const val KEY_PREDICTIVE_BACK_CARD_FLING = "predictiveBackCardFling"
        const val KEY_PREDICTIVE_BACK_IMAGE_FLING = "predictiveBackImageFling"
        const val KEY_BACK_REVEAL_EFFECT = "backRevealEffect"
        const val KEY_RECORD_HISTORY = "recordHistory"
        const val KEY_HISTORY_CARD_MODE = "historyCardMode"
        const val KEY_SHOW_EMOJI = "showEmoji"
        const val KEY_IMAGE_BROWSE_QUALITY = "imageBrowseQuality"
        const val KEY_LIVE_PHOTO_AUTO_PLAY = "livePhotoAutoPlay"
        const val KEY_LIVE_PHOTO_SOUND = "livePhotoSound"
        const val KEY_HDR_IMAGE_DISPLAY = "hdrImageDisplay"
        const val KEY_SHOW_HOME_CAROUSEL = "showHomeCarousel"
        const val KEY_SHOW_HOME_CHANNELS = "showHomeChannels"
        const val KEY_SHOW_HOME_TOPICS = "showHomeTopics"
        const val KEY_SINGLE_ROW_HOME_TOP_BAR = "singleRowHomeTopBar"
        const val KEY_ALLOW_LANDSCAPE = "allowLandscape"
        const val KEY_FOLDABLE_MODE = "foldableMode"
        const val KEY_WIDE_FEED_LAYOUT_MODE = "wideFeedLayoutMode"
        const val KEY_WIDE_BOTTOM_BAR_ALWAYS_CENTERED = "wideBottomBarAlwaysCentered"
        const val KEY_LANDSCAPE_FEED_COLUMNS = "landscapeFeedColumns"
        const val KEY_LANDSCAPE_FOLLOW_COLUMNS = "landscapeFollowColumns"
        const val KEY_FOLDABLE_FEED_COLUMNS = "foldableFeedColumns"
        const val KEY_FOLDABLE_FOLLOW_COLUMNS = "foldableFollowColumns"
        const val KEY_PINCH_ZOOM_ENABLED = "pinchZoomEnabled"
        const val KEY_PINCH_CARD_REFLOW_ENABLED = "pinchCardReflowEnabled"
        const val KEY_PINCH_STEP_MODE = "pinchStepMode"
        const val KEY_PINCH_ZOOM_SENSITIVITY = "pinchZoomSensitivity"
        const val KEY_PINCH_REFLOW_STYLE = "pinchReflowStyle"
        const val KEY_HAPTIC_FEEDBACK = "hapticFeedback"
        const val KEY_CUSTOM_HAPTICS = "customHaptics"
        const val KEY_REVERSE_HAPTIC_EFFECTS = "reverseHapticEffects"
        const val KEY_HAPTIC_STRENGTH = "hapticStrength"
        const val KEY_CHECK_UPDATE = "checkUpdate"
        const val KEY_APP_UPDATE_BADGE = "appUpdateBadge"
        const val KEY_APP_UPDATE_BADGE_COUNT = "appUpdateBadgeCount"
        const val KEY_COOLAPK_UPDATE_SOURCE = "coolapkUpdateSource"
        const val KEY_ENABLED_STORE_SOURCES = "enabledStoreSources"
        const val KEY_STORE_SOURCES_VERSION = "storeSourcesVersion"
        const val CURRENT_STORE_SOURCES_VERSION = 2
        val V1_STORE_IDS = setOf("xiaomi", "wandoujia")
        const val KEY_AUTO_CHECK_APP_UPDATE = "autoCheckAppUpdate"
        const val KEY_ACCEPT_PRERELEASE_UPDATES = "acceptPrereleaseUpdates"
        const val KEY_IN_APP_UPDATE = "inAppUpdate"
        const val KEY_PREFERRED_INSTALLER_PACKAGE = "preferredInstallerPackage"
        const val KEY_SHIZUKU_INSTALL = "shizukuInstall"
        const val KEY_IGNORE_SIGNATURE_VERIFICATION = "ignoreSignatureVerification"
        const val KEY_SHOW_MINE_DRAFTS = "showMineDrafts"
        const val KEY_SHOW_MINE_FOLLOW = "showMineFollow"
        const val KEY_SKIPPED_APP_UPDATE = "skippedAppUpdateVersion"
        const val KEY_SZLM_ID = "szlmId"
        const val KEY_ONBOARDING_DONE = "onboardingDone"
        const val KEY_FULL_BACKUP_UNLOCKED = "fullBackupUnlocked"
        const val KEY_INSTALL_TIME = "installTime"
        val DEVICE_KEYS = listOf(
            "versionName", "apiVersion", "versionCode", "manufacturer", "brand", "model",
            "buildNumber", "sdkInt", "androidVersion", "xAppDevice",
        )
    }
}

private val HOME_TAB_BY_NAME: Map<String, HomeTab> = HomeTab.entries.associateBy { it.name }
private val ALL_HOME_TAB_ORDER: List<String> = HomeTab.entries.map { it.name }

/** Keeps known [HomeTab] names in [names]'s order without duplicates, appending missing tabs. */
internal fun normalizeHomeTabOrder(names: Iterable<String>): List<String> {
    val result = ArrayList<String>(HomeTab.entries.size)
    val seen = HashSet<String>(HomeTab.entries.size)
    for (name in names) {
        if (name in HOME_TAB_BY_NAME && seen.add(name)) {
            result += name
        }
    }
    for (defaultName in ALL_HOME_TAB_ORDER) {
        if (seen.add(defaultName)) {
            result += defaultName
        }
    }
    return result
}

internal fun parseHomeTabOrder(raw: String?): List<String> =
    if (raw.isNullOrBlank()) ALL_HOME_TAB_ORDER else normalizeHomeTabOrder(raw.split(','))

internal fun orderedAllHomeTabs(order: List<String>): List<HomeTab> =
    normalizeHomeTabOrder(order).mapNotNull { HOME_TAB_BY_NAME[it] }

internal fun orderedVisibleHomeTabs(order: List<String>, hidden: Set<String>): List<HomeTab> {
    val ordered = orderedAllHomeTabs(order)
    return ordered.filterNot { it.name in hidden }.ifEmpty { ordered }
}

/** Resolves the startup page index for [tabs], falling back to Feed then index 0. */
internal fun resolveStartupHomeTabIndex(tabs: List<HomeTab>, preferredName: String): Int =
    tabs.indexOfFirst { it.name == preferredName }.takeIf { it >= 0 }
        ?: tabs.indexOf(HomeTab.Feed).coerceAtLeast(0)
