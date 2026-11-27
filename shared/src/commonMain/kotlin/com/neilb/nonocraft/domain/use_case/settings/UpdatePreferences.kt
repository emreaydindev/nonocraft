package com.neilb.nonocraft.domain.use_case.settings

import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.repository.PreferencesRepository

/** Saves a change to the on-device settings (it applies at once everywhere). */
class UpdatePreferences(private val repository: PreferencesRepository) {
    operator fun invoke(transform: (AppPreferences) -> AppPreferences) = repository.update(transform)
}
