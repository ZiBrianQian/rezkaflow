package com.rezkamodern.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rezkamodern.RezkaApp
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.domain.model.ThemeMode
import com.rezkamodern.ui.theme.RezkaFlowTheme

class PlayerActivity : ComponentActivity() {

    private val viewModel: PlayerViewModel by viewModels()
    private var isInPipMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureCutoutAndSystemBars()

        val rawJson = intent.getStringExtra(EXTRA_ARGS)
        val args = rawJson?.let { json ->
            runCatching { PlayerLaunchArgs.fromJson(json) }.getOrNull()
        }
        if (args == null) {
            finish()
            return
        }

        viewModel.initialize(args)

        if (!isCurrentlyInPip()) {
            applyOrientation(viewModel.uiState.value.orientationMode)
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    viewModel.saveProgressNow()
                    finish()
                }
            }
        )

        val supportsPip = supportsPictureInPicture()
        val container = (application as? RezkaApp)?.container

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val settings by if (container != null) {
                container.appSettings.settingsFlow.collectAsStateWithLifecycle(
                    initialValue = UserSettings()
                )
            } else {
                remember { mutableStateOf(UserSettings()) }
            }

            LaunchedEffect(uiState.isPlaying, uiState.isBuffering) {
                if (uiState.isPlaying || uiState.isBuffering) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            RezkaFlowTheme(
                themeMode = if (settings.themeMode == ThemeMode.AMOLED.key) {
                    ThemeMode.AMOLED.key
                } else {
                    ThemeMode.DARK.key
                },
                accentColorKey = settings.accentColorKey,
                forceDark = true
            ) {
                PlayerScreen(
                    viewModel = viewModel,
                    isInPip = isInPipMode,
                    supportsPip = supportsPip,
                    onBack = {
                        viewModel.saveProgressNow()
                        finish()
                    },
                    onEnterPip = { enterPip() },
                    onToggleOrientation = {
                        applyOrientation(viewModel.cycleOrientationMode())
                    }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !isCurrentlyInPip()) {
            hideSystemBars()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (supportsPictureInPicture() && viewModel.uiState.value.isPlaying && !isCurrentlyInPip()) {
            enterPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            hideSystemBars()
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveProgressNow()
        if (!isCurrentlyInPip()) {
            viewModel.pause()
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.saveProgressNow()
        if (!isCurrentlyInPip()) {
            viewModel.pause()
        }
    }

    override fun onDestroy() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onDestroy()
    }

    private fun applyOrientation(mode: OrientationMode) {
        if (isCurrentlyInPip()) return
        requestedOrientation = when (mode) {
            OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            OrientationMode.SENSOR -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
    }

    private fun configureCutoutAndSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun supportsPictureInPicture(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    private fun isCurrentlyInPip(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            isInPictureInPictureMode
        } else {
            false
        }
    }

    private fun enterPip() {
        if (!supportsPictureInPicture()) return
        val state = viewModel.uiState.value
        val aspect = buildSafePipRational(state.videoWidth, state.videoHeight)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(aspect)
                    .build()
                enterPictureInPictureMode(params)
            }
        } catch (_: IllegalStateException) {
            // Activity cannot enter PiP in current lifecycle state
        } catch (_: IllegalArgumentException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    enterPictureInPictureMode(
                        PictureInPictureParams.Builder()
                            .setAspectRatio(Rational(16, 9))
                            .build()
                    )
                }
            }
        }
    }

    private fun buildSafePipRational(width: Int, height: Int): Rational {
        if (width <= 0 || height <= 0) return Rational(16, 9)
        val ratio = width.toFloat() / height.toFloat()
        return when {
            ratio < MIN_PIP_RATIO -> Rational(100, 238)
            ratio > MAX_PIP_RATIO -> Rational(238, 100)
            else -> Rational(width, height)
        }
    }

    companion object {
        const val EXTRA_ARGS = "extra_player_args"
        private const val MIN_PIP_RATIO = 0.42f
        private const val MAX_PIP_RATIO = 2.38f

        fun createIntent(context: Context, args: PlayerLaunchArgs): Intent {
            return Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_ARGS, args.toJson())
            }
        }
    }
}
