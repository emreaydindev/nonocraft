package com.neilb.nonocraft.presentation.theme

import androidx.compose.runtime.staticCompositionLocalOf
import com.neilb.nonocraft.domain.model.AppPreferences

/** The player's on-device settings (shared `PreferencesStore`), provided at the root by MainActivity. */
val LocalAppPreferences = staticCompositionLocalOf { AppPreferences() }
