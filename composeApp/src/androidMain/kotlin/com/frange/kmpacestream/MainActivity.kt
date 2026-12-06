package com.frange.kmpacestream

import android.app.PictureInPictureParams
import android.content.Intent
import android.os.Build
import android.util.Rational
import com.frange.kmpacestream.presentation.main.EngineControl
import com.frange.kmpacestream.presentation.main.PlaybackFlags
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.frange.kmpacestream.presentation.main.StreamFavoritesManager
import java.io.File
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.frange.kmpacestream.di.androidModule
import com.frange.kmpacestream.di.appModule
import com.frange.kmpacestream.presentation.main.LaunchLinks
import com.frange.kmpacestream.presentation.main.MainViewModel
import com.frange.kmpacestream.shared.di.sharedModule
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext

class MainActivity : ComponentActivity() {

    private var inPip by mutableStateOf(false)

    private val viewModel: MainViewModel by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Library, groups and preferences live in the app's private storage
        StreamFavoritesManager.baseDir = File(filesDir, "data")

        if (GlobalContext.getOrNull() == null) {
            org.koin.core.context.startKoin {
                androidContext(this@MainActivity)
                modules(sharedModule, appModule, androidModule)
            }
        }

        // Used by the settings screen to apply the Cast option
        EngineControl.restart = {
            stopService(Intent(this, com.frange.kmpacestream.platform.OutpaceEngineService::class.java))
            android.os.Handler(mainLooper).postDelayed({ com.frange.kmpacestream.platform.OutpaceEngineService.start(this) }, 900)
        }

        // Start the engine with the app so it is already running when the first link is opened
        com.frange.kmpacestream.platform.OutpaceEngineService.start(this)

        handleIntent(intent)

        setContent {
            var fullscreen by remember { mutableStateOf(false) }

            // Fullscreen = landscape + hidden system bars; Back leaves fullscreen first
            LaunchedEffect(fullscreen) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                if (fullscreen) {
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
            BackHandler(enabled = fullscreen) { fullscreen = false }

            App(isFullscreen = fullscreen || inPip, onToggleFullscreen = { fullscreen = !fullscreen })
        }
    }

    /** Pressing Home while a stream is playing keeps the video in a floating window. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (PlaybackFlags.playing && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
            } catch (_: Exception) {
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data: Uri? = intent?.data
        if (data != null) {
            // MainScreen resolves the id, starts playback and records it in Recents
            LaunchLinks.pending.value = data.toString()
            intent.data = null
        }
    }
}
