package com.neilb.nonocraft.data.session

import com.neilb.nonocraft.common.Resource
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
) {
    private val _userProfile = MutableStateFlow<User?>(null)
    val userProfile: StateFlow<User?> = _userProfile.asStateFlow()

    private val _linkAccountPrompt = MutableStateFlow(tokenManager.pendingLinkAccountPrompt && tokenManager.isGuest)
    /** A guest bought Pro: gently offer to link an account so Pro survives a device change (D§12). */
    val linkAccountPrompt: StateFlow<Boolean> = _linkAccountPrompt.asStateFlow()

    suspend fun refreshSession(): Boolean {
        if (!tokenManager.isLoggedIn) {
            _userProfile.value = null
            return false
        }
        return when (val result = getCurrentUser()) {
            is Resource.Success -> {
                _userProfile.value = result.data
                result.data?.let { tokenManager.isAnonymous = it.isAnonymous }
                if (tokenManager.isRegistered) dismissLinkAccountPrompt()
                true
            }
            is Resource.Error -> {
                tokenManager.clear()
                _userProfile.value = null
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
        _userProfile.value = null
        economyRepository.clear()
        campaignRepository.clear()
        // The draft belongs to the signed-out account's game.
        gameDraftRepository.clear()
        playlistRepository.clear()
        // Unsent offline results were that account's games (downloads stay: they are public puzzles).
        offlineRepository.clearQueue()
    }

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
}