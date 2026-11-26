package com.neilb.nonocraft.presentation.screens.dashboard.playground

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.domain.model.DailyDayStatus
import com.neilb.nonocraft.domain.model.Wallet
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.repository.GameDraftRepository
import com.neilb.nonocraft.domain.use_case.campaign.GetCampaignProgress
import com.neilb.nonocraft.domain.use_case.campaign.ObserveCampaignProgress
import com.neilb.nonocraft.domain.use_case.daily.GetDailyDays
import com.neilb.nonocraft.domain.use_case.economy.GetWallet
import com.neilb.nonocraft.domain.use_case.economy.ObserveWallet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PlaygroundViewModel(
    private val tokenManager: TokenManager,
    private val sessionManager: SessionManager,
    private val getWallet: GetWallet,
    private val observeWallet: ObserveWallet,
    private val time: TimeProvider,
    private val getDailyDays: GetDailyDays,
    private val getCampaignProgress: GetCampaignProgress,
    private val observeCampaignProgress: ObserveCampaignProgress,
    private val gameDrafts: GameDraftRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaygroundUiState())
    val uiState: StateFlow<PlaygroundUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null
    private var dailyJob: Job? = null
    /** The wallet streak the strip was last loaded for; a change (a daily solved) reloads it. */
    private var dailyLoadedFor: Int? = null

    init {
        observeUser()
        observeWalletAndTick()
        loadWallet()
        loadDaily()
        observeCampaign()
        loadCampaign()
        observeDraft()
    }

    fun onEvent(event: PlaygroundUiEvent) {
        when (event) {
            PlaygroundUiEvent.Refresh -> refresh()
        }
    }

    private fun observeUser() {
        if (tokenManager.isGuest) {
            _uiState.update { it.copy(isGuest = true, userSection = SectionState.Success(GUEST_USER)) }
            return
        }
        viewModelScope.launch {
            sessionManager.userProfile.collect { user ->
                _uiState.update {
                    it.copy(userSection = if (user != null) SectionState.Success(user) else SectionState.Loading)
                }
            }
        }
    }

    private fun refresh() {
        loadDaily()
        if (tokenManager.isGuest) return
        loadWallet()
        loadCampaign()
        viewModelScope.launch {
            if (!sessionManager.refreshSession()) {
                _uiState.update { it.copy(userSection = SectionState.Error(ErrorCode.UNKNOWN)) }
            }
        }
    }

    private fun loadWallet() {
        if (tokenManager.isGuest || !tokenManager.isLoggedIn) return
        viewModelScope.launch { getWallet() }
    }

    /** Guests have no server progress yet (anonymous accounts come later): they start on level 1. */
    private fun loadCampaign() {
        if (tokenManager.isGuest || !tokenManager.isLoggedIn) {
            _uiState.update { it.copy(currentLevelNumber = 1, currentLevelSize = null, isCampaignFinished = false) }
            return
        }
        viewModelScope.launch { getCampaignProgress() }
    }

    /** A win reloads the shared progress, so home moves on without its own request. */
    private fun observeCampaign() {
        if (tokenManager.isGuest || !tokenManager.isLoggedIn) return
        viewModelScope.launch {
            observeCampaignProgress().collect { progress ->
                if (progress == null) return@collect
                _uiState.update { it.applyCampaign(progress) }
            }
        }
    }

    private fun PlaygroundUiState.applyCampaign(progress: CampaignProgress) = copy(
        currentLevelNumber = progress.currentLevel ?: progress.totalLevels.takeIf { it > 0 },
        currentLevelSize = progress.currentSize,
        isCampaignFinished = progress.isFinished,
    )

    private fun observeDraft() {
        viewModelScope.launch {
            gameDrafts.draft.collect { draft -> _uiState.update { it.copy(draft = draft) } }
        }
    }

    /** The strip's week: today and the six days before, solved or missed (guests: list only). */
    private fun loadDaily() {
        dailyJob?.cancel()
        dailyJob = viewModelScope.launch {
            val days = getDailyDays(STRIP_DAYS).data ?: return@launch
            _uiState.update { state ->
                state.copy(
                    isDailySolved = days.any { it.isToday && it.isCompleted },
                    dailyStatus = days.associate { it.date to DailyDayStatus.of(it) },
                )
            }
        }
    }

    /** Mirrors the shared wallet into the state and ticks the crystal refill countdown every second. */
    private fun observeWalletAndTick() {
        viewModelScope.launch {
            observeWallet().collect { wallet ->
                tickerJob?.cancel()
                if (wallet != null) {
                    _uiState.update {
                        it.copy(streakCount = wallet.streakCount, streakFreezes = wallet.streakFreezes, streakFreezeCap = wallet.streakFreezeCap)
                    }
                    // A solved daily moves the streak: reload the strip once per change.
                    if (dailyLoadedFor != null && dailyLoadedFor != wallet.streakCount) loadDaily()
                    dailyLoadedFor = wallet.streakCount
                }
                if (wallet == null) {
                    _uiState.update { it.copy(hasWallet = false, crystalRefillSecondsLeft = null) }
                    return@collect
                }
                tickerJob = launch { tick(wallet) }
            }
        }
    }

    private suspend fun tick(wallet: Wallet) {
        var refreshed = false
        while (true) {
            val now = time.nowMillis()
            val local = wallet.settled(now)
            _uiState.update {
                it.copy(
                    hasWallet = true,
                    crystals = local.crystals,
                    crystalCap = local.crystalCap,
                    unlimitedCrystals = local.unlimitedCrystals,
                    crystalRefillSecondsLeft = local.secondsUntilNextCrystal(now),
                    hints = local.hints,
                    unlimitedHints = local.unlimitedHints,
                    isPro = local.isPro,
                )
            }
            // A crystal arrived locally: confirm with the server once (it stays authoritative).
            if (local.crystals > wallet.crystals && !refreshed) {
                refreshed = true
                getWallet()
            }
            if (local.secondsUntilNextCrystal(now) == null) return
            delay(1.seconds)
        }
    }

    private companion object {
        const val STRIP_DAYS = 7
        val GUEST_USER = User(
            id = "guest",
            email = "",
            username = "",
            bio = null,
            avatarPuzzleId = null,
            isPremium = false,
            emailVerified = false,
            stars = 0,
            streakCount = 0,
            solvedPuzzles = 0,
            solvedDailies = 0,
            followersCount = 0,
            followingCount = 0,
            postsCount = 0,
        )
    }
}
