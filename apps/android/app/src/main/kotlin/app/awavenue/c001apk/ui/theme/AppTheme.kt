package app.awavenue.c001apk.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.awavenue.c001apk.data.DarkMode
import app.awavenue.c001apk.data.SeedColors
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.Colors
import io.github.suqi8.coui.kmp.theme.ThemeController

@Composable
fun isAppInDarkTheme(mode: DarkMode): Boolean = when (mode) {
    DarkMode.System -> isSystemInDarkTheme()
    DarkMode.Off -> false
    DarkMode.On -> true
}

/**
 * ColorOS's settings surfaces, sampled from the system settings on a ColorOS 17 phone: the
 * #F0F1F2 page behind white cards in light, and the 柔和 (soft) dark pair #303030 / #454545.
 * Accent roles stay with the caller, so dynamic colour and the seed palette keep tinting buttons
 * and highlights instead of the page.
 */
private fun Colors.withColorOsSurfaces(dark: Boolean): Colors =
    if (dark) copy(
        background = Color(0xFF303030),
        surface = Color(0xFF303030),
        surfaceVariant = Color(0xFF454545),
        surfaceContainer = Color(0xFF454545),
        surfaceContainerHigh = Color(0xFF595959),
        surfaceContainerHighest = Color(0xFF454545),
        bar = Color(0xFF303030),
    ) else copy(
        background = Color.White,
        surface = Color(0xFFF0F1F2),
        surfaceVariant = Color.White,
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color(0xFFE6E6E6),
        surfaceContainerHighest = Color.White,
        bar = Color(0xFFFAFAFA),
    )

/**
 * ColorOS system apps keep the phone's default layout width even after 显示大小 is raised: 相册 on
 * this 620-dpi override still measures 360dp across, so its 56dp bar, 52dp header and 24dp icons
 * come out about a tenth smaller than this app's. Compose otherwise takes the override as is.
 * Capping the density at the value that keeps the window this wide restores the system-app scale.
 */
private const val DefaultLogicalWidthDp = 360f

/**
 * Replaces only the accent roles on a neutral COUI [Colors] scheme, keeping card/page surfaces,
 * dividers, summaries, and secondary containers crisp and untinted.
 */
private fun Colors.withAccentColor(accent: Color, dark: Boolean): Colors {
    val lightForeground = accent.luminance() > 0.55f
    val onAccent = if (lightForeground) Color(0xE6000000) else Color.White
    val disabledOnButton = if (lightForeground) Color(0x8A000000) else Color(0x8AFFFFFF)
    val disabledAccent = accent.copy(alpha = 0.30f)
    return if (dark) {
        val lifted = lerp(accent, Color.White, 0.28f)
        copy(
            primary = accent,
            onPrimary = onAccent,
            primaryVariant = accent,
            onPrimaryVariant = lerp(accent, Color.White, 0.55f),
            disabledPrimary = disabledAccent,
            disabledPrimaryButton = disabledAccent,
            disabledOnPrimaryButton = if (lightForeground) Color(0x8A000000) else disabledOnPrimaryButton,
            disabledPrimarySlider = disabledAccent,
            primaryContainer = lifted,
            onPrimaryContainer = onAccent,
            tertiaryContainer = accent.copy(alpha = 0.25f),
            onTertiaryContainer = accent,
            tertiaryContainerVariant = accent.copy(alpha = 0.25f),
            sliderKeyPointForeground = lifted,
            containerTheme = accent,
            focus = accent.copy(alpha = 0.20f),
            focusOutline = lifted.copy(alpha = 0.40f),
        )
    } else {
        copy(
            primary = accent,
            onPrimary = onAccent,
            primaryVariant = accent,
            onPrimaryVariant = lerp(accent, Color.White, 0.68f),
            disabledPrimary = disabledAccent,
            disabledOnPrimary = onAccent,
            disabledPrimaryButton = disabledAccent,
            disabledOnPrimaryButton = disabledOnButton,
            disabledPrimarySlider = disabledAccent,
            primaryContainer = accent,
            onPrimaryContainer = onAccent,
            tertiaryContainer = accent.copy(alpha = 0.15f),
            onTertiaryContainer = accent,
            tertiaryContainerVariant = accent.copy(alpha = 0.15f),
            sliderKeyPointForeground = lerp(accent, Color.White, 0.43f),
            containerTheme = accent,
            focus = accent.copy(alpha = 0.12f),
            focusOutline = accent.copy(alpha = 0.40f),
        )
    }
}

/**
 * COUI theme driven by the user's settings: dynamic colour follows the wallpaper, a static
 * palette follows the chosen seed, and the font scale applies above every screen.
 */
@Composable
fun AppTheme(
    darkMode: DarkMode,
    dynamicColor: Boolean,
    seedColor: Int,
    monetColoring: Boolean = false,
    fontScale: Float,
    content: @Composable () -> Unit,
) {
    // 默认 keeps COUI's own blue-and-grey scheme. When [monetColoring] is off, dynamic colour and
    // seed colours only replace the accent roles over COUI's neutral palette instead of running a
    // full Monet tonal derivation.
    val seedKeyColor = SeedColors.colorAt(seedColor).takeUnless { dynamicColor || seedColor == 0 }
    val hasCustomSource = dynamicColor || seedKeyColor != null
    val useMonet = monetColoring && hasCustomSource
    val monetMode = when (darkMode) {
        DarkMode.System -> ColorSchemeMode.MonetSystem
        DarkMode.Off -> ColorSchemeMode.MonetLight
        DarkMode.On -> ColorSchemeMode.MonetDark
    }
    val mode = when (darkMode) {
        DarkMode.System -> if (useMonet) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
        DarkMode.Off -> if (useMonet) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
        DarkMode.On -> if (useMonet) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
    }
    val controller = remember(mode, seedKeyColor, useMonet) {
        ThemeController(colorSchemeMode = mode, keyColor = if (useMonet) seedKeyColor else null)
    }
    val dynamicAccent = if (dynamicColor && !useMonet) {
        val monetController = remember(monetMode) { ThemeController(colorSchemeMode = monetMode) }
        monetController.currentColors().primary
    } else {
        null
    }
    val accentOverride = when {
        useMonet -> null
        dynamicColor -> dynamicAccent
        seedColor != 0 -> seedKeyColor
        else -> null
    }
    val dark = isAppInDarkTheme(darkMode)
    // The accent roles come from the controller (or accent override); the page and card surfaces
    // stay ColorOS's, so a wallpaper or seed changes highlights without tinting the backgrounds.
    val base = controller.currentColors()
    val colors = remember(base, dark, accentOverride) {
        base.withColorOsSurfaces(dark).let { surfaced ->
            if (accentOverride != null) surfaced.withAccentColor(accentOverride, dark) else surfaced
        }
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides if (fontScale == 1f) density else density.let {
            androidx.compose.ui.unit.Density(it.density, it.fontScale * fontScale)
        },
    ) {
        COUITheme(controller = controller) {
            COUITheme(colors = colors, content = content)
        }
    }
}

/**
 * The density the floating bottom bar and the toolbar keys are measured in.
 *
 * ColorOS system apps keep the phone's default layout width even after 显示大小 is raised: 相册 on
 * a 620-dpi override still measures 360dp across, so its 56dp bar stays 198px while an app's own
 * pages grow with the setting. The bar and the toolbar keys therefore opt out of the override on
 * their own — capping their density at the value that keeps the window [DefaultLogicalWidthDp]
 * wide — and leave every page around them following the display-size setting.
 */
@Composable
fun rememberChromeDensity(): Density {
    val system = LocalDensity.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val overridden = remember(context, configuration.screenWidthDp) {
        android.provider.Settings.Secure.getInt(
            context.contentResolver,
            "display_density_forced",
            0,
        ) > 0
    }
    return remember(system, configuration.screenWidthDp, overridden) {
        if (!overridden) {
            system
        } else {
            // The window width comes from the configuration's own density, not the incoming
            // one, so a nested ChromeDensity resolves to the same value instead of shrinking again.
            val widthPx = configuration.screenWidthDp * configuration.densityDpi / 160f
            Density(
                density = minOf(system.density, widthPx / DefaultLogicalWidthDp),
                fontScale = system.fontScale,
            )
        }
    }
}

/**
 * Runs [content] in [rememberChromeDensity], so the dp sizes inside it stay at the system-app
 * scale while the page around it follows 显示大小.
 */
@Composable
fun ChromeDensity(content: @Composable () -> Unit) {
    val density = rememberChromeDensity()
    CompositionLocalProvider(LocalDensity provides density, content = content)
}

/**
 * Caps font scaling for fixed chrome bars (such as top segmented tab rows) so enlarged system or
 * in-app font sizes do not collapse short labels into single-character ellipses.
 */
@Composable
fun CappedChromeFontDensity(maxFontScale: Float = 1.35f, content: @Composable () -> Unit) {
    val current = LocalDensity.current
    val capped = remember(current, maxFontScale) {
        if (current.fontScale <= maxFontScale) {
            current
        } else {
            Density(density = current.density, fontScale = maxFontScale)
        }
    }
    CompositionLocalProvider(LocalDensity provides capped, content = content)
}
