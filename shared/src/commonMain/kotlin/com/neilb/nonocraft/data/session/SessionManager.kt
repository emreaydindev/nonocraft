package com.neilb.nonocraft.data.session

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.SessionCache
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.repository.AuthRepository
import com.neilb.nonocraft.domain.repository.CampaignRepository
import com.neilb.nonocraft.domain.repository.EconomyRepository
import com.neilb.nonocraft.domain.repository.GameDraftRepository
import com.neilb.nonocraft.domain.repository.PlaylistRepository
import com.neilb.nonocraft.domain.repository.OfflineRepository
import com.neilb.nonocraft.domain.use_case.user.GetMyProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SessionManager(
    private val tokenManager: TokenManager,
    private val getCurrentUser: GetMyProfile,
    private val economyRepository: EconomyRepository,
    private val campaignRepository: CampaignRepository,
    private val gameDraftRepository: GameDraftRepository,
    private val playlistRepository: PlaylistRepository,
    private val authRepository: AuthRepository,
    private val offlineRepository: OfflineRepository,
    private val cache: SessionCache? = null,
) {
    private val _userProfile = MutableStateFlow<User?>(null)
    val userProfile: StateFlow<User?> = _userProfile.asStateFlow()

    private val _linkAccountPrompt = MutableStateFlow(tokenManager.pendingLinkAccountPrompt && tokenManager.isGuest)
    /** A guest bought Pro: gently offer to link an account so Pro survives a device change (D§12). */
    val linkAccountPrompt: StateFlow<Boolean> = _linkAccountPrompt.asStateFlow()

    private val _sessionExpired = MutableStateFlow(false)
    /** A signed-in player's session was refused by the server: the native side says so and opens sign-in. */
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    /** Shows the last known profile at once, so a launch needs no server; home then loads the current one. False without one. */
    fun restoreSession(): Boolean {
        if (!tokenManager.isLoggedIn) return false
        _userProfile.value = _userProfile.value ?: cache?.user
        return _userProfile.value != null
    }

    /**
     * Loads the profile. True when it loaded. Only an auth failure signs the player out; offline,
     * a 5xx or a 429 keeps the tokens (the session is fine, the server just didn't answer).
     */
    suspend fun refreshSession(): Boolean {
        if (!tokenManager.isLoggedIn) {
            _userProfile.value = null
            return false
        }
        return when (val result = getCurrentUser()) {
            is Resource.Success -> {
                _userProfile.value = result.data
                result.data?.let {
                    tokenManager.isAnonymous = it.isAnonymous
                    cache?.user = it
                }
                if (tokenManager.isRegistered) dismissLinkAccountPrompt()
                true
            }
            is Resource.Error -> {
                if (result.error.code in SESSION_ENDED) {
                    // Already playing with the last known profile: say so and open sign-in.
                    if (_userProfile.value != null && tokenManager.isRegistered) _sessionExpired.value = true
                    tokenManager.clear()
                    cache?.clear()
                    _userProfile.value = null
                } else if (_userProfile.value == null) {
                    // Offline launch: the last known profile instead of a nameless placeholder.
                    _userProfile.value = cache?.user
                }
                false
            }
            is Resource.Loading -> false
        }
    }

    /**
     * Makes sure there is a server account (D§12): with none, signs into this install's silent guest
     * account (the same one every time on this device). False when offline; the app then plays as
     * an offline guest and tries again on the next launch.
     */
    suspend fun ensureGuestSession(): Boolean {
        if (tokenManager.isLoggedIn) return true
        if (authRepository.signInAsGuest() !is Resource.Success) return false
        return refreshSession()
    }

    fun requestLinkAccountPrompt() {
        if (!tokenManager.isGuest) return
        tokenManager.pendingLinkAccountPrompt = true
        _linkAccountPrompt.value = true
    }

    fun dismissLinkAccountPrompt() {
        tokenManager.pendingLinkAccountPrompt = false
        _linkAccountPrompt.value = false
    }

    fun clearSession() {
        tokenManager.clear()
        tokenManager.clearGuestMode()
        cache?.clear()
        _userProfile.value = null
        _solvedPuzzleIds.value = emptySet()
        economyRepository.clear()
        campaignRepository.clear()
        // The draft belongs to the signed-out account's game.
        gameDraftRepository.clear()
        playlistRepository.clear()
        // Unsent offline results were that account's games (downloads stay: they are public puzzles).
        offlineRepository.clearQueue()
    }

    private val _solvedPuzzleIds = MutableStateFlow<Set<String>>(emptySet())
    /** Puzzles solved since the app started: lists loaded before the solve mark them without a reload. */
    val solvedPuzzleIds: StateFlow<Set<String>> = _solvedPuzzleIds.asStateFlow()

    fun markSolved(puzzleId: String) = _solvedPuzzleIds.update { it + puzzleId }

    /** The server's new ranking-star total after a solve, without another profile request. */
    fun updateStars(totalStars: Int) {
        _userProfile.update { it?.copy(stars = totalStars) }
    }

    /** The inline code sheet verified the e-mail (D§12); publish/comment can retry without a profile reload. */
    fun markEmailVerified() {
        _userProfile.update { it?.copy(emailVerified = true) }
    }

    suspend fun refreshProfile() {
        refreshSession()
    }

    /**
     * The server refused the session ([TokenManager.sessionRejected]). A guest gets this install's
     * guest account back without a word (same device secret, D§12); a registered player is signed
     * out and [sessionExpired] turns on.
     */
    suspend fun onSessionRejected() {
        if (!tokenManager.isLoggedIn) return
        val wasGuest = !tokenManager.isRegistered
        val choseGuestMode = tokenManager.hasChosenGuestMode
        clearSession()
        if (wasGuest) {
            if (choseGuestMode) tokenManager.setGuestMode()
            ensureGuestSession()
        } else {
            _sessionExpired.value = true
        }
    }

    fun acknowledgeSessionExpired() {
        _sessionExpired.value = false
    }

    private companion object {
        val SESSION_ENDED = setOf(ErrorCode.UNAUTHORIZED, ErrorCode.SESSION_EXPIRED, ErrorCode.USER_BANNED)
    }
}