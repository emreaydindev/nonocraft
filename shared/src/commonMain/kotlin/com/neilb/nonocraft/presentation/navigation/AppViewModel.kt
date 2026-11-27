package com.neilb.nonocraft.presentation.navigation

import androidx.lifecycle.ViewModel
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.use_case.monetization.StartAds
import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.use_case.settings.ObservePreferences
import kotlinx.coroutines.flow.StateFlow

class AppViewModel(
    private val tokenManager: TokenManager,
    private val startAds: StartAds,
    observePreferences: ObservePreferences,
) : ViewModel() {
    /** On-device settings that apply app-wide (neon effects on backgrounds, vibration outside the game). */
    val preferences: StateFlow<AppPreferences> = observePreferences()

    /** Once per launch: UMP consent on first launch, then the ads SDK (no ads for Pro). */
    fun onAppStarted() = startAds()

    val hasSeenTutorial: Boolean
        get() = tokenManager.hasSeenTutorial

    fun completeOnboarding() {
        tokenManager.hasCompletedOnboarding = true
    }

    fun completeTutorial() {
        tokenManager.hasSeenTutorial = true
    }

    fun enterGuestMode() {
        tokenManager.setGuestMode()
    }
}