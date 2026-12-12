package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppSettingsStore
import com.example.core.configureAppCheck
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.QafilahTheme

class MainActivity : ComponentActivity() {
    private var launchNavTarget by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize persisted UI & notification preferences before rendering UI
        AppSettingsStore.init(applicationContext)

        // Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)
        launchNavTarget = intent?.getStringExtra("nav_target")

        enableEdgeToEdge()
        setContent {
            val appSettings by AppSettingsStore.settings.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                QafilahTheme(
                    colorPalette = appSettings.colorPalette,
                    themeMode = appSettings.themeMode,
                    fontScale = appSettings.fontScale
                ) {
                    AppNavigation(
                        pendingNavTarget = launchNavTarget,
                        onConsumePendingNavTarget = { launchNavTarget = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchNavTarget = intent.getStringExtra("nav_target")
    }
}
