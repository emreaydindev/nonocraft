package com.neilb.nonocraft.presentation.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.use_case.auth.AppleLogin
import com.neilb.nonocraft.domain.use_case.auth.GoogleLogin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val error: ErrorCode? = null,
    val isSuccess: Boolean = false
)

class AuthViewModel(
    private val googleLoginUseCase: GoogleLogin,
    private val appleLoginUseCase: AppleLogin,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun googleLogin(idToken: String) = socialLogin { googleLoginUseCase(idToken) }

    /** Sign in with Apple (iOS). [fullName] only comes with the first sign-in. */
    fun appleLogin(identityToken: String, fullName: String?) = socialLogin { appleLoginUseCase(identityToken, fullName) }

    private fun socialLogin(call: suspend () -> Resource<*>) {
        viewModelScope.launch {
            changeLoadingState(true)
            when (val result = call()) {
                is Resource.Success -> {
                    sessionManager.refreshSession()
                    _state.update { it.copy(isLoading = false, isSuccess = true) }
                }
                is Resource.Error -> _state.update { it.copy(isLoading = false, error = result.error.code) }
                is Resource.Loading -> {}
            }
        }
    }

    /** The screen moved on after a sign-in; a later sign-in (after logging out) reports success again. */
    fun onSuccessHandled() {
        _state.update { it.copy(isSuccess = false) }
    }

    fun changeLoadingState(loading: Boolean, error: ErrorCode? = null) {
        _state.update { it.copy(isLoading = loading, error = error) }
    }

    /** Native Google sign-in failures land here; the UI maps the code to text. */
    fun showError(code: ErrorCode = ErrorCode.GOOGLE_SIGN_IN_FAILED) {
        _state.update { it.copy(error = code) }
    }
}