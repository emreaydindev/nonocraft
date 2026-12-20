package com.neilb.nonocraft.domain.use_case.settings

import com.neilb.nonocraft.domain.model.Appearance
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import com.neilb.nonocraft.domain.repository.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.stateIn

/** The saved theme and icon with the player's Pro state, so a locked Pro choice falls back to the default. */
class ObserveAppearance(
    private val preferences: PreferencesRepository,
    private val monetization: MonetizationRepository,
) {
    fun current() = Appearance(
        preferences.preferences.value.theme,
        preferences.preferences.value.appIcon,
        monetization.isPro.value,
        monetization.isProKnown.value,
    )

    /**
     * A Pro choice only falls back once "known, not Pro" has held for [FALLBACK_DELAY_MS]: at launch the
     * store and the server answer in any order, and each flip of the launcher icon shows a system alert.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(scope: CoroutineScope): StateFlow<Appearance> =
        combine(preferences.preferences, monetization.isPro, monetization.isProKnown) { prefs, pro, known ->
            Appearance(prefs.theme, prefs.appIcon, pro, known)
        }.transformLatest { appearance ->
            val fallsBack = appearance.theme != appearance.selectedTheme || appearance.icon != appearance.selectedIcon
            if (fallsBack) {
                emit(appearance.copy(isProKnown = false))
                delay(FALLBACK_DELAY_MS)
            }
            emit(appearance)
        }.stateIn(scope, SharingStarted.Eagerly, current().copy(isProKnown = false))

    companion object {
        const val FALLBACK_DELAY_MS = 4_000L
    }
}
