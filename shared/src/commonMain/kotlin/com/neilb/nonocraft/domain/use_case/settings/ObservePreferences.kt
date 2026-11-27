package com.neilb.nonocraft.domain.use_case.settings

import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.StateFlow

/** The on-device settings, shared by every screen that applies them. */
class ObservePreferences(private val repository: PreferencesRepository) {
    operator fun invoke(): StateFlow<AppPreferences> = repository.preferences
}
