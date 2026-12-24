package com.neilb.nonocraft.presentation.screens.settings

import com.neilb.nonocraft.domain.model.registeredId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import com.neilb.nonocraft.domain.use_case.notification.UnregisterPushToken
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.use_case.analytics.AnalyticsChoice
import com.neilb.nonocraft.domain.use_case.monetization.StartAds
import com.neilb.nonocraft.domain.use_case.user.DeleteAccount
import com.neilb.nonocraft.domain.use_case.user.ExportMyData
import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.model.AppIconStyle
import com.neilb.nonocraft.domain.model.AppTheme
import com.neilb.nonocraft.domain.model.Appearance
import com.neilb.nonocraft.domain.use_case.settings.ObserveAppearance
import com.neilb.nonocraft.domain.use_case.settings.SelectAppearance
import com.neilb.nonocraft.domain.use_case.settings.ObservePreferences
import com.neilb.nonocraft.domain.use_case.settings.UpdatePreferences
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val exportMyData: ExportMyData,
    private val analyticsChoice: AnalyticsChoice,
) : ViewModel() {
    /** Theme and icon choices with their Pro locks (Settings › App Theme / App Icon). */
    val appearance: StateFlow<Appearance> = observeAppearance(viewModelScope)

    /** False when [theme] is Pro and the player isn't: the screen opens the paywall. */
    fun selectTheme(theme: AppTheme): Boolean = selectAppearance.theme(theme)

    /** False when [icon] is Pro and the player isn't: the screen opens the paywall. */
    fun selectAppIcon(icon: AppIconStyle): Boolean = selectAppearance.icon(icon)

    /** Guests have no password, profile or sign-out to manage; they get a sign-in row instead. */
    val isGuest: StateFlow<Boolean> = sessionManager.userProfile
        .map { it?.registeredId() == null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, sessionManager.userProfile.value?.registeredId() == null)

    /** The on-device switches (neon, vibration, sound, music, wrong-move warning); saved as they change. */
    val preferences: StateFlow<AppPreferences> = observePreferences()

    fun setNeonEffects(enabled: Boolean) = updatePreferences { it.copy(neonEffects = enabled) }
    fun setVibration(enabled: Boolean) = updatePreferences { it.copy(vibration = enabled) }
    fun setSoundEffects(enabled: Boolean) = updatePreferences { it.copy(soundEffects = enabled) }
    fun setMusic(enabled: Boolean) = updatePreferences { it.copy(music = enabled) }
    fun setWrongMoveWarning(enabled: Boolean) = updatePreferences { it.copy(wrongMoveWarning = enabled) }

    /** "Share usage statistics" (D§18). */
    val sharesUsageData: StateFlow<Boolean> = analyticsChoice.isEnabled

    fun setSharesUsageData(enabled: Boolean) = analyticsChoice(enabled)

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

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    /** Downloads the account's data; the screen offers the file in the share sheet (GDPR/KVKK, D§16). */
    fun exportData() {
        if (_isExporting.value) return
        _isExporting.value = true
        viewModelScope.launch {
            val result = exportMyData()
            _isExporting.value = false
            when (result) {
                is Resource.Success -> _uiEvent.emit(SettingsUiEvent.ShareExport(EXPORT_FILE_NAME, result.data.orEmpty()))
                is Resource.Error -> _uiEvent.emit(SettingsUiEvent.ExportFailed(result.error.code))
                is Resource.Loading -> {}
            }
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

    private companion object {
        const val EXPORT_FILE_NAME = "nonocraft-data.json"
    }
}

sealed interface SettingsUiEvent {
    object NavigateToAuth : SettingsUiEvent
    data class ShowError(val code: ErrorCode) : SettingsUiEvent
    /** The data export is ready: save or share it as [fileName]. */
    data class ShareExport(val fileName: String, val json: String) : SettingsUiEvent
    data class ExportFailed(val code: ErrorCode) : SettingsUiEvent
}