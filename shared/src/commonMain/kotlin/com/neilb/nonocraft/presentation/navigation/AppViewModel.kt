package com.neilb.nonocraft.presentation.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.use_case.monetization.StartAds
import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.use_case.settings.ObservePreferences
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AppViewModel(
    private val tokenManager: TokenManager,
    private val sessionManager: SessionManager,
    private val startAds: StartAds,
    observePreferences: ObservePreferences,
) : ViewModel() {
    /** On-device settings that apply app-wide (neon effects on backgrounds, vibration outside the game). */
    val preferences: StateFlow<AppPreferences> = observePreferences()

    /** A guest bought Pro: the dashboard offers to link an account once (D§12). */
    val linkAccountPrompt: StateFlow<Boolean> = sessionManager.linkAccountPrompt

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

    /** "Play as guest": the silent guest account usually exists already (splash); after a sign-out it is made here. */
    fun enterGuestMode() {
        tokenManager.setGuestMode()
        viewModelScope.launch { sessionManager.ensureGuestSession() }
    }

    fun dismissLinkAccountPrompt() = sessionManager.dismissLinkAccountPrompt()
}
