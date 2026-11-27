package com.neilb.nonocraft.presentation.screens.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.GuestOutcome
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.use_case.auth.Login
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val isLoading: Boolean = false,
    val error: ErrorCode? = null,
    val isSuccess: Boolean = false,
    /** Signed in as a guest with progress: logging in adds it to that account (D§12); the screen says so. */
    val guestHasProgress: Boolean = false,
    /** Asking "add your guest progress to this account?" before the login goes out. */
    val confirmMerge: Boolean = false,
    /** The login merged the guest's progress into the account. */
    val mergedGuest: Boolean = false,
)

class LoginViewModel(
    private val loginUseCase: Login,
    private val sessionManager: SessionManager,
    observeEntitlement: ObserveEntitlement,
) : ViewModel() {

    private val _state = MutableStateFlow(
        LoginUiState(guestHasProgress = sessionManager.userProfile.value.hasGuestProgress(observeEntitlement.isPro.value))
    )
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    init {
        // A guest's profile may predate a purchase or a win (it loads at launch): Pro counts at once,
        // and a fresh profile brings the solved counts.
        viewModelScope.launch {
            combine(sessionManager.userProfile, observeEntitlement.isPro) { user, pro -> user.hasGuestProgress(pro) }
                .collect { has -> _state.update { it.copy(guestHasProgress = has) } }
        }
        if (sessionManager.userProfile.value?.isAnonymous == true) viewModelScope.launch { sessionManager.refreshSession() }
    }

    private var pending: Pair<String, String>? = null

    fun login(email: String, password: String) {
        if (_state.value.isLoading) return
        if (_state.value.guestHasProgress) {
            pending = email to password
            _state.update { it.copy(confirmMerge = true, error = null) }
            return
        }
        send(email, password)
    }

    fun confirmMerge() {
        val (email, password) = pending ?: return
        pending = null
        _state.update { it.copy(confirmMerge = false) }
        send(email, password)
    }

    fun cancelMerge() {
        pending = null
        _state.update { it.copy(confirmMerge = false) }
    }

    private fun send(email: String, password: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = loginUseCase(email, password)) {
                is Resource.Success -> {
                    sessionManager.refreshSession()
                    val merged = result.data?.guestOutcome == GuestOutcome.MERGED
                    _state.update { it.copy(isLoading = false, isSuccess = true, mergedGuest = merged) }
                }
                is Resource.Error -> {
                    _state.update { it.copy(isLoading = false, error = result.error.code) }
                }
                is Resource.Loading -> { /* already handled */ }
            }
        }
    }
}

/** A guest account that has something to lose: solved puzzles or dailies, or Pro ([isPro]: the store entitlement). */
internal fun User?.hasGuestProgress(isPro: Boolean = false): Boolean =
    this != null && isAnonymous && (solvedPuzzles + solvedDailies > 0 || isPremium || isPro)
