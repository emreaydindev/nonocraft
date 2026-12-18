package com.neilb.nonocraft.presentation.screens.auth.verify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.use_case.auth.SendVerificationCode
import com.neilb.nonocraft.domain.use_case.auth.VerifyEmailCode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EmailVerificationUiState(
    /** Where the code went; null until the first send answers. */
    val email: String? = null,
    val code: String = "",
    val isSending: Boolean = false,
    val isVerifying: Boolean = false,
    /** A code is on its way (the field is shown). */
    val codeSent: Boolean = false,
    /** Seconds until "Send a new code" works again. */
    val resendInSeconds: Int = 0,
    val error: ErrorCode? = null,
    /** Done: the caller closes the sheet and retries Publish/Comment. */
    val isVerified: Boolean = false,
) {
    val canResend: Boolean get() = !isSending && resendInSeconds == 0 && !isVerified
    val canSubmit: Boolean get() = code.length == VerifyEmailCode.CODE_LENGTH && !isVerifying && !isVerified
}

/**
 * The inline 6-digit code sheet shown the first time a user publishes or comments (D§12). [start]
 * mails a code; typing the sixth digit (or one-time-code autofill) checks it at once.
 */
class EmailVerificationViewModel(
    private val sendCode: SendVerificationCode,
    private val verifyCode: VerifyEmailCode,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(EmailVerificationUiState(email = sessionManager.userProfile.value?.email))
    val state: StateFlow<EmailVerificationUiState> = _state.asStateFlow()

    private var countdown: Job? = null

    /** Called when the sheet appears; sends the first code once (a reopened sheet keeps its code). */
    fun start() {
        val s = _state.value
        if (s.codeSent || s.isSending || s.isVerified) return
        send()
    }

    fun resend() {
        if (_state.value.canResend) send()
    }

    fun onCodeChange(value: String) {
        val digits = value.filter(Char::isDigit).take(VerifyEmailCode.CODE_LENGTH)
        if (digits == _state.value.code) return
        _state.update { it.copy(code = digits, error = null) }
        if (digits.length == VerifyEmailCode.CODE_LENGTH) submit()
    }

    fun submit() {
        val s = _state.value
        if (!s.canSubmit) return
        _state.update { it.copy(isVerifying = true, error = null) }
        viewModelScope.launch {
            when (val result = verifyCode(s.code)) {
                is Resource.Success -> if (result.data == true) verified() else {
                    _state.update { it.copy(isVerifying = false, error = ErrorCode.INVALID_CODE) }
                }
                // A wrong code clears the field so the next try (or autofill) starts fresh.
                is Resource.Error -> _state.update { it.copy(isVerifying = false, code = "", error = result.error.code) }
                is Resource.Loading -> Unit
            }
        }
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    private fun send() {
        _state.update { it.copy(isSending = true, error = null) }
        viewModelScope.launch {
            when (val result = sendCode()) {
                is Resource.Success -> {
                    val sent = result.data!!
                    if (sent.alreadyVerified) {
                        verified()
                    } else {
                        _state.update { it.copy(isSending = false, codeSent = true, email = sent.email ?: it.email, code = "") }
                        startCountdown(sent.resendAfterSeconds)
                    }
                }
                is Resource.Error -> {
                    // RATE_LIMITED: a code from a moment ago is still valid; show the field and wait.
                    val limited = result.error.code == ErrorCode.RATE_LIMITED
                    _state.update { it.copy(isSending = false, codeSent = it.codeSent || limited, error = result.error.code) }
                    if (limited) startCountdown(RESEND_FALLBACK_SECONDS)
                }
                is Resource.Loading -> Unit
            }
        }
    }

    private fun verified() {
        countdown?.cancel()
        sessionManager.markEmailVerified()
        _state.update { it.copy(isSending = false, isVerifying = false, isVerified = true, resendInSeconds = 0, error = null) }
    }

    private fun startCountdown(seconds: Int) {
        countdown?.cancel()
        _state.update { it.copy(resendInSeconds = seconds.coerceAtLeast(0)) }
        countdown = viewModelScope.launch {
            while (_state.value.resendInSeconds > 0) {
                delay(1_000)
                _state.update { it.copy(resendInSeconds = (it.resendInSeconds - 1).coerceAtLeast(0)) }
            }
        }
    }

    private companion object {
        const val RESEND_FALLBACK_SECONDS = 60
    }
}
