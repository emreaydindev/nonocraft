package com.neilb.nonocraft.data.local

import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.model.AppTheme
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class PreferencesStoreTest {
    @Test
    fun defaultsFollowTheDecisions() {
        val prefs = PreferencesStore(MapSettings()).preferences.value
        assertEquals(AppPreferences(neonEffects = true, vibration = true, soundEffects = true, music = true, wrongMoveWarning = true), prefs)
    }

    @Test
    fun theOldDefaultsAreForgottenOnceButLaterChoicesStay() {
        val settings = MapSettings("pref_theme" to "dark", "pref_music" to false, "pref_vibration" to false)
        val store = PreferencesStore(settings)
        assertEquals(AppPreferences(vibration = false), store.preferences.value)
        store.update { it.copy(theme = AppTheme.DARK, music = false) }
        assertEquals(AppPreferences(vibration = false, theme = AppTheme.DARK, music = false), PreferencesStore(settings).preferences.value)
    }

    @Test
    fun changesSurviveANewStoreOnTheSameSettings() {
        val settings = MapSettings()
        val store = PreferencesStore(settings)
        store.update { it.copy(neonEffects = false, music = true, wrongMoveWarning = false) }
        assertEquals(false, store.preferences.value.neonEffects)

        val reopened = PreferencesStore(settings).preferences.value
        assertEquals(AppPreferences(neonEffects = false, vibration = true, soundEffects = true, music = true, wrongMoveWarning = false), reopened)
    }
}
