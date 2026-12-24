package com.neilb.nonocraft.presentation.screens.intro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.session.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface SplashDestination {
    data object Loading : SplashDestination
    data object Onboarding : SplashDestination
    data object AuthGateway : SplashDestination
    data object Dashboard : SplashDestination
    data object Tutorial : SplashDestination
}

class SplashViewModel(
    private val tokenManager: TokenManager,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _destination = MutableStateFlow<SplashDestination>(SplashDestination.Loading)
    val destination: StateFlow<SplashDestination> = _destination.asStateFlow()

    init {
        viewModelScope.launch {
            val hasSeenTutorial = tokenManager.hasSeenTutorial
            _destination.value = when {
                // First launch: the silent guest account is made now (D§12), so a guest plays on the server.
                !tokenManager.hasCompletedOnboarding -> {
                    ensureGuest()
                    SplashDestination.Onboarding
                }

                tokenManager.isLoggedIn -> {
                    val wasGuest = tokenManager.isAnonymous || tokenManager.hasChosenGuestMode
                    // Tokens still stored after a failed check: offline or a server hiccup, not a sign-out.
                    val sessionValid = sessionManager.restoreSession() || sessionManager.refreshSession() || tokenManager.isLoggedIn || (wasGuest && ensureGuest())
                    when {
                        !hasSeenTutorial -> SplashDestination.Tutorial
                        sessionValid || wasGuest -> SplashDestination.Dashboard
                        else -> {
                            ensureGuest()
                            SplashDestination.AuthGateway
                        }
                    }
                }

                tokenManager.hasChosenGuestMode -> {
                    ensureGuest()
                    if (!hasSeenTutorial) SplashDestination.Tutorial else SplashDestination.Dashboard
                }

                else -> {
                    ensureGuest()
                    SplashDestination.AuthGateway
                }
            }
        }
    }

    /** Bounded so an offline launch doesn't hang on the splash; that guest plays offline and retries next launch. */
    private suspend fun ensureGuest(): Boolean =
        withTimeoutOrNull(GUEST_TIMEOUT_MS) { sessionManager.ensureGuestSession() } ?: false

    private companion object {
        const val GUEST_TIMEOUT_MS = 6_000L
    }
}
