package com.neilb.nonocraft.data.session

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.repository.CampaignRepository
import com.neilb.nonocraft.domain.repository.EconomyRepository
import com.neilb.nonocraft.domain.repository.GameDraftRepository
import com.neilb.nonocraft.domain.repository.PlaylistRepository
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
) {
    private val _userProfile = MutableStateFlow<User?>(null)
    val userProfile: StateFlow<User?> = _userProfile.asStateFlow()

    suspend fun refreshSession(): Boolean {
        if (!tokenManager.isLoggedIn) {
            _userProfile.value = null
            return false
        }
        return when (val result = getCurrentUser()) {
            is Resource.Success -> {
                _userProfile.value = result.data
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

    fun clearSession() {
        tokenManager.clear()
        tokenManager.clearGuestMode()
        _userProfile.value = null
        economyRepository.clear()
        campaignRepository.clear()
        // The draft belongs to the signed-out account's game.
        gameDraftRepository.clear()
        playlistRepository.clear()
    }

    /** The server's new ranking-star total after a solve, without another profile request. */
    fun updateStars(totalStars: Int) {
        _userProfile.update { it?.copy(stars = totalStars) }
    }

    suspend fun refreshProfile() {
        refreshSession()
    }
}