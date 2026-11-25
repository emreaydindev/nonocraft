package com.neilb.nonocraft.presentation.navigation

import androidx.lifecycle.ViewModel
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.use_case.monetization.StartAds

class AppViewModel(
    private val tokenManager: TokenManager,
    private val startAds: StartAds,
) : ViewModel() {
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