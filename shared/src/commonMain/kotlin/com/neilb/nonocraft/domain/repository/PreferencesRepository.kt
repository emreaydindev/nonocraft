package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.domain.model.AppPreferences
import kotlinx.coroutines.flow.StateFlow

/** On-device settings, read by every screen that applies them. */
interface PreferencesRepository {
    val preferences: StateFlow<AppPreferences>
    fun update(transform: (AppPreferences) -> AppPreferences)
}
