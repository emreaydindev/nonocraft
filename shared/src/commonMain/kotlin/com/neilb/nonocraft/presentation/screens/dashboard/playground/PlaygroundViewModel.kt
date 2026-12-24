package com.neilb.nonocraft.presentation.screens.dashboard.playground

import kotlinx.coroutines.coroutineScope
import com.neilb.nonocraft.data.session.ReloadSignal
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
    reload: ReloadSignal = ReloadSignal(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaygroundUiState(today = time.localDate()))
    val uiState: StateFlow<PlaygroundUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null
    private var dailyJob: Job? = null
    /** The wallet streak the strip was last loaded for; a change (a daily solved) reloads it. */
    private var dailyLoadedFor: Int? = null
    private var accountId: String? = null

    init {
        viewModelScope.launch { reload.events.collect { refresh() } }
        observeUser()
        observeWalletAndTick()
        loadWallet()
        loadDaily()
        observeCampaign()
        loadCampaign()
        observeDraft()
        watchForNewDay()
    }

    fun onEvent(event: PlaygroundUiEvent) {
        when (event) {
            PlaygroundUiEvent.Refresh -> refresh()
        }
    }

    private fun observeUser() {
        viewModelScope.launch {
            sessionManager.userProfile.collect { user ->
                // A guest's silent account may arrive after home opened: its stars, wallet and level load then.
                val isNewAccount = user != null && accountId != null && accountId != user.id
                if (user != null || accountId == null) accountId = user?.id ?: NO_ACCOUNT
                _uiState.update {
                    it.copy(
                        isGuest = tokenManager.isGuest,
                        userSection = when {
                            user != null -> SectionState.Success(user)
                            tokenManager.isGuest -> SectionState.Success(GUEST_USER)
                            else -> SectionState.Loading
                        },
                    )
                }
                if (isNewAccount) {
                    loadWallet()
                    loadCampaign()
                    loadDaily()
                }
            }
        }
    }

    private fun refresh() {
        viewModelScope.launch { reloadAll() }
    }

    /** Everything on home again; returns when it is all there (pull to refresh). */
    suspend fun reloadAll() = coroutineScope {
        startDay(time.localDate())
        loadDaily()
        if (tokenManager.isLoggedIn) {
            launch { getWallet() }
            launch { getCampaignProgress() }
            // Offline the last known profile stays: the same one coming back later would not be news to the screen.
            if (!sessionManager.refreshSession() && sessionManager.userProfile.value == null) {
                _uiState.update { it.copy(userSection = SectionState.Error(ErrorCode.UNKNOWN)) }
            }
        }
        dailyJob?.join()
    }

    /** Home left open past midnight: the card, the strip and the wallet (streak, freezes) move to the new day. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun watchForNewDay() {
        viewModelScope.launch {
            _uiState.subscriptionCount.map { it > 0 }.distinctUntilChanged().collectLatest { isShown ->
                while (isShown) {
                    delay(DAY_CHECK)
                    if (time.localDate() != _uiState.value.today) refresh()
                }
            }
        }
    }

    /** Yesterday's "solved" must not show on the new daily, also when the reload fails offline. */
    private fun startDay(date: String) {
        _uiState.update { if (it.today == date) it else it.copy(today = date, isDailySolved = false, isDailyLoading = true) }
    }

    private fun loadWallet() {
        if (!tokenManager.isLoggedIn) return
        viewModelScope.launch { getWallet() }
    }

    /** Without any account (offline first launch) there is no server progress: level 1. */
    private fun loadCampaign() {
        if (!tokenManager.isLoggedIn) {
            _uiState.update { it.copy(currentLevelNumber = 1, currentLevelSize = null, isCampaignFinished = false) }
            return
        }
        viewModelScope.launch { getCampaignProgress() }
    }

    /** A win reloads the shared progress, so home moves on without its own request. */
    private fun observeCampaign() {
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
            // A slow answer never hides the Play button for long.
            val patience = launch {
                delay(DAILY_PATIENCE)
                _uiState.update { it.copy(isDailyLoading = false) }
            }
            val days = getDailyDays(STRIP_DAYS).data
            patience.cancel()
            if (days == null) {
                _uiState.update { it.copy(isDailyLoading = false) }
                return@launch
            }
            _uiState.update { state ->
                state.copy(
                    isDailyLoading = false,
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
        val DAY_CHECK = 15.seconds
        val DAILY_PATIENCE = 3.seconds
        const val NO_ACCOUNT = ""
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
