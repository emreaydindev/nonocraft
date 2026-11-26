package com.neilb.nonocraft.presentation.screens.gameplay

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.AppScope
import com.neilb.nonocraft.common.Constants.Economy
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.use_case.daily.GetDailyPuzzle
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.engine.Generator
import com.neilb.nonocraft.domain.engine.HintFinder
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.model.AdRewardStatus
import com.neilb.nonocraft.domain.model.Clue
import com.neilb.nonocraft.domain.use_case.monetization.AfterWinDismissed
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.domain.use_case.monetization.WatchRewardedAd
import kotlinx.coroutines.flow.combine
import com.neilb.nonocraft.domain.model.EconomyRules
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.PlaySession
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.use_case.economy.AbandonPlaySession
import com.neilb.nonocraft.domain.use_case.economy.CompletePlaySession
import com.neilb.nonocraft.domain.use_case.economy.FailPlaySession
import com.neilb.nonocraft.domain.use_case.economy.GetWallet
import com.neilb.nonocraft.domain.use_case.economy.ObserveWallet
import com.neilb.nonocraft.domain.use_case.economy.RevivePlaySession
import com.neilb.nonocraft.domain.use_case.economy.StartPlaySession
import com.neilb.nonocraft.domain.use_case.economy.UseSessionHint
import com.neilb.nonocraft.domain.use_case.puzzle.GetPuzzle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.repository.GameDraftRepository
import com.neilb.nonocraft.domain.use_case.campaign.GetCampaignProgress
import com.neilb.nonocraft.domain.use_case.campaign.ObserveCampaignProgress
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

sealed class GameEvent {
    data object PlayCorrectSound : GameEvent()
    data object PlayErrorSound : GameEvent()
    data object PlayVictoryAnimation : GameEvent()
    data object TriggerErrorHaptic : GameEvent()
    data object TriggerTickHaptic : GameEvent()

    /** A heart came back; announce it. */
    data object Revived : GameEvent()

    /** A hint filled ([value] > 0) or crossed ([value] == 0) this cell; announce it. */
    data class HintRevealed(val row: Int, val col: Int, val value: Int) : GameEvent()

    /** The win's 1–3 star rating is known (local first, then the server's); announce it once. */
    data class Rated(val rating: Int) : GameEvent()

    /** A rewarded ad paid out (or was verified with nothing to add: [atCap]); announce it. */
    data class AdRewarded(val kind: AdRewardKind, val atCap: Boolean = false) : GameEvent()

    /** The first win on this install was dismissed; iOS asks for App Tracking Transparency now. */
    data object FirstWinDismissed : GameEvent()
}

/** Where the game is. The native screens show the matching sheet or dialog. */
enum class GamePhase {
    LOADING,

    /** The puzzle couldn't load or the session couldn't start; see [GameUiState.error]. */
    ERROR,

    /** A free player at 0 crystals tried to start an online puzzle (0-crystal sheet). */
    NO_CRYSTALS,
    PLAYING,

    /** Hearts reached 0 and a revive is still possible (revive sheet; timer paused). */
    OUT_OF_HEARTS,
    FAILED,
    WON,
}

/** The win's rating. [isConfirmed] once the server answered (it decides the ranking stars). */
data class GameResult(
    val rating: Int,
    val starsEarned: Int = 0,
    val isNewBest: Boolean = false,
    val totalStars: Int? = null,
    val isConfirmed: Boolean = false,
    /** Campaign: this win finished chapter [completedChapter] (D§8). */
    val completedChapter: Int? = null,
    /** Bonus hints granted now for finishing the chapter (0 when already rewarded). */
    val chapterBonusHints: Int = 0,
)

data class GameUiState(
    val phase: GamePhase = GamePhase.LOADING,
    val error: ErrorCode? = null,
    val puzzle: Puzzle? = null,
    val rowClues: List<List<Clue>> = emptyList(),
    val colClues: List<List<Clue>> = emptyList(),
    val userGrid: List<List<Int>> = emptyList(),
    val mode: GameMode = GameMode.CLASSIC,
    /** Random generator or guest: no server, no crystals, no ranking stars, free hints, no revive. */
    val isOffline: Boolean = false,
    val isPro: Boolean = false,
    /** Hearts for this puzzle including a revive (3 / 5 Pro / 0 Hardcore). */
    val heartsTotal: Int = Economy.HEARTS_FREE,
    val mistakes: Int = 0,
    val hintsAllowed: Boolean = true,
    val hintsLeft: Int = 0,
    val unlimitedHints: Boolean = false,
    val hintsUsed: Int = 0,
    val isHintBusy: Boolean = false,
    val canRevive: Boolean = false,
    /** Free players revive with a rewarded ad; Pro revives free. */
    val reviveNeedsAd: Boolean = true,
    val isReviveBusy: Boolean = false,
    /** Rewarded ads can be offered now (free player, SDK ready, not at the daily cap). */
    val adsAvailable: Boolean = false,
    /** A rewarded ad is showing or being verified; which one. */
    val adInProgress: AdRewardKind? = null,
    /** Crystals lost by the last fail (0 or 1). */
    val crystalsLost: Int = 0,
    /** For the 0-crystal sheet: seconds until the next crystal (ticks locally). */
    val crystalRefillSecondsLeft: Long? = null,
    val result: GameResult? = null,
    /** A failed action to show (e.g. NO_HINTS opens the out-of-hints sheet); cleared by [GameViewModel.dismissActionError]. */
    val actionError: ErrorCode? = null,
    val timeElapsed: Long = 0L,
    val selectedColorIndex: Int = 1,
    val isCrossMode: Boolean = false,
    val cursorRow: Int = 0,
    val cursorCol: Int = 0,
    val isCursorVisible: Boolean = false,
    /** The campaign level number when this game is one ("level-NNN"), else null. */
    val campaignLevel: Int? = null,
    /** After a campaign win: the next open level's game id, once the server progress confirms it. */
    val nextLevelId: String? = null,
) {
    val isLoading: Boolean get() = phase == GamePhase.LOADING
    val isGameOver: Boolean get() = phase == GamePhase.FAILED
    val isVictory: Boolean get() = phase == GamePhase.WON
    val showsHearts: Boolean get() = mode != GameMode.HARDCORE
    val currentLives: Int get() = (heartsTotal - mistakes).coerceAtLeast(0)
    val hintsRemaining: Int get() = hintsLeft
    /** Colored mode is only offered for puzzles with ≥ 2 colours (D§2). */
    val colourCount: Int get() = puzzle?.let { EconomyRules.colourCount(it.grid) } ?: 0
}

class GameViewModel(
    savedStateHandle: SavedStateHandle,
    private val getPuzzle: GetPuzzle,
    private val getDailyPuzzle: GetDailyPuzzle,
    private val startPlaySession: StartPlaySession,
    private val completePlaySession: CompletePlaySession,
    private val failPlaySession: FailPlaySession,
    private val abandonPlaySession: AbandonPlaySession,
    private val revivePlaySession: RevivePlaySession,
    private val useSessionHint: UseSessionHint,
    private val getWallet: GetWallet,
    private val observeWallet: ObserveWallet,
    private val tokenManager: TokenManager,
    private val sessionManager: SessionManager,
    private val time: TimeProvider,
    private val appScope: AppScope,
    private val watchRewardedAd: WatchRewardedAd,
    private val afterWinDismissed: AfterWinDismissed,
    private val observeEntitlement: ObserveEntitlement,
    private val getCampaignProgress: GetCampaignProgress,
    private val observeCampaignProgress: ObserveCampaignProgress,
    private val gameDrafts: GameDraftRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(GameUiState())
    val state = _state.asStateFlow()

    private val _event = MutableSharedFlow<GameEvent>(extraBufferCapacity = 16)
    val event = _event.asSharedFlow()

    private var session: PlaySession? = null
    private var timerJob: Job? = null
    private var cursorHideJob: Job? = null
    private var countdownJob: Job? = null
    private var isPlaceHeld = false
    private var isPlaceBlocked = false
    private var winDismissHandled = false
    /** Cells marked by a mistake (or revealed empty by a hint): tapping them again never costs another heart. */
    private val settledEmpty = mutableSetOf<Pair<Int, Int>>()

    private val gameId: String? = savedStateHandle["gameId"]
    private val requestedMode: GameMode = GameMode.fromApi(savedStateHandle.get<String>("mode"))

    init {
        if (gameId != null) loadGame(gameId)
        else _state.update { it.copy(phase = GamePhase.ERROR, error = ErrorCode.PUZZLE_NOT_FOUND) }
        observePro()
    }

    /**
     * Buying Pro (or hints) from a sheet mid-game takes effect at once: unlimited hints, a free
     * revive and no ads. The server checks Pro again on revive and hint, so this only follows it.
     */
    private fun observePro() {
        viewModelScope.launch {
            combine(observeEntitlement.isPro, observeWallet()) { isPro, wallet -> isPro to wallet }.collect { (isPro, wallet) ->
                _state.update { cs ->
                    val online = !cs.isOffline
                    cs.copy(
                        isPro = isPro || cs.isPro,
                        reviveNeedsAd = cs.reviveNeedsAd && !isPro,
                        unlimitedHints = if (online) cs.unlimitedHints || isPro || wallet?.unlimitedHints == true else cs.unlimitedHints,
                        hintsLeft = if (online && wallet != null) wallet.hints else cs.hintsLeft,
                        adsAvailable = !isPro && watchRewardedAd.isAvailable && (wallet?.rewardedAdsLeft ?: 1) > 0,
                    )
                }
            }
        }
    }

    // region loading and sessions

    /** Retries after an error or once a crystal is back (0-crystal sheet). */
    fun retry() {
        gameId?.let(::loadGame)
    }

    private fun loadGame(id: String) {
        countdownJob?.cancel()
        _state.update { it.copy(phase = GamePhase.LOADING, error = null) }
        RANDOM_ID.matchEntire(id)?.let { match ->
            val size = match.groupValues[1].toInt().coerceIn(Economy.BOARD_MIN, Economy.BOARD_MAX_PRO)
            startOffline(randomPuzzle(id, size))
            return
        }
        val daily = DAILY_ID.matchEntire(id)?.groupValues?.get(1)
        val level = CampaignProgress.levelOf(id)
        _state.update { it.copy(campaignLevel = level, nextLevelId = null) }
        viewModelScope.launch {
            // Levels after the current one stay locked (D§8). Guests have no server progress yet.
            if (level != null && tokenManager.isLoggedIn && !tokenManager.isGuest) {
                val progress = observeCampaignProgress().value ?: getCampaignProgress().data
                if (progress != null && !progress.isUnlocked(level)) {
                    _state.update { it.copy(phase = GamePhase.ERROR, error = ErrorCode.LEVEL_LOCKED) }
                    return@launch
                }
            }
            // `daily-today` / `daily-<yyyy-MM-dd>` resolve through the daily API (local date, Pro archive).
            val result = if (daily != null) getDailyPuzzle(daily.takeUnless { it == "today" }) else getPuzzle(id)
            when (result) {
                is Resource.Success -> {
                    val puzzle = result.data!!
                    if (!tokenManager.isLoggedIn || tokenManager.isGuest) startOffline(puzzle) else startOnline(puzzle)
                }
                is Resource.Error -> _state.update { it.copy(phase = GamePhase.ERROR, error = result.error.code) }
                is Resource.Loading -> Unit
            }
        }
    }

    private suspend fun startOnline(puzzle: Puzzle) {
        val mode = modeFor(puzzle)
        when (val result = startPlaySession(puzzle.id, mode)) {
            is Resource.Success -> {
                val s = result.data!!
                session = s
                val wallet = observeWallet().value
                begin(
                    puzzle, GameUiState(
                        mode = s.mode,
                        isOffline = false,
                        isPro = s.isPro,
                        heartsTotal = s.heartsTotal,
                        hintsAllowed = s.hintsAllowed,
                        hintsLeft = wallet?.hints ?: 0,
                        unlimitedHints = wallet?.unlimitedHints ?: s.isPro,
                        canRevive = s.canRevive,
                        reviveNeedsAd = s.reviveNeedsAd,
                    )
                )
            }
            is Resource.Error -> {
                if (result.error.code == ErrorCode.NO_CRYSTALS) {
                    val isPro = observeEntitlement.isPro.value
                    _state.update {
                        it.copy(
                            phase = GamePhase.NO_CRYSTALS, mode = mode, isPro = isPro,
                            adsAvailable = !isPro && watchRewardedAd.isAvailable && (observeWallet().value?.rewardedAdsLeft ?: 1) > 0,
                        )
                    }
                    startCrystalCountdown()
                } else {
                    _state.update { it.copy(phase = GamePhase.ERROR, error = result.error.code) }
                }
            }
            is Resource.Loading -> Unit
        }
    }

    private fun startOffline(puzzle: Puzzle) {
        val mode = modeFor(puzzle)
        val isPro = observeWallet().value?.isPro ?: false
        begin(
            puzzle, GameUiState(
                mode = mode,
                isOffline = true,
                isPro = isPro,
                heartsTotal = EconomyRules.heartsFor(mode, isPro),
                hintsAllowed = mode != GameMode.HARDCORE,
                unlimitedHints = true,
                canRevive = false,
            )
        )
    }

    /** Colored needs ≥ 2 colours; otherwise the puzzle plays as Classic. */
    private fun modeFor(puzzle: Puzzle): GameMode =
        if (requestedMode == GameMode.COLORED && EconomyRules.colourCount(puzzle.grid) < 2) GameMode.CLASSIC else requestedMode

    private fun begin(puzzle: Puzzle, base: GameUiState) {
        settledEmpty.clear()
        winDismissHandled = false
        val wallet = observeWallet().value
        val isPro = observeEntitlement.isPro.value || base.isPro
        _state.value = base.copy(
            isPro = isPro,
            reviveNeedsAd = base.reviveNeedsAd && !isPro,
            adsAvailable = !isPro && watchRewardedAd.isAvailable && (wallet?.rewardedAdsLeft ?: 1) > 0,
            phase = GamePhase.PLAYING,
            puzzle = puzzle,
            userGrid = List(puzzle.size) { List(puzzle.size) { 0 } },
            rowClues = puzzle.grid.map { cluesForDisplay(it) },
            colClues = (0 until puzzle.size).map { col -> cluesForDisplay(puzzle.grid.map { it[col] }) },
            cursorRow = puzzle.size / 2,
            cursorCol = puzzle.size / 2,
            campaignLevel = gameId?.let(CampaignProgress::levelOf),
            nextLevelId = null,
        )
        startTimer()
    }

    /** Ticks the 0-crystal sheet's timer; when a crystal is back the sheet can start the game. */
    private fun startCrystalCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            if (observeWallet().value == null) getWallet()
            while (_state.value.phase == GamePhase.NO_CRYSTALS) {
                val now = time.nowMillis()
                val wallet = observeWallet().value?.settled(now)
                _state.update { it.copy(crystalRefillSecondsLeft = wallet?.secondsUntilNextCrystal(now)) }
                if (wallet != null && wallet.canStartOnlinePuzzle) {
                    retry()
                    return@launch
                }
                delay(1.seconds)
            }
        }
    }

    private fun randomPuzzle(id: String, size: Int): Puzzle = Puzzle(
        id = id,
        title = "",
        description = null,
        userId = "",
        username = null,
        size = size,
        paletteHex = listOf("#FFFFFF", "#000000"),
        grid = Generator.generate(size, time.nowMillis()),
        type = "random",
        difficulty = null,
        isPublic = false,
        likeCount = 0,
        commentCount = 0,
        playCount = 0,
        isLiked = false,
        isCompleted = false,
        createdAt = null,
        dailyDate = null,
    )

    private fun cluesForDisplay(line: List<Int>): List<Clue> = HintFinder.cluesOf(line).ifEmpty { listOf(Clue(0, 0)) }

    // endregion

    // region timer and input

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_state.value.phase == GamePhase.PLAYING) {
                delay(1000L.milliseconds)
                _state.update { if (it.phase == GamePhase.PLAYING) it.copy(timeElapsed = it.timeElapsed + 1) else it }
            }
        }
    }

    fun setAnalogFocus(isFocused: Boolean) {
        cursorHideJob?.cancel()
        if (isFocused) {
            _state.update { it.copy(isCursorVisible = true) }
        } else {
            cursorHideJob = viewModelScope.launch {
                delay(3000.milliseconds)
                _state.update { it.copy(isCursorVisible = false) }
            }
        }
    }

    fun setPlacePressed(isPressed: Boolean) {
        isPlaceHeld = isPressed
        if (isPressed) {
            isPlaceBlocked = false
            onActionPressed()
        }
    }

    fun toggleCrossMode(isCross: Boolean) { _state.update { it.copy(isCrossMode = isCross) } }
    fun selectColor(colorIndex: Int) { _state.update { it.copy(selectedColorIndex = colorIndex, isCrossMode = false) } }
    fun onActionPressed() { handleCellInteraction(_state.value.cursorRow, _state.value.cursorCol) }

    fun onCellClicked(row: Int, col: Int) {
        _state.update { it.copy(cursorRow = row, cursorCol = col) }
        handleCellInteraction(row, col)
    }

    fun moveCursor(dRow: Int, dCol: Int) {
        val cs = _state.value; val size = cs.puzzle?.size ?: return
        val nr = (cs.cursorRow + dRow).coerceIn(0, size - 1)
        val nc = (cs.cursorCol + dCol).coerceIn(0, size - 1)
        if (nr != cs.cursorRow || nc != cs.cursorCol) {
            _state.update { it.copy(cursorRow = nr, cursorCol = nc) }
            emit(GameEvent.TriggerTickHaptic)
            if (isPlaceHeld && !isPlaceBlocked) onActionPressed()
        }
    }

    private fun handleCellInteraction(row: Int, col: Int) {
        val cs = _state.value
        val puzzle = cs.puzzle ?: return
        if (cs.phase != GamePhase.PLAYING) return
        val currentGrid = cs.userGrid.map { it.toMutableList() }
        val targetValue = puzzle.grid[row][col]
        val currentValue = currentGrid[row][col]
        if (currentValue != 0 && currentValue != -1) return
        if (row to col in settledEmpty) return
        if (cs.isCrossMode) {
            currentGrid[row][col] = if (currentValue == 0) -1 else 0
            _state.update { it.copy(userGrid = currentGrid) }
            emit(GameEvent.TriggerTickHaptic)
            return
        }
        val selectedColor = cs.selectedColorIndex
        if (targetValue == selectedColor) {
            currentGrid[row][col] = selectedColor
            _state.update { it.copy(userGrid = currentGrid) }
            emit(GameEvent.PlayCorrectSound)
            checkVictory(currentGrid, puzzle.grid)
            return
        }
        // A mistake costs a heart; the cell is marked so it can't cost another.
        isPlaceBlocked = true
        currentGrid[row][col] = -1
        settledEmpty += row to col
        val mistakes = cs.mistakes + 1
        _state.update { it.copy(userGrid = currentGrid, mistakes = mistakes) }
        emit(GameEvent.TriggerErrorHaptic)
        emit(GameEvent.PlayErrorSound)
        if (EconomyRules.isOutOfHearts(cs.mode, cs.heartsTotal, mistakes)) {
            timerJob?.cancel()
            if (cs.canRevive && !cs.isOffline) _state.update { it.copy(phase = GamePhase.OUT_OF_HEARTS) }
            else fail()
        }
    }

    // endregion

    // region revive, fail, hints, win

    /** Revive sheet: +1 heart. Pro revives free; free players watch a rewarded ad first. */
    fun revive() {
        val cs = _state.value
        val s = session ?: return
        if (cs.phase != GamePhase.OUT_OF_HEARTS || cs.isReviveBusy) return
        _state.update { it.copy(isReviveBusy = true) }
        viewModelScope.launch {
            var adRef: String? = null
            if (cs.reviveNeedsAd && !cs.isPro) {
                _state.update { it.copy(adInProgress = AdRewardKind.REVIVE) }
                val ad = watchRewardedAd(AdRewardKind.REVIVE)
                _state.update { it.copy(adInProgress = null) }
                if (ad is Resource.Error) {
                    _state.update { it.copy(isReviveBusy = false, actionError = ad.error.code) }
                    return@launch
                }
                adRef = ad.data!!.ref
            }
            when (val result = revivePlaySession(s.id, adRef)) {
                is Resource.Success -> {
                    val revived = result.data!!
                    session = revived
                    _state.update {
                        it.copy(
                            phase = GamePhase.PLAYING,
                            heartsTotal = revived.heartsTotal,
                            canRevive = revived.canRevive,
                            isReviveBusy = false,
                        )
                    }
                    emit(GameEvent.Revived)
                    startTimer()
                }
                is Resource.Error -> _state.update { it.copy(isReviveBusy = false, actionError = result.error.code) }
                is Resource.Loading -> Unit
            }
        }
    }

    /** Revive sheet dismissed: the puzzle is lost. */
    fun declineRevive() {
        if (_state.value.phase == GamePhase.OUT_OF_HEARTS) fail()
    }

    private fun fail() {
        timerJob?.cancel()
        _state.update { it.copy(phase = GamePhase.FAILED, isReviveBusy = false) }
        val s = session ?: return
        session = null
        val cs = _state.value
        viewModelScope.launch {
            val result = failPlaySession(s.id, cs.timeElapsed, cs.mistakes)
            if (result is Resource.Success) _state.update { it.copy(crystalsLost = result.data!!.crystalsLost) }
        }
    }

    fun useHint() {
        val cs = _state.value
        val puzzle = cs.puzzle ?: return
        if (cs.phase != GamePhase.PLAYING || cs.isHintBusy) return
        if (!cs.hintsAllowed) {
            _state.update { it.copy(actionError = ErrorCode.HINTS_NOT_ALLOWED) }
            return
        }
        if (cs.isOffline) {
            val hint = HintFinder.next(puzzle.grid, cs.userGrid) ?: return
            applyHint(hint.row, hint.col, hint.value)
            return
        }
        if (!cs.unlimitedHints && cs.hintsLeft <= 0) {
            _state.update { it.copy(actionError = ErrorCode.NO_HINTS) }
            return
        }
        val s = session ?: return
        _state.update { it.copy(isHintBusy = true) }
        viewModelScope.launch {
            when (val result = useSessionHint(s.id, cs.userGrid)) {
                is Resource.Success -> {
                    val h = result.data!!
                    _state.update { it.copy(isHintBusy = false, hintsLeft = h.hintsLeft, unlimitedHints = h.unlimited) }
                    if (_state.value.phase == GamePhase.PLAYING) applyHint(h.row, h.col, h.value)
                }
                is Resource.Error -> {
                    val code = result.error.code
                    _state.update {
                        it.copy(isHintBusy = false, actionError = code, hintsLeft = if (code == ErrorCode.NO_HINTS) 0 else it.hintsLeft)
                    }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    private fun applyHint(row: Int, col: Int, value: Int) {
        val puzzle = _state.value.puzzle ?: return
        val grid = _state.value.userGrid.map { it.toMutableList() }
        grid[row][col] = if (value > 0) value else -1
        if (value <= 0) settledEmpty += row to col
        _state.update { it.copy(userGrid = grid, hintsUsed = it.hintsUsed + 1) }
        emit(GameEvent.HintRevealed(row, col, value))
        emit(GameEvent.PlayCorrectSound)
        checkVictory(grid, puzzle.grid)
    }

    fun dismissActionError() {
        _state.update { it.copy(actionError = null) }
    }

    /** Out-of-hints sheet: a rewarded ad for +1 hint (D§1: offered only at 0). */
    fun watchAdForHint() = watchAd(AdRewardKind.HINT)

    /** 0-crystal sheet: a rewarded ad for +1 crystal; the game then starts by itself. */
    fun watchAdForCrystal() = watchAd(AdRewardKind.CRYSTAL)

    private fun watchAd(kind: AdRewardKind) {
        if (_state.value.adInProgress != null) return
        _state.update { it.copy(adInProgress = kind) }
        viewModelScope.launch {
            val result = watchRewardedAd(kind)
            _state.update { it.copy(adInProgress = null) }
            when (result) {
                is Resource.Success -> {
                    val reward = result.data!!
                    emit(GameEvent.AdRewarded(kind, atCap = reward.status == AdRewardStatus.AT_CAP))
                    if (kind == AdRewardKind.HINT) {
                        reward.wallet?.let { w -> _state.update { it.copy(hintsLeft = w.hints) } }
                        dismissActionError()
                    }
                    // The 0-crystal countdown sees the new wallet and retries the start.
                }
                is Resource.Error -> _state.update { it.copy(actionError = result.error.code) }
                is Resource.Loading -> Unit
            }
        }
    }

    /**
     * The win dialog was closed. May show an interstitial (D§11: every 3rd win, ≥ 4 min apart,
     * never first session, dailies or Pro), then tells iOS about the first win (ATT prompt).
     */
    fun onWinDismissed() {
        val cs = _state.value
        if (cs.phase != GamePhase.WON || winDismissHandled) return
        winDismissHandled = true
        val puzzle = cs.puzzle
        val isDaily = puzzle?.dailyDate != null || puzzle?.type == "daily"
        appScope.scope.launch {
            val wins = afterWinDismissed(isDaily)
            if (wins == 1) emit(GameEvent.FirstWinDismissed)
        }
    }

    private fun checkVictory(userGrid: List<List<Int>>, puzzleGrid: List<List<Int>>) {
        for (i in puzzleGrid.indices) for (j in puzzleGrid[i].indices) {
            if (puzzleGrid[i][j] > 0 && userGrid[i][j] != puzzleGrid[i][j]) return
        }
        timerJob?.cancel()
        val cs = _state.value
        val localRating = EconomyRules.rating(cs.mode, cs.mistakes, cs.hintsUsed)
        _state.update { it.copy(phase = GamePhase.WON, result = GameResult(rating = localRating, isConfirmed = cs.isOffline)) }
        gameId?.let(gameDrafts::clear)
        emit(GameEvent.PlayVictoryAnimation)
        val s = session
        if (s == null) {
            emit(GameEvent.Rated(localRating))
            return
        }
        session = null
        viewModelScope.launch {
            when (val result = completePlaySession(s.id, cs.timeElapsed, cs.mistakes)) {
                is Resource.Success -> {
                    val r = result.data!!
                    _state.update {
                        it.copy(
                            result = GameResult(
                                r.rating, r.starsEarned, r.isNewBest, r.totalStars, isConfirmed = true,
                                completedChapter = r.campaign?.takeIf { c -> c.isChapterCompleted }?.chapter,
                                chapterBonusHints = r.campaign?.chapterBonusHints ?: 0,
                            ),
                        )
                    }
                    sessionManager.updateStars(r.totalStars)
                    // The chapter bonus hint lands in the wallet on the server; reload it for home and the HUD.
                    if ((r.campaign?.chapterBonusHints ?: 0) > 0) getWallet()
                    emit(GameEvent.Rated(r.rating))
                    offerNextLevel()
                }
                // The solve stands on screen; the server just didn't count it (offline, rejected time).
                is Resource.Error -> emit(GameEvent.Rated(localRating))
                is Resource.Loading -> Unit
            }
        }
    }

    /** A campaign win: reload the progress (home follows it) and offer the next open level. */
    private suspend fun offerNextLevel() {
        val level = _state.value.campaignLevel ?: return
        val next = getCampaignProgress().data?.nextLevelAfter(level) ?: return
        _state.update { it.copy(nextLevelId = CampaignProgress.puzzleIdOf(next)) }
    }

    // endregion

    /** Leaving mid-game: quitting costs nothing, but leaving the revive sheet counts as a fail. */
    override fun onCleared() {
        val s = session ?: return
        session = null
        val cs = _state.value
        appScope.scope.launch {
            if (cs.phase == GamePhase.OUT_OF_HEARTS) failPlaySession(s.id, cs.timeElapsed, cs.mistakes)
            else abandonPlaySession(s.id)
        }
    }

    private fun emit(event: GameEvent) {
        _event.tryEmit(event)
    }

    private companion object {
        /** Offline random generator ids: `random-<size>`. */
        val RANDOM_ID = Regex("random-(\\d+)")
        /** Daily ids: `daily-today` or `daily-<yyyy-MM-dd>` (the player's local date). */
        val DAILY_ID = Regex("daily-(today|\\d{4}-\\d{2}-\\d{2})")
    }
}
