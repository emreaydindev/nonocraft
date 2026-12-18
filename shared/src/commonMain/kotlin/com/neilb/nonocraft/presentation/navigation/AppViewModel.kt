package com.neilb.nonocraft.presentation.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.ShareLinks
import com.neilb.nonocraft.data.local.SharedLinkStore
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.use_case.puzzle.GetPuzzle
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.use_case.monetization.StartAds
import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.use_case.settings.ObservePreferences
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.neilb.nonocraft.domain.use_case.offline.KeepOfflineInSync

class AppViewModel(
    private val tokenManager: TokenManager,
    private val sessionManager: SessionManager,
    private val startAds: StartAds,
    observePreferences: ObservePreferences,
    private val sharedLinks: SharedLinkStore,
    private val getPuzzle: GetPuzzle,
    private val keepOfflineInSync: KeepOfflineInSync,
) : ViewModel() {
    /** On-device settings that apply app-wide (neon effects on backgrounds, vibration outside the game). */
    val preferences: StateFlow<AppPreferences> = observePreferences()

    /** A guest bought Pro: the dashboard offers to link an account once (D§12). */
    val linkAccountPrompt: StateFlow<Boolean> = sessionManager.linkAccountPrompt

    private var offlineSyncStarted = false

    /**
     * Once per launch: UMP consent on first launch, then the ads SDK (no ads for Pro). Offline results
     * sync and Pro's level bundle refreshes from now on whenever the connection comes back (D§6).
     */
    fun onAppStarted() {
        startAds()
        if (offlineSyncStarted) return
        offlineSyncStarted = true
        viewModelScope.launch { keepOfflineInSync() }
    }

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

    /** A puzzle opened from a share link; see [SharedPuzzleState]. */
    val sharedPuzzle: StateFlow<SharedPuzzleState> = sharedLinks.state.asStateFlow()

    /**
     * A URL the app was opened with (universal / App Link or `nonocraft://`). Returns false when it is
     * not a share link, so the platform can pass it on (e.g. to Google sign-in).
     */
    fun openLink(url: String): Boolean {
        val id = ShareLinks.puzzleIdFrom(url) ?: return false
        sharedLinks.state.value = SharedPuzzleState(pendingId = id)
        return true
    }

    /** Called once the player is in the app: loads the waiting link's puzzle. */
    fun resolveSharedPuzzle() {
        val current = sharedLinks.state.value
        val id = current.pendingId ?: return
        if (current.isLoading) return
        sharedLinks.state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = getPuzzle(id)
            sharedLinks.state.update { state ->
                // A newer link replaced this one meanwhile.
                if (state.pendingId != id) return@update state
                when (result) {
                    is Resource.Success -> SharedPuzzleState(ready = SharedPuzzle(id, result.data!!.grid))
                    is Resource.Error -> SharedPuzzleState(error = result.error.code)
                    is Resource.Loading -> state
                }
            }
        }
    }

    /** The mode sheet took the puzzle (or the player closed the error). */
    fun clearSharedPuzzle() {
        sharedLinks.state.value = SharedPuzzleState()
    }
}
