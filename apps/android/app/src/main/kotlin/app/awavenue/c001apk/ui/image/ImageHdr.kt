package app.awavenue.c001apk.ui.image

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

private val HdrUrlTagRegex = Regex("""-(?:u|x)?hdr(?:[-@.]|$)""", RegexOption.IGNORE_CASE)

/**
 * 酷安对 HDR 静态图与 HDR 实况图在文件名末尾打标 `-uhdr`、`-xhdr` 或 `-hdr`
 * （如 `...-uhdr@1272x2772.jpg`、`...-livepic-xhdr@2494x3325.jpg`）。
 */
internal fun String.isHdrImageUrl(): Boolean {
    if (isEmpty()) return false
    val filename = substringBefore('?').substringAfterLast('/')
    return HdrUrlTagRegex.containsMatchIn(filename)
}

/**
 * 判断解码后的 [Bitmap] 是否携带 HDR 高动态范围信息：
 * - Android 14+：Ultra HDR JPEG / HEIC / AVIF 解码后携带的 [android.graphics.Gainmap]；
 * - Android 8+：显式 HDR 色域（BT.2020 PQ / HLG 或配合浮点/10-bit 像素格式的 Extended sRGB）。
 */
internal fun Bitmap.isHdrBitmap(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && hasGainmap()) {
        return true
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val cs = colorSpace ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (cs == ColorSpace.get(ColorSpace.Named.BT2020_PQ) ||
                cs == ColorSpace.get(ColorSpace.Named.BT2020_HLG)
            ) {
                return true
            }
        }
        val highBitDepth = config == Bitmap.Config.RGBA_F16 ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && config == Bitmap.Config.RGBA_1010102)
        if (highBitDepth && (
                cs == ColorSpace.get(ColorSpace.Named.EXTENDED_SRGB) ||
                    cs == ColorSpace.get(ColorSpace.Named.LINEAR_EXTENDED_SRGB)
                )
        ) {
            return true
        }
    }
    return false
}

/** 当前设备默认屏幕是否支持 HDR 高动态范围显示。 */
internal fun Context.isHdrDisplaySupported(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching { display }.getOrNull()
    } else {
        null
    } ?: getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
        ?: return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && display.isHdrSdrRatioAvailable) {
        return true
    }
    return display.isHdr
}

/**
 * 仅在看图页当前图片为 HDR 且用户开启 HDR 显示时，把宿主窗口切换到 [ActivityInfo.COLOR_MODE_HDR]；
 * 切到普通 SDR 图或退场时立即恢复原 colorMode，避免信息流滚动承担额外的广色域/FP16 合成带宽开销。
 */
@Composable
internal fun ImageHdrWindowEffect(
    enabled: Boolean,
    active: Boolean,
    leaving: () -> Boolean,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val view = LocalView.current
    val window = remember(view) { view.context.findActivity()?.window } ?: return
    val closing by remember { derivedStateOf(leaving) }
    val initialColorMode = remember(window) { window.colorMode }

    DisposableEffect(window) {
        onDispose {
            if (window.colorMode != initialColorMode) {
                window.colorMode = initialColorMode
            }
        }
    }

    LaunchedEffect(window, enabled, active, closing) {
        val target = if (enabled && active && !closing) {
            ActivityInfo.COLOR_MODE_HDR
        } else {
            initialColorMode
        }
        if (window.colorMode != target) {
            window.colorMode = target
        }
    }
}
