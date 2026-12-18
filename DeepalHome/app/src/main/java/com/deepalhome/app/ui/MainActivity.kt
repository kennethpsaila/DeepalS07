package com.deepalhome.app.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.deepalhome.app.ui.theme.DeepalTheme
import kotlinx.coroutines.delay

// FragmentActivity (a ComponentActivity) because Android's fingerprint/face prompt needs it.
class MainActivity : FragmentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleWidgetIntent(intent)
    }

    /** The Summer/Winter widget opens the app with that mode's confirmation showing. */
    private fun handleWidgetIntent(intent: android.content.Intent?) {
        when (intent?.getStringExtra(com.deepalhome.app.widget.Widgets.EXTRA_MODE)) {
            "summer" -> vm.requestMode(true)
            "winter" -> vm.requestMode(false)
        }
        intent?.removeExtra(com.deepalhome.app.widget.Widgets.EXTRA_MODE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Android's own launch screen (icon on the app's background), handed straight to the opening animation.
        val splash = installSplashScreen()
        splash.setOnExitAnimationListener { view ->
            view.view.animate().alpha(0f).setDuration(180).withEndAction { view.remove() }.start()
        }
        super.onCreate(savedInstanceState)
        val coldStart = savedInstanceState == null
        enableEdgeToEdge()
        if (savedInstanceState == null) handleWidgetIntent(intent)

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            LaunchedEffect(settings.darkMode) {
                val style = if (settings.darkMode) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            LaunchedEffect(settings.keepScreenOn) {
                if (settings.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            // With the lock on, don't show the app's contents in the recent-apps screen (Android 13+).
            LaunchedEffect(vm.lockEnabled) {
                if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!vm.lockEnabled)
            }
            DeepalTheme(dark = settings.darkMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var showIntro by rememberSaveable { mutableStateOf(coldStart && settings.openingAnimation) }
                    Box(Modifier.fillMaxSize()) {
                        // With the app lock on, the lock screen (and its fingerprint prompt) waits until the animation ends.
                        if (!(showIntro && vm.locked)) {
                            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                                AppRoot(vm)
                            }
                        }
                        if (showIntro) {
                            val car by vm.car.collectAsStateWithLifecycle()
                            IntroAnimation(settings.darkMode, car.status?.socPercent, car.status?.rangeKm) { showIntro = false }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppRoot(vm: AppViewModel) {
    val car by vm.car.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    if (!car.loggedIn) {
        LoginScreen(vm, car)
        return
    }

    if (vm.locked) {
        LockScreen(vm)
        return
    }

    // Ask once for permission to show alerts (Android 13+).
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // While the app is on screen, refresh every few minutes.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, settings.refreshMinutes) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.refresh()
                delay(settings.refreshMinutes * 60_000L)
            }
        }
    }

    MainScaffold(vm, car, settings)
}
