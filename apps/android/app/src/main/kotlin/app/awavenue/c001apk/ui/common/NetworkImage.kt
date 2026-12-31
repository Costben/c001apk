package app.awavenue.c001apk.ui.common

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.awavenue.c001apk.ui.image.LocalImageOrigins
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.decode.DataSource
import coil3.memory.MemoryCache
import coil3.network.HttpException
import coil3.request.ImageRequest
import coil3.request.crossfade
import io.github.suqi8.coui.kmp.squircle.SquircleDefaults
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.squircle.squircleBackground
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.delay

/** Remote image with a neutral placeholder; non-http URLs render the placeholder only. */
@Composable
fun NetworkImage(
    url: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    crossfade: Boolean = true,
    placeholderColor: Color = COUITheme.colorScheme.secondaryContainer,
    filterQuality: FilterQuality = FilterQuality.Medium,
    cornerRadius: Dp = 0.dp,
    cornerWeight: Float = SquircleDefaults.Weight,
    onSuccess: ((AsyncImagePainter.State.Success) -> Unit)? = null,
) {
    val context = LocalPlatformContext.current
    val origins = LocalImageOrigins.current
    val squircleEnabled = isSquircleEnabled()
    val useSquircleShader = cornerRadius > 0.dp && squircleEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    // A dropped connection used to leave the slot blank until the card was composed again.
    // One quiet retry covers those transient failures; after that the address is tried without its
    // size suffix, because a thumbnail that has expired often still resolves as the original.
    val original = remember(url) { originalImageUrl(url) }
    val lastAttempt = if (original == url) 1 else 2
    var attempt by remember(original) { mutableIntStateOf(0) }
    var retry by remember(original) { mutableStateOf(false) }
    val address = if (attempt >= 2) original else url

    // Synchronously probe Coil's memory cache on frame 0 (including size-keyed entries recorded by
    // the feed card) so opening a detail page or upgrading preview->detail never flashes a blank
    // grey placeholder for 1 frame.
    val initialCacheHit = remember(context, url, address, original) {
        val cache = SingletonImageLoader.get(context).memoryCache
        if (cache == null || url.isEmpty()) {
            null
        } else {
            val candidates = listOfNotNull(
                origins.cacheKeyOf(url),
                origins.cacheKeyOf(address),
                origins.cacheKeyOf(original),
                MemoryCache.Key(address),
                MemoryCache.Key(url),
                MemoryCache.Key(original),
            )
            candidates.firstNotNullOfOrNull { key ->
                val bmp = (cache[key]?.image as? BitmapImage)?.bitmap
                if (bmp != null && !bmp.isRecycled) key to bmp else null
            }
        }
    }

    val recordSuccess: (AsyncImagePainter.State.Success) -> Unit = { state ->
        val key = state.result.memoryCacheKey
        if (key != null) {
            origins.putCacheKey(url, key)
            origins.putCacheKey(address, key)
            origins.putCacheKey(original, key)
        }
        onSuccess?.invoke(state)
    }

    if (useSquircleShader && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val sizeResolver = rememberConstraintsSizeResolver()
        val request = remember(context, address, attempt, sizeResolver) {
            address.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?.let {
                    ImageRequest.Builder(context)
                        .data(it)
                        .size(sizeResolver)
                        .crossfade(false)
                        .build()
                }
        }
        val painter = rememberAsyncImagePainter(
            model = request,
            contentScale = contentScale,
            filterQuality = filterQuality,
            onSuccess = recordSuccess,
            onError = { state ->
                val notFound = (state.result.throwable as? HttpException)?.response?.code == 404
                if (notFound && attempt < 2 && original != url) {
                    retry = false
                    attempt = 2
                } else if (attempt < lastAttempt) {
                    retry = true
                }
            },
        )
        val painterState by painter.state.collectAsState()
        val loadedSuccess = painterState as? AsyncImagePainter.State.Success
        val liveBitmap = (loadedSuccess?.result?.image as? BitmapImage)?.bitmap?.takeUnless { it.isRecycled }
        // Retain the last valid bitmap across transient Loading/Empty states (e.g., preview -> full
        // detail upgrade) keyed by `original`, so the image never vanishes for a frame.
        var stickyBitmap by remember(original) { mutableStateOf<Bitmap?>(initialCacheHit?.second) }
        if (liveBitmap != null && stickyBitmap !== liveBitmap) {
            stickyBitmap = liveBitmap
        }
        val displayBitmap = liveBitmap ?: stickyBitmap?.takeUnless { it.isRecycled }
        val instantReady = initialCacheHit != null ||
            loadedSuccess?.result?.dataSource == DataSource.MEMORY_CACHE
        val fadeAlpha = animateFloatAsState(
            targetValue = if (displayBitmap != null) 1f else 0f,
            animationSpec = tween(if (crossfade && !instantReady) 150 else 0),
            label = "squircleImageFade",
        )
        val placeholderModifier = if (placeholderColor != Color.Transparent) {
            Modifier.squircleBackground(placeholderColor, cornerRadius, weight = cornerWeight)
        } else {
            Modifier
        }
        Box(modifier = modifier.then(sizeResolver).then(placeholderModifier)) {
            if (displayBitmap != null) {
                SquircleAndroidBitmapCanvas(
                    bitmap = displayBitmap,
                    topStart = cornerRadius,
                    topEnd = cornerRadius,
                    bottomEnd = cornerRadius,
                    bottomStart = cornerRadius,
                    modifier = Modifier.matchParentSize(),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    alignment = alignment,
                    alpha = { if (instantReady) 1f else fadeAlpha.value },
                    weight = cornerWeight,
                )
            } else if (loadedSuccess != null) {
                Image(
                    painter = painter,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    alignment = alignment,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(SquircleShape(cornerRadius, squircleEnabled = true, weight = cornerWeight)),
                )
            }
        }
    } else {
        val placeholder = if (placeholderColor != Color.Transparent) Modifier.background(placeholderColor) else Modifier
        val clipModifier = if (cornerRadius > 0.dp) {
            Modifier.clip(SquircleShape(cornerRadius, squircleEnabled = squircleEnabled, weight = cornerWeight))
        } else {
            Modifier
        }
        val cachedKey = initialCacheHit?.first
        val request = remember(context, address, crossfade, attempt, cachedKey) {
            address.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?.let {
                    ImageRequest.Builder(context)
                        .data(it)
                        .crossfade(crossfade && cachedKey == null)
                        .apply { if (cachedKey != null) placeholderMemoryCacheKey(cachedKey) }
                        .build()
                }
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alignment = alignment,
            filterQuality = filterQuality,
            modifier = modifier.then(clipModifier).then(placeholder),
            onSuccess = recordSuccess,
            onError = { state ->
                val notFound = (state.result.throwable as? HttpException)?.response?.code == 404
                if (notFound && attempt < 2 && original != url) {
                    retry = false
                    attempt = 2
                } else if (attempt < lastAttempt) {
                    retry = true
                }
            },
        )
    }
    LaunchedEffect(retry) {
        if (!retry) return@LaunchedEffect
        delay(600)
        retry = false
        attempt += 1
    }
}

const val SUFFIX_THUMBNAIL = ".s.jpg"

/** Whether the given URL points to a GIF file (even if it has a thumbnail suffix or query parameters). */
fun isGifUrl(url: String): Boolean {
    if (url.isEmpty()) return false
    val path = url.substringBefore('?')
    return path.endsWith(".gif", ignoreCase = true) ||
        path.removeSuffix(SUFFIX_THUMBNAIL).endsWith(".gif", ignoreCase = true)
}

/** Inserts the thumbnail suffix before any query string, so `…jpg?t=1` stays a valid URL. */
fun thumbnail(url: String): String {
    if (url.isEmpty()) return url
    val query = url.indexOf('?')
    val base = if (query >= 0) url.substring(0, query) else url
    val suffix = if (query >= 0) url.substring(query) else ""
    return if (base.endsWith(SUFFIX_THUMBNAIL)) url else base + SUFFIX_THUMBNAIL + suffix
}

private val imageSizeSuffix = Regex("""@\d+x\d+(?=\.[A-Za-z0-9]+$)""")

/**
 * The address of the original file behind a Coolapk picture: the app is handed a display variant
 * with a `@WxH` size suffix, and lists ask for the smaller `.s.jpg` thumbnail on top of it.
 * Anything that is not a Coolapk address is left untouched. Note that GIF files on Coolapk CDN
 * incorporate the `@WxH.gif` in the actual object name and will 404 if stripped.
 */
fun originalImageUrl(url: String): String {
    if (url.isEmpty() || !url.contains("coolapk.com")) return url
    val query = url.indexOf('?')
    var base = if (query >= 0) url.substring(0, query) else url
    val suffix = if (query >= 0) url.substring(query) else ""
    if (base.endsWith(SUFFIX_THUMBNAIL)) base = base.removeSuffix(SUFFIX_THUMBNAIL)
    if (!base.endsWith(".gif", ignoreCase = true)) {
        base = base.replace(imageSizeSuffix, "")
    }
    return base + suffix
}

/** Width and height encoded in Coolapk image URLs (`…@1080x2400.jpg`); 1×1 when absent. */
fun imageSize(url: String): Pair<Float, Float> {
    val path = url.substringBefore('?')
    val at = path.lastIndexOf('@')
    val x = path.lastIndexOf('x')
    val dot = path.lastIndexOf('.')
    if (at == -1 || x <= at || dot <= x) return 1f to 1f
    val width = path.substring(at + 1, x).toFloatOrNull()
    val height = path.substring(x + 1, dot).toFloatOrNull()
    if (width == null || height == null || !width.isFinite() || !height.isFinite() || width <= 0f || height <= 0f) {
        return 1f to 1f
    }
    return if ((width / height).isFinite() && (height / width).isFinite()) width to height else 1f to 1f
}
