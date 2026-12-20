package com.neilb.nonocraft.domain.use_case.settings

import com.neilb.nonocraft.domain.model.AppIconStyle
import com.neilb.nonocraft.domain.model.AppTheme
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import com.neilb.nonocraft.domain.repository.PreferencesRepository

/**
 * Saves a theme or icon choice. A Pro choice without Pro is refused (returns false) so the screen
 * opens the paywall instead (D§3).
 */
class SelectAppearance(
    private val preferences: PreferencesRepository,
    private val monetization: MonetizationRepository,
) {
    fun theme(theme: AppTheme): Boolean {
        if (theme.isPro && !monetization.isPro.value) return false
        preferences.update { it.copy(theme = theme) }
        return true
    }

    fun icon(icon: AppIconStyle): Boolean {
        if (icon.isPro && !monetization.isPro.value) return false
        preferences.update { it.copy(appIcon = icon) }
        return true
    }
}
