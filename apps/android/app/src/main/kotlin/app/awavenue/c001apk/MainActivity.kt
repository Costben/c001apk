package app.awavenue.c001apk

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import app.awavenue.c001apk.ui.App
import app.awavenue.c001apk.ui.layout.AppOrientation
import app.awavenue.c001apk.ui.layout.WideLayoutMinWidthDp
import app.awavenue.c001apk.ui.layout.resolveAppOrientation
import app.awavenue.c001apk.ui.theme.isAppInDarkTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

class MainActivity : ComponentActivity() {
    // A cold start forwards its link from onCreate, before the UI is collecting, so the link waits
    // here until the first collector is ready. The cold flow below hands it over exactly once.
    private var pendingLink: String? = null
    private var lastSmallestScreenWidthDp: Int = 0
    private val links = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** Every external link this activity was opened with, in the order they arrived. */
    private val deepLinks: Flow<String> = flow {
        pendingLink?.let {
            pendingLink = null
            emit(it)
        }
        emitAll(links)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as C001apkApp
        // A recreated activity still carries the intent it was started with; forwarding it again
        // would open the same page a second time on top of the restored back stack.
        if (savedInstanceState == null) forwardLink(intent)
        lastSmallestScreenWidthDp = resources.configuration.smallestScreenWidthDp
        applyOrientation(resources.configuration)

        setContent {
            val dark = isAppInDarkTheme(app.settings.darkMode)
            LaunchedEffect(app.settings.allowLandscape, app.settings.foldableMode) {
                applyOrientation(resources.configuration)
            }
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                onDispose {}
            }
            App(app, deepLinks = deepLinks)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // ColorOS 17's ViewRootImpl.setView sets PRIVATE_FLAG_APP_PROGRESS_GENERATION_ALLOWED
        // (0x80) on DecorView without dispatching MotionEvents to WindowOnBackInvokedDispatcher,
        // which causes SystemUI's BackAnimationController to withhold onBackProgressed updates.
        // Re-applying PhoneWindow's LayoutParams after attach clears that private bit in WMS.
        window.decorView.post {
            if (!isDestroyed && window.decorView.isAttachedToWindow) {
                windowManager.updateViewLayout(window.decorView, window.attributes)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        forwardLink(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val wasLarge = lastSmallestScreenWidthDp >= WideLayoutMinWidthDp
        val nowLarge = newConfig.smallestScreenWidthDp >= WideLayoutMinWidthDp
        lastSmallestScreenWidthDp = newConfig.smallestScreenWidthDp
        if (wasLarge != nowLarge) {
            applyOrientation(newConfig)
        }
    }

    private fun applyOrientation(config: Configuration = resources.configuration) {
        val app = application as C001apkApp
        val target = resolveAppOrientation(
            allowLandscape = app.settings.allowLandscape,
            foldableMode = app.settings.foldableMode,
            isLargeDisplay = config.smallestScreenWidthDp >= WideLayoutMinWidthDp,
        )
        requestedOrientation = when (target) {
            AppOrientation.Portrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            AppOrientation.Unspecified -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private fun forwardLink(intent: Intent?) {
        val url = intent?.data?.toString() ?: return
        if (links.subscriptionCount.value == 0) pendingLink = url else links.tryEmit(url)
    }
}
