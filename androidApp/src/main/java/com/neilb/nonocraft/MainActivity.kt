package com.neilb.nonocraft

import com.neilb.nonocraft.domain.model.AppIconStyle
import com.neilb.nonocraft.common.appLanguageOverride
import com.neilb.nonocraft.presentation.text.textLocale
import java.util.Locale
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.content.Intent
import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.android.ext.android.inject
import androidx.compose.runtime.LaunchedEffect
import com.neilb.nonocraft.presentation.audio.AppAudio
import com.neilb.nonocraft.presentation.audio.LocalAppAudio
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
import com.neilb.nonocraft.presentation.theme.AppPalette
import com.neilb.nonocraft.presentation.theme.AppIconSwitcher
import com.neilb.nonocraft.domain.model.AppTheme
import com.neilb.nonocraft.domain.model.ThemePalettes
import androidx.compose.foundation.isSystemInDarkTheme

/** AppCompatActivity so the per-app language (AppCompatDelegate) also applies below API 33. */
class MainActivity : AppCompatActivity() {
    private var launcherIcon: AppIconStyle? = null

    private val appViewModel: AppViewModel by viewModel()
    private val audio: AppAudio by inject()

    /** Android 13+ notification permission, asked once after the first daily solve (D§7). */
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        appViewModel.onPushPromptHandled()
    }

    private fun askForNotifications() {
        val needsAsking = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsking) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else appViewModel.onPushPromptHandled()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Requests carry the app's language (Accept-Language), and Android's own date helpers ("3 days ago") read
        // the default locale, which AppCompat leaves alone before Android 13. A change recreates the activity.
        val locale = resources.configuration.textLocale()
        appLanguageOverride = locale.toLanguageTag()
        Locale.setDefault(locale)
        // A share link (App Link or nonocraft://) waits in shared state until the player is in the app.
        if (savedInstanceState == null) {
            intent?.dataString?.let(appViewModel::openLink)
            reportReminderTap(intent)
        }
        applyOrientationPolicy(resources.configuration)

        // The saved theme applies before the first frame (no flash of the default theme).
        AppPalette.current = paletteFor(appViewModel.appearance.value.theme, systemIsDark(resources.configuration))
        applySystemBars(AppPalette.current.isDark)

        setContent {
            // Settings apply app-wide at once (neon backgrounds, vibration, the game's flash).
            val appViewModel: AppViewModel = koinViewModel()
            val preferences by appViewModel.preferences.collectAsStateWithLifecycle()
            val appearance by appViewModel.appearance.collectAsStateWithLifecycle()
            val pushPrompt by appViewModel.pushPrompt.collectAsStateWithLifecycle()
            LaunchedEffect(pushPrompt) { if (pushPrompt) askForNotifications() }
            val palette = paletteFor(appearance.theme, isSystemInDarkTheme())
            if (AppPalette.current != palette) AppPalette.current = palette
            LaunchedEffect(palette.isDark) { applySystemBars(palette.isDark) }
            // A Pro icon goes back to Classic when Pro ends; it returns with Pro.
            LaunchedEffect(appearance.icon) { launcherIcon = appearance.icon }
            LaunchedEffect(preferences.soundEffects, preferences.music) {
                audio.applySettings(soundEffects = preferences.soundEffects, music = preferences.music)
            }
            CompositionLocalProvider(LocalAppPreferences provides preferences, LocalAppAudio provides audio) {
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

    private fun systemIsDark(config: Configuration) =
        (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun paletteFor(theme: AppTheme, systemIsDark: Boolean) = ThemePalettes.of(theme, systemIsDark)

    /** Status and navigation bar icons follow the theme (dark icons on the Light theme). */
    private fun applySystemBars(isDark: Boolean) {
        val transparent = Color.Transparent.toArgb()
        val style = if (isDark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    // The ambient loop plays only while the app is in front (D§17).
    override fun onStart() {
        super.onStart()
        audio.setForeground(true)
        // Notifications may have been allowed in system settings meanwhile.
        appViewModel.syncPush()
    }

    override fun onStop() {
        // Android closes a screen that was opened from the old icon, so the switch waits until the player leaves.
        if (!isChangingConfigurations) launcherIcon?.let { AppIconSwitcher.apply(applicationContext, it) }
        audio.setForeground(false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dataString?.let(appViewModel::openLink)
        reportReminderTap(intent)
    }

    /** The daily reminder's click action (`fcm.ts`, manifest). Opening the app from the recent apps list repeats the old intent. */
    private fun reportReminderTap(intent: Intent?) {
        if (intent?.action != "OPEN_DAILY" || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        appViewModel.onReminderOpened()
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