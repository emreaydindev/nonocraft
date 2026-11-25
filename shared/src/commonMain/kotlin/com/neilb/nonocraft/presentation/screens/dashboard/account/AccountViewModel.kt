package com.neilb.nonocraft.presentation.screens.dashboard.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AccountUiState(
    val isGuest: Boolean = false,
    val username: String = "",
    /** The user's own bio; null shows the UI's localized placeholder. */
    val bio: String? = null,
    val avatarUrl: String? = null,
    /** Active Pro entitlement: the banner reads "You're Pro" instead of the upsell. */
    val isPro: Boolean = false,
    // TODO: solvedCount/followers/following -> GetUserStats use case gelince eklenecek
)

class AccountViewModel(
    private val tokenManager: TokenManager,
    sessionManager: SessionManager,
    observeEntitlement: ObserveEntitlement,
) : ViewModel() {

    val uiState: StateFlow<AccountUiState> = combine(sessionManager.userProfile, observeEntitlement.isPro) { profile, isPro ->
            if (profile != null) {
                AccountUiState(
                    isGuest = false,
                    username = "@${profile.username}",
                    bio = profile.bio?.takeIf { it.isNotBlank() },
                    avatarUrl = profile.avatarPuzzleId,
                    isPro = isPro,
                )
            } else {
                AccountUiState(isGuest = tokenManager.isGuest, isPro = isPro)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AccountUiState(isGuest = tokenManager.isGuest)
        )
}