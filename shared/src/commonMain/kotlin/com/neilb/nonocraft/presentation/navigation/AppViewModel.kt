package com.neilb.nonocraft.presentation.navigation

import com.neilb.nonocraft.data.remote.maintenanceAnswers
import com.neilb.nonocraft.data.session.ReloadSignal
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.ShareLinks
import com.neilb.nonocraft.data.local.SharedLinkStore
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.use_case.puzzle.GetPuzzle
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.use_case.analytics.TrackEvent
import com.neilb.nonocraft.domain.use_case.analytics.AnalyticsChoice
import com.neilb.nonocraft.domain.use_case.monetization.StartAds
import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.use_case.settings.ObservePreferences
import com.neilb.nonocraft.domain.use_case.settings.ObserveAppearance
import com.neilb.nonocraft.domain.model.Appearance
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.domain.model.AppGate
import com.neilb.nonocraft.domain.use_case.config.DismissUpdatePrompt
import com.neilb.nonocraft.domain.use_case.config.GetAppGate
import com.neilb.nonocraft.domain.use_case.config.RefreshRemoteConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import com.neilb.nonocraft.domain.use_case.notification.CompletePushPrompt
import com.neilb.nonocraft.domain.use_case.notification.ObservePushPrompt
import com.neilb.nonocraft.domain.use_case.notification.SyncPushToken
import com.neilb.nonocraft.domain.use_case.offline.KeepOfflineInSync
import com.neilb.nonocraft.domain.platform.NetworkMonitor

class AppViewModel(
    private val tokenManager: TokenManager,
    private val sessionManager: SessionManager,
    private val startAds: StartAds,
    observePreferences: ObservePreferences,
    private val sharedLinks: SharedLinkStore,
    private val getPuzzle: GetPuzzle,
    private val keepOfflineInSync: KeepOfflineInSync,
    private val refreshRemoteConfig: RefreshRemoteConfig,
    private val getAppGate: GetAppGate,
    private val dismissUpdatePrompt: DismissUpdatePrompt,
    private val time: TimeProvider,
    private val syncPushToken: SyncPushToken,
    observePushPrompt: ObservePushPrompt,
    private val completePushPrompt: CompletePushPrompt,
    observeAppearance: ObserveAppearance,
    private val networkMonitor: NetworkMonitor,
    private val track: TrackEvent,
    private val analyticsChoice: AnalyticsChoice,
    private val reload: ReloadSignal = ReloadSignal(),
) : ViewModel() {
    /** No connection: the root shows a slim banner (downloaded and random puzzles still work). */
    val isOffline: StateFlow<Boolean> = networkMonitor.isOnline
        .map { !it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, !networkMonitor.isOnline.value)

    /** A signed-in player's session ended on the server: show "session expired", then sign-in. */
    val sessionExpired: StateFlow<Boolean> = sessionManager.sessionExpired

    fun onSessionExpiredHandled() = sessionManager.acknowledgeSessionExpired()

    /** Theme and launcher icon in effect (a Pro choice falls back to the default without Pro). */
    val appearance: StateFlow<Appearance> = observeAppearance(viewModelScope)

    /**
     * Shown over every screen: force update and maintenance block the app, "update available" is a
     * dismissible prompt. Starts from the cached config (an offline launch below the minimum stays blocked).
     * The platform's root overlay calls [checkRemoteConfig] at launch and on every return to the foreground.
     */
    private val _gateState = MutableStateFlow(AppGateState(getAppGate()))
    val gateState: StateFlow<AppGateState> = _gateState.asStateFlow()

    private var lastConfigCheckMillis = 0L

    /**
     * Fetches `/config` and updates [gate]. Called at launch and whenever the app comes back to the
     * foreground; [force] skips the throttle (retry, launch). A failed request keeps the current gate.
     */
    fun checkRemoteConfig(force: Boolean = false) {
        val now = time.nowMillis()
        // Back after a while: what is on screen is old.
        if (offlineSyncStarted && !force && now - lastReloadMillis >= RELOAD_AFTER_MS) viewModelScope.launch { reloadEverything() }
        val current = _gateState.value
        if (current.isChecking) return
        if (!force && !current.gate.isBlocking && lastConfigCheckMillis != 0L && now - lastConfigCheckMillis < CONFIG_THROTTLE_MS) return
        lastConfigCheckMillis = now
        _gateState.update { it.copy(isChecking = true) }
        viewModelScope.launch {
            val result = refreshRemoteConfig()
            _gateState.update {
                AppGateState(gate = if (result is Resource.Success) getAppGate(result.data!!) else it.gate, isChecking = false)
            }
        }
    }

    /** "Later" on the update-available prompt. */
    fun dismissUpdate() {
        val current = _gateState.value.gate as? AppGate.UpdateAvailable ?: return
        dismissUpdatePrompt(current.latestVersion)
        _gateState.update { it.copy(gate = AppGate.Open) }
    }

    /** On-device settings that apply app-wide (neon effects on backgrounds, vibration outside the game). */
    val preferences: StateFlow<AppPreferences> = observePreferences()

    /** A guest bought Pro: the dashboard offers to link an account once (D§12). */
    val linkAccountPrompt: StateFlow<Boolean> = sessionManager.linkAccountPrompt

    private var offlineSyncStarted = false

    /**
     * Once per launch: UMP consent on first launch, then the ads SDK (no ads for Pro). Offline results
     * sync and Pro's level bundle refreshes from now on whenever the connection comes back (D§6).
     */
    fun onAppStarted() {
        startAds()
        if (offlineSyncStarted) return
        offlineSyncStarted = true
        viewModelScope.launch { keepOfflineInSync() }
        viewModelScope.launch { maintenanceAnswers.collect { if (!_gateState.value.gate.isBlocking) checkRemoteConfig(force = true) } }
        viewModelScope.launch {
            var wasOffline = !networkMonitor.isOnline.value
            networkMonitor.isOnline.collect { online ->
                if (online && wasOffline) reloadEverything()
                wasOffline = !online
            }
        }
        // A 401 no refresh could fix, from any request: re-sign the guest or send the player to sign-in.
        viewModelScope.launch { tokenManager.sessionRejected.collect { sessionManager.onSessionRejected() } }
        // Every account this install signs into gets the device's push token (guests too).
        viewModelScope.launch {
            sessionManager.userProfile.map { it?.id }.distinctUntilChanged().collect { syncPushToken(it) }
        }
    }

    /** The first daily is solved and notifications were never asked for: the native side asks now (D§7). */
    val pushPrompt: StateFlow<Boolean> = observePushPrompt()

    /** The permission dialog closed (or wasn't needed); registers the token if it was allowed. */
    fun onPushPromptHandled() {
        completePushPrompt()
        syncPush()
    }

    /** Back in the foreground, after a token refresh or a permission change in system settings. */
    fun syncPush() {
        viewModelScope.launch { syncPushToken(sessionManager.userProfile.value?.id) }
    }

    /** The account first (a launch without internet may not have one yet), then every open screen. */
    private suspend fun reloadEverything() {
        lastReloadMillis = time.nowMillis()
        if (tokenManager.isLoggedIn) sessionManager.refreshSession()
        else if (tokenManager.hasChosenGuestMode) sessionManager.ensureGuestSession()
        reload.fire()
    }

    private var lastReloadMillis = time.nowMillis()

    val hasSeenTutorial: Boolean
        get() = tokenManager.hasSeenTutorial

    fun completeOnboarding() {
        tokenManager.hasCompletedOnboarding = true
        track(AnalyticsEvent.IntroFinished)
    }

    /**
     * The law here wants a yes before usage statistics (D§18): the root asks once the player is past the
     * intro, but never over the tutorial or a game.
     */
    val analyticsQuestion: StateFlow<Boolean> = analyticsChoice.needsAnswer

    fun answerAnalyticsQuestion(isAllowed: Boolean) = analyticsChoice(isAllowed)

    /** The app was opened by tapping the daily reminder. */
    fun onReminderOpened() = track(AnalyticsEvent.ReminderOpened)

    fun completeTutorial(isSkipped: Boolean) {
        // Watching it again from the app isn't a start.
        if (!tokenManager.hasSeenTutorial) track(if (isSkipped) AnalyticsEvent.TutorialSkipped else AnalyticsEvent.TutorialFinished)
        tokenManager.hasSeenTutorial = true
    }

    /** "Play as guest": the silent guest account usually exists already (splash); after a sign-out it is made here. */
    fun enterGuestMode() {
        tokenManager.setGuestMode()
        viewModelScope.launch { sessionManager.ensureGuestSession() }
    }

    fun dismissLinkAccountPrompt() = sessionManager.dismissLinkAccountPrompt()

    /** A puzzle opened from a share link; see [SharedPuzzleState]. */
    val sharedPuzzle: StateFlow<SharedPuzzleState> = sharedLinks.state.asStateFlow()

    /**
     * A URL the app was opened with (universal / App Link or `nonocraft://`). Returns false when it is
     * not a share link, so the platform can pass it on (e.g. to Google sign-in).
     */
    fun openLink(url: String): Boolean {
        val id = ShareLinks.puzzleIdFrom(url) ?: return false
        sharedLinks.state.value = SharedPuzzleState(pendingId = id)
        return true
    }

    /** Called once the player is in the app: loads the waiting link's puzzle. */
    fun resolveSharedPuzzle() {
        val current = sharedLinks.state.value
        val id = current.pendingId ?: return
        if (current.isLoading) return
        sharedLinks.state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = getPuzzle(id)
            sharedLinks.state.update { state ->
                // A newer link replaced this one meanwhile.
                if (state.pendingId != id) return@update state
                when (result) {
                    is Resource.Success -> SharedPuzzleState(ready = SharedPuzzle(id, result.data!!.grid))
                    is Resource.Error -> SharedPuzzleState(error = result.error.code)
                    is Resource.Loading -> state
                }
            }
        }
    }

    /** The mode sheet took the puzzle (or the player closed the error). */
    fun clearSharedPuzzle() {
        sharedLinks.state.value = SharedPuzzleState()
    }

    private companion object {
        /** Foreground checks at most this often while nothing blocks the app. */
        const val CONFIG_THROTTLE_MS = 5 * 60_000L
        const val RELOAD_AFTER_MS = 2 * 60_000L
    }
}

/** [gate] plus whether a `/config` request is running (the maintenance retry button shows progress). */
data class AppGateState(val gate: AppGate, val isChecking: Boolean = false)
