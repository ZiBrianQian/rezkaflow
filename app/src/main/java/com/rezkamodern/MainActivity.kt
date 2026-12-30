package com.rezkamodern

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.domain.model.ThemeMode
import com.rezkamodern.ui.components.LocalMotionPreferences
import com.rezkamodern.ui.components.MotionPreferences
import com.rezkamodern.ui.navigation.RezkaNavHost
import com.rezkamodern.ui.theme.RezkaFlowTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_ROUTE = "extra_open_route"
    }

    private var pendingRoute by mutableStateOf<String?>(null)
    private var pendingFilmUrl by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        pendingRoute = intent?.getStringExtra(EXTRA_OPEN_ROUTE)
        pendingFilmUrl = extractDeepLinkUrl(intent)
        val container = (application as RezkaApp).container
        setContent {
            val settings by container.appSettings.settingsFlow.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            val systemDark = isSystemInDarkTheme()
            val isLight = when (ThemeMode.fromKey(settings.themeMode)) {
                ThemeMode.LIGHT -> true
                ThemeMode.SYSTEM -> !systemDark
                ThemeMode.DARK, ThemeMode.AMOLED -> false
            }
            LaunchedEffect(isLight) {
                val barStyle = if (isLight) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }
            RezkaFlowTheme(
                themeMode = settings.themeMode,
                accentColorKey = settings.accentColorKey
            ) {
                CompositionLocalProvider(
                    LocalMotionPreferences provides MotionPreferences(
                        gyroEffectsEnabled = settings.gyroEffectsEnabled,
                        reducedMotion = settings.reducedMotion
                    )
                ) {
                    RezkaNavHost(
                        container = container,
                        pendingRoute = pendingRoute,
                        onPendingRouteConsumed = { pendingRoute = null },
                        pendingFilmUrl = pendingFilmUrl,
                        onPendingFilmUrlConsumed = { pendingFilmUrl = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val target = intent.getStringExtra(EXTRA_OPEN_ROUTE)
        if (!target.isNullOrBlank()) {
            pendingRoute = target
        }
        val deepLinkUrl = extractDeepLinkUrl(intent)
        if (!deepLinkUrl.isNullOrBlank()) {
            pendingFilmUrl = deepLinkUrl
        }
    }

    private fun extractDeepLinkUrl(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val data = intent.data ?: return null
        val scheme = data.scheme?.lowercase() ?: return null
        return if (scheme == "http" || scheme == "https") data.toString() else null
    }
}
