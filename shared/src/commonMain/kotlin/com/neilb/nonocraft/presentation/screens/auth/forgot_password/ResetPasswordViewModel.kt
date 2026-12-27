package com.neilb.nonocraft.presentation.screens.auth.forgot_password

import com.neilb.nonocraft.domain.use_case.auth.ForgotPassword
import kotlinx.coroutines.delay
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.use_case.auth.ResetPassword
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ResetPasswordUiState(
    val isLoading: Boolean = false,
    val isSuccess: Boolean = false,
    val error: ErrorCode? = null,
    /** Seconds until "Send a new code" works again. */
    val resendInSeconds: Int = 0,
    val isResending: Boolean = false,
    /** A new code went out just now. */
    val wasResent: Boolean = false,
) {
    val canResend: Boolean get() = resendInSeconds == 0 && !isResending && !isLoading
}

class ResetPasswordViewModel(
    private val resetPasswordUseCase: ResetPassword,
    private val forgotPassword: ForgotPassword,
) : ViewModel() {

    private val _state = MutableStateFlow(ResetPasswordUiState())
    val state: StateFlow<ResetPasswordUiState> = _state.asStateFlow()

    init {
        // The code that led here was mailed a moment ago.
        startCountdown()
    }

    /** Mails a new code to [email]; the one before it stops working. */
    fun resend(email: String) {
        if (!_state.value.canResend) return
        _state.update { it.copy(isResending = true, wasResent = false, error = null) }
        viewModelScope.launch {
            val result = forgotPassword(email)
            _state.update { it.copy(isResending = false, wasResent = result is Resource.Success, error = (result as? Resource.Error)?.error?.code) }
            startCountdown()
        }
    }

    private fun startCountdown() {
        _state.update { it.copy(resendInSeconds = RESEND_SECONDS) }
        viewModelScope.launch {
            while (_state.value.resendInSeconds > 0) {
                delay(1_000)
                _state.update { it.copy(resendInSeconds = it.resendInSeconds - 1) }
            }
        }
    }

    private companion object {
        const val RESEND_SECONDS = 60
    }

    fun resetPassword(email: String, code: String, password: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = resetPasswordUseCase(email, code, password)) {
                is Resource.Success -> {
                    _state.update { it.copy(isLoading = false, isSuccess = true) }
                }
                is Resource.Error -> {
                    _state.update { it.copy(isLoading = false, error = result.error.code) }
                }
                is Resource.Loading -> { /* already handled */ }
            }
        }
    }
}