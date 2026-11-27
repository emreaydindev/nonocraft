package com.neilb.nonocraft.data.local

import com.neilb.nonocraft.domain.model.AppPreferences
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class PreferencesStoreTest {
    @Test
    fun defaultsFollowTheDecisions() {
        val prefs = PreferencesStore(MapSettings()).preferences.value
        assertEquals(AppPreferences(neonEffects = true, vibration = true, soundEffects = true, music = false, wrongMoveWarning = true), prefs)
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
