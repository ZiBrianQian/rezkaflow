package com.rezkamodern

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.rezkamodern.ui.navigation.RezkaNavHost
import com.rezkamodern.ui.theme.RezkaFlowTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_ROUTE = "extra_open_route"
    }

    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        pendingRoute = intent?.getStringExtra(EXTRA_OPEN_ROUTE)
        val container = (application as RezkaApp).container
        setContent {
            RezkaFlowTheme {
                RezkaNavHost(
                    container = container,
                    pendingRoute = pendingRoute,
                    onPendingRouteConsumed = { pendingRoute = null }
                )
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
    }
}
