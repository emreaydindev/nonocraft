package com.neilb.nonocraft.presentation.screens.settings

import com.neilb.nonocraft.domain.use_case.notification.UnregisterPushToken
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.use_case.monetization.StartAds
import com.neilb.nonocraft.domain.use_case.user.DeleteAccount
import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.model.AppIconStyle
import com.neilb.nonocraft.domain.model.AppTheme
import com.neilb.nonocraft.domain.model.Appearance
import com.neilb.nonocraft.domain.use_case.settings.ObserveAppearance
import com.neilb.nonocraft.domain.use_case.settings.SelectAppearance
import com.neilb.nonocraft.domain.use_case.settings.ObservePreferences
import com.neilb.nonocraft.domain.use_case.settings.UpdatePreferences
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val sessionManager: SessionManager,
    private val deleteAccountUseCase: DeleteAccount,
    private val startAds: StartAds,
    observePreferences: ObservePreferences,
    private val updatePreferences: UpdatePreferences,
    observeAppearance: ObserveAppearance,
    private val selectAppearance: SelectAppearance,
    private val unregisterPushToken: UnregisterPushToken,
) : ViewModel() {
    /** Theme and icon choices with their Pro locks (Settings › App Theme / App Icon). */
    val appearance: StateFlow<Appearance> = observeAppearance(viewModelScope)

    /** False when [theme] is Pro and the player isn't: the screen opens the paywall. */
    fun selectTheme(theme: AppTheme): Boolean = selectAppearance.theme(theme)

    /** False when [icon] is Pro and the player isn't: the screen opens the paywall. */
    fun selectAppIcon(icon: AppIconStyle): Boolean = selectAppearance.icon(icon)

    /** The on-device switches (neon, vibration, sound, music, wrong-move warning); saved as they change. */
    val preferences: StateFlow<AppPreferences> = observePreferences()

    fun setNeonEffects(enabled: Boolean) = updatePreferences { it.copy(neonEffects = enabled) }
    fun setVibration(enabled: Boolean) = updatePreferences { it.copy(vibration = enabled) }
    fun setSoundEffects(enabled: Boolean) = updatePreferences { it.copy(soundEffects = enabled) }
    fun setMusic(enabled: Boolean) = updatePreferences { it.copy(music = enabled) }
    fun setWrongMoveWarning(enabled: Boolean) = updatePreferences { it.copy(wrongMoveWarning = enabled) }

    private val _uiEvent = MutableSharedFlow<SettingsUiEvent>()
    val uiEvent = _uiEvent.asSharedFlow()

    /** UMP asks for a "Privacy options" row for players in consent regions (GDPR/KVKK). */
    val isAdPrivacyOptionsRequired: Boolean get() = startAds.isPrivacyOptionsRequired

    fun showAdPrivacyOptions() {
        viewModelScope.launch { startAds.showPrivacyOptions() }
    }

    fun logout() {
        viewModelScope.launch {
            // While still signed in: stop this account's pushes on this device.
            unregisterPushToken()
            sessionManager.clearSession()
            _uiEvent.emit(SettingsUiEvent.NavigateToAuth)
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            val result = deleteAccountUseCase()
            if (result is Resource.Success) {
                sessionManager.clearSession()
                _uiEvent.emit(SettingsUiEvent.NavigateToAuth)
            } else if (result is Resource.Error) {
                _uiEvent.emit(SettingsUiEvent.ShowError(result.error.code))
            }
        }
    }
}

sealed interface SettingsUiEvent {
    object NavigateToAuth : SettingsUiEvent
    data class ShowError(val code: ErrorCode) : SettingsUiEvent
}