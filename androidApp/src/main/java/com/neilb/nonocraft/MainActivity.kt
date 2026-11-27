package com.neilb.nonocraft

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.presentation.navigation.AppViewModel
import com.neilb.nonocraft.presentation.theme.LocalAppPreferences
import org.koin.androidx.compose.koinViewModel
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.neilb.nonocraft.presentation.navigation.NavigationView
import com.neilb.nonocraft.presentation.theme.NonogramTheme

/** AppCompatActivity so the per-app language (AppCompatDelegate) also applies below API 33. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyOrientationPolicy(resources.configuration)

        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.dark(
                Color.Transparent.toArgb()
            )
        )

        setContent {
            // Settings apply app-wide at once (neon backgrounds, vibration, the game's flash).
            val appViewModel: AppViewModel = koinViewModel()
            val preferences by appViewModel.preferences.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalAppPreferences provides preferences) {
                NonogramTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        NavigationView()
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Fold / unfold and window resizes arrive here (see configChanges in the manifest); Compose
        // relayouts from the new configuration without recreating the activity.
        applyOrientationPolicy(newConfig)
    }

    /**
     * Phones stay portrait (D§15). Tablets, unfolded foldables, Chromebooks and desktop windows
     * (smallest width ≥ 600 dp) are never locked; Android ignores the lock in multi-window anyway.
     */
    private fun applyOrientationPolicy(config: Configuration) {
        val wanted = if (config.smallestScreenWidthDp < 600) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        if (requestedOrientation != wanted) requestedOrientation = wanted
    }
}