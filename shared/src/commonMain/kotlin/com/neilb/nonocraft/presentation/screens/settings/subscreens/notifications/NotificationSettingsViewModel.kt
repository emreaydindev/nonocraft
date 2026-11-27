package com.neilb.nonocraft.presentation.screens.settings.subscreens.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.model.NotificationPreferences
import com.neilb.nonocraft.domain.use_case.notification.GetNotificationPreferences
import com.neilb.nonocraft.domain.use_case.notification.UpdateNotificationPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotificationSettingsUiState(
    /** Null until the server answered. */
    val preferences: NotificationPreferences? = null,
    val isLoading: Boolean = false,
    /** Guests have no account to keep the switches on; the screen asks them to sign in. */
    val needsSignIn: Boolean = false,
    /** The load or the last change failed (the switch went back). */
    val error: ErrorCode? = null,
) {
    val canEdit: Boolean get() = preferences != null && !needsSignIn
}

/** Settings › Notifications: the account's push switches, saved on the server. */
class NotificationSettingsViewModel(
    private val tokenManager: TokenManager,
    private val getPreferences: GetNotificationPreferences,
    private val updatePreferences: UpdateNotificationPreferences,
) : ViewModel() {
    private val _state = MutableStateFlow(NotificationSettingsUiState())
    val state = _state.asStateFlow()

    /** The last state the server confirmed; a failed change rolls back to it. */
    private var confirmed: NotificationPreferences? = null

    init { load() }

    fun load() {
        if (!tokenManager.isLoggedIn) {
            _state.value = NotificationSettingsUiState(needsSignIn = true)
            return
        }
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = getPreferences()) {
                is Resource.Success -> {
                    confirmed = result.data
                    _state.update { it.copy(preferences = result.data, isLoading = false) }
                }
                is Resource.Error -> _state.update { it.copy(isLoading = false, error = result.error.code) }
                is Resource.Loading -> Unit
            }
        }
    }

    fun setDailyReminder(enabled: Boolean) = change { it.copy(dailyReminder = enabled) }
    fun setNewFollowers(enabled: Boolean) = change { it.copy(newFollowers = enabled) }
    fun setLikesAndComments(enabled: Boolean) = change { it.copy(likesAndComments = enabled) }
    fun setAnnouncements(enabled: Boolean) = change { it.copy(announcements = enabled) }

    fun dismissError() = _state.update { it.copy(error = null) }

    /** Flips the switch at once and saves the whole set; a failure puts the last saved set back. */
    private fun change(transform: (NotificationPreferences) -> NotificationPreferences) {
        val current = _state.value.preferences ?: return
        if (_state.value.needsSignIn) return
        val next = transform(current)
        if (next == current) return
        _state.update { it.copy(preferences = next, error = null) }
        viewModelScope.launch {
            when (val result = updatePreferences(next)) {
                is Resource.Success -> {
                    confirmed = result.data
                    // A later tap may have changed the switches meanwhile; keep what's on screen then.
                    if (_state.value.preferences == next) _state.update { it.copy(preferences = result.data) }
                }
                is Resource.Error -> _state.update { it.copy(preferences = confirmed ?: current, error = result.error.code) }
                is Resource.Loading -> Unit
            }
        }
    }
}
