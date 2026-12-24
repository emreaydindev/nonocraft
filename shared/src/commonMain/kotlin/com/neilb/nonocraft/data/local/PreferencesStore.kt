package com.neilb.nonocraft.data.local

import com.neilb.nonocraft.domain.model.AppIconStyle
import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.model.AppTheme
import com.neilb.nonocraft.domain.repository.PreferencesRepository
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keeps the on-device settings in the app's settings store, one key per switch. */
class PreferencesStore(private val settings: Settings) : PreferencesRepository {
    private val defaults = AppPreferences()

    init {
        // Every switch used to be saved together, so the old defaults (dark, no music) look like choices. Once, forget them.
        if (settings.getInt(DEFAULTS_VERSION, 1) < 2) {
            if (settings.getStringOrNull(THEME) == AppTheme.DARK.id) settings.remove(THEME)
            if (!settings.getBoolean(MUSIC, true)) settings.remove(MUSIC)
            settings.putInt(DEFAULTS_VERSION, 2)
        }
    }

    private val _preferences = MutableStateFlow(read())
    override val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    override fun update(transform: (AppPreferences) -> AppPreferences) {
        val next = transform(_preferences.value)
        settings.putBoolean(NEON, next.neonEffects)
        settings.putBoolean(VIBRATION, next.vibration)
        settings.putBoolean(SOUND, next.soundEffects)
        settings.putBoolean(MUSIC, next.music)
        settings.putBoolean(WRONG_MOVE, next.wrongMoveWarning)
        settings.putString(THEME, next.theme.id)
        settings.putString(APP_ICON, next.appIcon.id)
        settings.putBoolean(ZOOM_HINT, next.zoomHintSeen)
        _preferences.value = next
    }

    private fun read() = AppPreferences(
        neonEffects = settings.getBoolean(NEON, defaults.neonEffects),
        vibration = settings.getBoolean(VIBRATION, defaults.vibration),
        soundEffects = settings.getBoolean(SOUND, defaults.soundEffects),
        music = settings.getBoolean(MUSIC, defaults.music),
        wrongMoveWarning = settings.getBoolean(WRONG_MOVE, defaults.wrongMoveWarning),
        theme = AppTheme.fromId(settings.getStringOrNull(THEME)),
        appIcon = AppIconStyle.fromId(settings.getStringOrNull(APP_ICON)),
        zoomHintSeen = settings.getBoolean(ZOOM_HINT, defaults.zoomHintSeen),
    )

    private companion object {
        const val DEFAULTS_VERSION = "pref_defaults_version"
        const val NEON = "pref_neon_effects"
        const val VIBRATION = "pref_vibration"
        const val SOUND = "pref_sound_effects"
        const val MUSIC = "pref_music"
        const val WRONG_MOVE = "pref_wrong_move_warning"
        const val THEME = "pref_theme"
        const val APP_ICON = "pref_app_icon"
        const val ZOOM_HINT = "pref_zoom_hint_seen"
    }
}
