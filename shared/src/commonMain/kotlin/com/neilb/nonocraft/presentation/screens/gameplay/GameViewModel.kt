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
import com.neilb.nonocraft.domain.model.PictureName
import com.neilb.nonocraft.domain.model.PictureNames
import com.neilb.nonocraft.presentation.model.unnamedTitle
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
import com.neilb.nonocraft.domain.model.GameDraft
import com.neilb.nonocraft.domain.use_case.economy.GetPlaySession
import com.neilb.nonocraft.domain.repository.GameDraftRepository
import com.neilb.nonocraft.domain.use_case.campaign.GetCampaignProgress
import com.neilb.nonocraft.domain.use_case.campaign.ObserveCampaignProgress
import com.neilb.nonocraft.domain.use_case.settings.ObservePreferences
import com.neilb.nonocraft.domain.use_case.settings.UpdatePreferences
import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.use_case.analytics.TrackEvent
import com.neilb.nonocraft.domain.model.AnalyticsGame
import com.neilb.nonocraft.domain.model.OfflineOutcome
import com.neilb.nonocraft.domain.model.OfflineResult
import com.neilb.nonocraft.domain.platform.NetworkMonitor
import com.neilb.nonocraft.domain.use_case.offline.GetDownloadedPuzzle
import com.neilb.nonocraft.domain.model.SoundEffect
import com.neilb.nonocraft.domain.use_case.offline.QueueOfflineResult
import com.neilb.nonocraft.domain.use_case.offline.RecordOfflineWin
import com.neilb.nonocraft.domain.use_case.offline.SyncOfflineResults
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

sealed class GameEvent {
    /** Play this effect (D§17). Only sent while "Sound effects" is on. */
    data class PlaySound(val effect: SoundEffect) : GameEvent()

    /** The puzzle is solved: start the win celebration (picture reveal, stars, confetti). */
    data object PlayVictoryAnimation : GameEvent()

    /** Haptics (D§17: fill, mistake, win). Only sent while "Vibration" is on. */
    data object TriggerErrorHaptic : GameEvent()
    data object TriggerTickHaptic : GameEvent()
    data object TriggerSuccessHaptic : GameEvent()

    /** Wrong-move warning (D§2, on by default): flash this cell red. Only sent while the setting is on. */
    data class MistakeFlash(val row: Int, val col: Int) : GameEvent()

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

/** A win without the server: its stars or its solve count after the sync, or it doesn't count (no account). */
enum class WinNote { STARS_LATER, SOLVED_LATER, NOT_COUNTED }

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
    /** Which clues of each row and column are finished, in the order of [rowClues] and [colClues]; drawn dimmed. */
    val rowCluesDone: List<List<Boolean>> = emptyList(),
    val colCluesDone: List<List<Boolean>> = emptyList(),
    val mode: GameMode = GameMode.CLASSIC,
    /** Random generator or guest: no server, no crystals, no ranking stars, free hints, no revive. */
    val isOffline: Boolean = false,
    /**
     * A downloaded puzzle played without the server (D§6, Pro): hearts apply, no hints or revive, and the
     * result waits in the queue until the connection is back. [isOffline] is true too.
     */
    val isQueued: Boolean = false,
    /** Started online, but the connection was gone at the end: the result waits in the queue too. */
    val isResultWaiting: Boolean = false,
    val isPro: Boolean = false,
    /** Hearts for this puzzle including a revive (3 / 5 Pro / 0 Hardcore). */
    val heartsTotal: Int = Economy.HEARTS_FREE,
    /** Extra hearts from revives inside [heartsTotal]. */
    val revivesUsed: Int = 0,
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
    /** Crystals left after the last fail; null when unknown or unlimited. */
    val crystalsLeft: Int? = null,
    /** For the 0-crystal sheet: seconds until the next crystal (ticks locally). */
    val crystalRefillSecondsLeft: Long? = null,
    val result: GameResult? = null,
    /** A failed action to show (e.g. NO_HINTS opens the out-of-hints sheet); cleared by [GameViewModel.dismissActionError]. */
    val actionError: ErrorCode? = null,
    val timeElapsed: Long = 0L,
    val selectedColorIndex: Int = 1,
    /** Colours with no cell left to fill: crossed out in the tool bar. The last one never joins them, that is the win. */
    val finishedColors: List<Int> = emptyList(),
    val isCrossMode: Boolean = false,
    val cursorRow: Int = 0,
    val cursorCol: Int = 0,
    val isCursorVisible: Boolean = false,
    /** The campaign level number when this game is one ("level-NNN"), else null. */
    val campaignLevel: Int? = null,
    /** After a campaign win: the next open level's game id, once the server progress confirms it. */
    val nextLevelId: String? = null,
    /** First zoomable board on this device: show the pinch animation until it is dismissed. */
    val showsZoomHint: Boolean = false,
) {
    /** What the picture shows, for the win dialog; null when it has no name (community, random, unnamed boards). */
    val answer: PictureName? get() = puzzle?.takeIf { it.unnamedTitle() != null }?.let { PictureNames.secretName(it.title, it.titleTr) }

    val isLoading: Boolean get() = phase == GamePhase.LOADING
    val isGameOver: Boolean get() = phase == GamePhase.FAILED
    val isVictory: Boolean get() = phase == GamePhase.WON
    val showsHearts: Boolean get() = mode != GameMode.HARDCORE
    val currentLives: Int get() = (heartsTotal - mistakes).coerceAtLeast(0)
    /** Hearts to draw: a revive refills one of the starting hearts, it doesn't add a place for another. */
    val heartsShown: Int get() = maxOf(heartsTotal - revivesUsed, currentLives)
    /** The random generator: no title, and playing without the server is normal, not "offline". */
    val isRandom: Boolean get() = puzzle?.type == "random"
    val isDaily: Boolean get() = puzzle?.dailyDate != null || puzzle?.type == "daily"
    /** What the win dialog says about a result the server hasn't counted; null when it has. */
    val winNote: WinNote? get() = when {
        phase != GamePhase.WON || isRandom -> null
        // Community puzzles earn no ranking stars (D§9), so nothing about them waits.
        isQueued || isResultWaiting -> if (campaignLevel != null || isDaily) WinNote.STARS_LATER else WinNote.SOLVED_LATER
        isOffline -> WinNote.NOT_COUNTED
        else -> null
    }
    /** The "offline" badge: a downloaded puzzle without a connection. Random and guest games don't show it. */
    val showsOfflineBadge: Boolean get() = isQueued
    /** The colours this puzzle really uses (1-based); the tool bar offers only these. */
    val usedColors: List<Int> get() = puzzle?.grid?.flatten()?.filter { it > 0 }?.distinct()?.sorted() ?: emptyList()
    val hintsRemaining: Int get() = hintsLeft
    /** Colored mode is only offered for puzzles with ≥ 2 colours (D§2). */
    val colourCount: Int get() = puzzle?.let { EconomyRules.colourCount(it.grid) } ?: 0
}

class GameViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val getPuzzle: GetPuzzle,
    private val getDailyPuzzle: GetDailyPuzzle,
    private val startPlaySession: StartPlaySession,
    private val getPlaySession: GetPlaySession,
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
    private val observePreferences: ObservePreferences,
    private val getDownloadedPuzzle: GetDownloadedPuzzle,
    private val queueOfflineResult: QueueOfflineResult,
    private val syncOfflineResults: SyncOfflineResults,
    private val recordOfflineWin: RecordOfflineWin,
    private val network: NetworkMonitor,
    private val updatePreferences: UpdatePreferences,
    private val track: TrackEvent = TrackEvent(),
) : ViewModel() {

    private val _state = MutableStateFlow(GameUiState())
    val state = _state.asStateFlow()

    private val _event = MutableSharedFlow<GameEvent>(extraBufferCapacity = 16)
    val event = _event.asSharedFlow()

    private var session: PlaySession? = null
    /** The queued game's client session id (D§6); null for every other game. */
    private var offlineSessionId: String? = null
    private var timerJob: Job? = null
    private var cursorHideJob: Job? = null
    private var countdownJob: Job? = null
    private var draftJob: Job? = null
    /** One press or drag. */
    private class Stroke {
        /** A mistake ends the stroke, so sliding on can't cost more hearts. */
        var isBlocked = false
    }

    /** The finger's stroke on the board, and the held Fill button's stroke. */
    private var touchStroke: Stroke? = null
    private var placeStroke: Stroke? = null
    /** The player made a move here (crosses the game placed itself don't count). */
    private var hasMoved = false
    private var winDismissHandled = false
    /** The last game's result on its way to the server. The next game waits for it: starting the same puzzle again would close its session. */
    private var resultJob: Job? = null
    /** Counts the games of this screen, so an answer that comes late doesn't change the next one. */
    private var gameNumber = 0
    /** An ad watched for a revive that didn't reach the server; the next try uses it instead of a second ad. */
    private var unusedReviveAd: String? = null

    private val gameId: String? = savedStateHandle["gameId"]
    private val requestedMode: GameMode = GameMode.fromApi(savedStateHandle.get<String>("mode"))

    /**
     * Opened from a resume entry (the draft's own mode wins, and a random board comes back), or this
     * game already wrote the draft before a process death. Android passes a Boolean, iOS a String.
     */
    private val resumeRequested: Boolean
        get() = savedStateHandle.get<Any?>(RESUME_KEY).let { it == true || it == "true" }

    /** The screen is on top and the app in the foreground; the timer only counts then. */
    private var isScreenActive = true

    /** The device's draft is this game's (restored, or written by a move here). */
    private var ownsDraft = false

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
            // A random board only comes back when resumed; "Play random" always makes a new one.
            val draft = gameDrafts.draft.value?.takeIf {
                resumeRequested && it.gameId == id && it.size == size && it.userGrid.size == size && it.puzzleGrid?.size == size
            }
            startOffline(randomPuzzle(id, size, draft?.puzzleGrid), draft)
            return
        }
        val daily = DAILY_ID.matchEntire(id)?.groupValues?.get(1)
        val level = CampaignProgress.levelOf(id)
        _state.update { it.copy(campaignLevel = level, nextLevelId = null) }
        // A downloaded puzzle plays from the device when there is no connection, and a game begun
        // offline continues offline (its result is already promised to the queue).
        val downloaded = downloadedCopy(id, daily)
        if (downloaded != null) {
            val draft = restorableDraft(id, downloaded)
            if (!network.isOnline.value || draft?.offlineSessionId != null) {
                startQueued(downloaded, draft)
                return
            }
        }
        viewModelScope.launch {
            resultJob?.join()
            // A result still waiting comes first: it may open this level, and starting the same puzzle again
            // would close the session it belongs to.
            if (tokenManager.isLoggedIn) syncOfflineResults()
            // Levels after the current one stay locked (D§8). Without any account (offline first launch) there is no server progress.
            if (level != null && tokenManager.isLoggedIn) {
                val progress = observeCampaignProgress().value ?: getCampaignProgress().data
                if (progress != null && !progress.isUnlocked(level)) {
                    _state.update { it.copy(phase = GamePhase.ERROR, error = ErrorCode.LEVEL_LOCKED) }
                    return@launch
                }
            }
            // `daily-today` / `daily-<yyyy-MM-dd>` resolve through the daily API (local date, Pro archive).
            val result = if (daily != null) getDailyPuzzle(daily.takeUnless { it == "today" }) else getPuzzle(id)
            if (result is Resource.Error && result.error.code == ErrorCode.NETWORK && downloaded != null) {
                startQueued(downloaded, restorableDraft(id, downloaded))
                return@launch
            }
            when (result) {
                is Resource.Success -> {
                    val puzzle = result.data!!
                    val draft = restorableDraft(id, puzzle)
                    if (!tokenManager.isLoggedIn) startOffline(puzzle, draft) else startOnline(puzzle, draft)
                }
                is Resource.Error -> _state.update { it.copy(phase = GamePhase.ERROR, error = result.error.code) }
                is Resource.Loading -> Unit
            }
        }
    }

    /** The device's copy of this game, for Pro (D§6) or to finish a game begun on it. */
    private fun downloadedCopy(id: String, daily: String?): Puzzle? {
        if (!tokenManager.isLoggedIn) return null
        val copy = (if (daily == null) getDownloadedPuzzle(id) else getDownloadedPuzzle.daily(daily.takeUnless { it == "today" } ?: time.localDate())).data?.puzzle
        val isPro = observeEntitlement.isPro.value || observeWallet().value?.isPro == true
        return copy?.takeIf { isPro || gameDrafts.draft.value?.let { d -> d.gameId == id && d.offlineSessionId != null } == true }
    }

    /**
     * The device's draft when it is this game's: same id, puzzle (a `daily-today` draft is stale the
     * next day) and size. From a resume entry it continues in its own mode; otherwise only in the
     * mode just chosen.
     */
    private fun restorableDraft(id: String, puzzle: Puzzle): GameDraft? {
        val draft = gameDrafts.draft.value ?: return null
        if (draft.gameId != id || draft.size != puzzle.size || draft.userGrid.size != puzzle.size) return null
        if (draft.puzzleId != null && draft.puzzleId != puzzle.id) return null
        if (modeFor(puzzle, draft.gameMode) != draft.gameMode) return null
        if (!resumeRequested && draft.gameMode != modeFor(puzzle, requestedMode)) return null
        return draft
    }

    private suspend fun startOnline(puzzle: Puzzle, draft: GameDraft?) {
        // A draft continues in the session it was played in, so the server's clock, revives and
        // hints still match it. If that session was closed meanwhile, the draft can't count: start over.
        if (draft != null) {
            val earlier = draft.sessionId?.let { getPlaySession(it) }
            val s = earlier?.data
            if (s != null && s.isActive && s.mode == draft.gameMode && (s.puzzleId == null || s.puzzleId == puzzle.id)) {
                beginOnline(puzzle, s, draft)
                return
            }
            val code = (earlier as? Resource.Error)?.error?.code
            if (earlier is Resource.Error && code != ErrorCode.SESSION_NOT_FOUND && code != ErrorCode.SESSION_CLOSED) {
                // Offline or a server error: keep the draft for a retry.
                _state.update { it.copy(phase = GamePhase.ERROR, error = code) }
                return
            }
            gameDrafts.clear(draft.gameId)
        }
        val mode = modeFor(puzzle, requestedMode)
        when (val result = startPlaySession(puzzle.id, mode)) {
            is Resource.Success -> beginOnline(puzzle, result.data!!, draft = null)
            is Resource.Error -> {
                val copy = downloadedCopy(puzzle.id, daily = null)
                if (result.error.code == ErrorCode.NETWORK && copy != null) {
                    startQueued(copy, draft = null)
                } else if (result.error.code == ErrorCode.NO_CRYSTALS) {
                    val isPro = observeEntitlement.isPro.value
                    _state.update {
                        it.copy(
                            phase = GamePhase.NO_CRYSTALS, mode = mode, isPro = isPro,
                            adsAvailable = !isPro && watchRewardedAd.isAvailable && (observeWallet().value?.rewardedAdsLeft ?: 1) > 0,
                        )
                    }
                    track(AnalyticsEvent.OutOfCrystals)
                    startCrystalCountdown()
                } else {
                    _state.update { it.copy(phase = GamePhase.ERROR, error = result.error.code) }
                }
            }
            is Resource.Loading -> Unit
        }
    }

    private fun beginOnline(puzzle: Puzzle, s: PlaySession, draft: GameDraft?) {
        session = s
        val wallet = observeWallet().value
        // A resumed session brings no wallet (a fresh start does); after a process death nothing loaded it yet.
        if (wallet == null) viewModelScope.launch { getWallet() }
        begin(
            puzzle, GameUiState(
                mode = s.mode,
                isOffline = false,
                isPro = s.isPro,
                heartsTotal = s.heartsTotal,
                revivesUsed = s.revivesUsed,
                hintsAllowed = s.hintsAllowed,
                hintsLeft = wallet?.hints ?: 0,
                unlimitedHints = wallet?.unlimitedHints ?: s.isPro,
                canRevive = s.canRevive,
                reviveNeedsAd = s.reviveNeedsAd,
            ),
            draft,
        )
    }

    private fun startOffline(puzzle: Puzzle, draft: GameDraft?) {
        val mode = draft?.gameMode ?: modeFor(puzzle, requestedMode)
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
            ),
            draft,
        )
    }

    /**
     * A downloaded puzzle without the server (D§6). Levels after the current one stay locked here too;
     * the server would refuse them.
     */
    @OptIn(ExperimentalUuidApi::class)
    private fun startQueued(puzzle: Puzzle, draft: GameDraft?) {
        val mode = draft?.gameMode ?: modeFor(puzzle, requestedMode)
        val wallet = observeWallet().value
        val isPro = observeEntitlement.isPro.value || wallet?.isPro == true
        val level = CampaignProgress.levelOf(puzzle.id)
        if (level != null && observeCampaignProgress().value?.isUnlocked(level) == false) {
            _state.update { it.copy(phase = GamePhase.ERROR, error = ErrorCode.LEVEL_LOCKED) }
            return
        }
        // A game begun online keeps its session, so the server closes that one.
        offlineSessionId = draft?.offlineSessionId ?: draft?.sessionId ?: Uuid.random().toString()
        begin(
            puzzle, GameUiState(
                mode = mode,
                isOffline = true,
                isQueued = true,
                isPro = isPro,
                heartsTotal = EconomyRules.heartsFor(mode, isPro),
                hintsAllowed = mode != GameMode.HARDCORE,
                unlimitedHints = false,
                canRevive = false,
                reviveNeedsAd = false,
            ),
            draft,
        )
    }

    /** Puts the queued game's result in the queue and tries to send it at once. */
    private fun queueResult(outcome: OfflineOutcome) {
        val id = offlineSessionId ?: return
        offlineSessionId = null
        queueResult(id, outcome)
        if (outcome == OfflineOutcome.WON) _state.value.let { moveOnOffline(it.campaignLevel, it.result?.rating, gameNumber) }
    }

    private fun queueResult(sessionId: String, outcome: OfflineOutcome, cs: GameUiState = _state.value) {
        val puzzle = cs.puzzle ?: return
        queueOfflineResult(
            OfflineResult(
                clientSessionId = sessionId, puzzleId = puzzle.id, mode = cs.mode.apiName, outcome = outcome.apiName,
                timeSeconds = cs.timeElapsed, mistakes = cs.mistakes, localDate = time.localDate(), playedAtMillis = time.nowMillis(),
            )
        )
        appScope.scope.launch { syncOfflineResults() }
    }

    /** A level won without the server: the campaign moves on here, and the next level is offered when it can open. */
    private fun moveOnOffline(level: Int?, rating: Int?, game: Int) {
        val next = recordOfflineWin(level ?: return, rating ?: return) ?: return
        val id = CampaignProgress.puzzleIdOf(next)
        if (game == gameNumber && downloadedCopy(id, daily = null) != null) _state.update { it.copy(nextLevelId = id) }
    }

    /** Colored needs ≥ 2 colours; otherwise the puzzle plays as Classic. */
    private fun modeFor(puzzle: Puzzle, mode: GameMode): GameMode =
        if (mode == GameMode.COLORED && EconomyRules.colourCount(puzzle.grid) < 2) GameMode.CLASSIC else mode

    /** Starts the board, from [draft] when it continues one. */
    private fun begin(puzzle: Puzzle, base: GameUiState, draft: GameDraft? = null) {
        gameNumber++
        unusedReviveAd = null
        ownsDraft = draft != null
        hasMoved = false
        touchStroke = null
        placeStroke = null
        winDismissHandled = false
        val wallet = observeWallet().value
        val isPro = observeEntitlement.isPro.value || base.isPro
        _state.value = base.copy(
            isPro = isPro,
            reviveNeedsAd = base.reviveNeedsAd && !isPro,
            adsAvailable = !isPro && watchRewardedAd.isAvailable && (wallet?.rewardedAdsLeft ?: 1) > 0,
            phase = GamePhase.PLAYING,
            puzzle = puzzle,
            userGrid = emptyList(),
            timeElapsed = draft?.timeElapsed ?: 0L,
            mistakes = draft?.mistakes ?: 0,
            hintsUsed = draft?.hintsUsed ?: 0,
            rowClues = puzzle.grid.map { cluesForDisplay(it) },
            colClues = (0 until puzzle.size).map { col -> cluesForDisplay(puzzle.grid.map { it[col] }) },
            cursorRow = puzzle.size / 2,
            cursorCol = puzzle.size / 2,
            campaignLevel = gameId?.let(CampaignProgress::levelOf),
            nextLevelId = null,
            selectedColorIndex = puzzle.grid.flatten().filter { it > 0 }.minOrNull() ?: 1,
            finishedColors = emptyList(),
            showsZoomHint = BoardViewport.isZoomable(puzzle.size) && !observePreferences().value.zoomHintSeen,
        )
        val board = (draft?.userGrid ?: List(puzzle.size) { List(puzzle.size) { 0 } }).map { it.toMutableList() }
        // Older versions let a cross stand on a cell of the picture; crosses are final now, so those open again.
        for (r in board.indices) for (c in board[r].indices) if (board[r][c] < 0 && puzzle.grid[r][c] > 0) board[r][c] = 0
        crossLeftovers(board, puzzle.grid, puzzle.grid.indices, puzzle.grid.indices)
        setBoard(board, puzzle.grid)
        reported()?.let { track(AnalyticsEvent.PuzzleStarted(it, isResumed = draft != null)) }
        // A draft saved on the revive sheet (process death) comes back to it, or fails.
        val cs = _state.value
        if (EconomyRules.isOutOfHearts(cs.mode, cs.heartsTotal, cs.mistakes)) {
            if (cs.canRevive && !cs.isOffline) _state.update { it.copy(phase = GamePhase.OUT_OF_HEARTS) } else fail()
            return
        }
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

    /** Also moves on from the picked colour once it is finished, to the next one in the tool bar with cells left. */
    private fun setBoard(board: List<List<Int>>, solution: List<List<Int>>) {
        val finished = BoardLines.finishedColors(board, solution)
        _state.update { cs ->
            val picked = cs.selectedColorIndex
            val open = cs.usedColors - finished.toSet()
            cs.copy(
                userGrid = board,
                // Empty on the winning move too: the tool bar stays as it was behind the win dialog.
                finishedColors = finished.ifEmpty { cs.finishedColors },
                selectedColorIndex = if (picked in finished) open.firstOrNull { it > picked } ?: open.firstOrNull() ?: picked else picked,
                // The same list while nothing changed, so the clues aren't drawn again for every cell.
                rowCluesDone = cs.rowClues.mapIndexed { r, clues -> BoardLines.rowCluesDone(board, solution, r, clues) }
                    .let { if (it == cs.rowCluesDone) cs.rowCluesDone else it },
                colCluesDone = cs.colClues.mapIndexed { c, clues -> BoardLines.colCluesDone(board, solution, c, clues) }
                    .let { if (it == cs.colCluesDone) cs.colCluesDone else it },
            )
        }
    }

    /** Crosses what is left in lines that are finished. */
    private fun crossLeftovers(board: List<MutableList<Int>>, solution: List<List<Int>>, rows: Iterable<Int>, cols: Iterable<Int>) {
        for ((r, c) in BoardLines.leftovers(board, solution, rows, cols)) {
            board[r][c] = -1
        }
    }

    /** The pinch animation was seen or tapped away; it doesn't come back on this device. */
    fun dismissZoomHint() {
        if (!_state.value.showsZoomHint) return
        _state.update { it.copy(showsZoomHint = false) }
        updatePreferences { it.copy(zoomHintSeen = true) }
    }

    private fun randomPuzzle(id: String, size: Int, grid: List<List<Int>>? = null): Puzzle = Puzzle(
        id = id,
        title = "",
        description = null,
        userId = "",
        username = null,
        size = size,
        paletteHex = listOf("#FFFFFF"),
        grid = grid ?: Generator.generate(size, time.nowMillis()),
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
        if (!isScreenActive || _state.value.adInProgress != null) return
        timerJob = viewModelScope.launch {
            while (_state.value.phase == GamePhase.PLAYING) {
                delay(1000L.milliseconds)
                _state.update { if (it.phase == GamePhase.PLAYING) it.copy(timeElapsed = it.timeElapsed + 1) else it }
            }
        }
    }

    /**
     * The native screen reports whether it is on top with the app in the foreground. The timer
     * only counts then (it feeds the server's time check), and going away saves the draft.
     */
    fun setScreenActive(isActive: Boolean) {
        if (isScreenActive == isActive) return
        isScreenActive = isActive
        if (!isActive) {
            timerJob?.cancel()
            saveDraft()
        } else if (_state.value.phase == GamePhase.PLAYING) {
            startTimer()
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
        placeStroke = if (isPressed) Stroke() else null
        if (isPressed) onActionPressed()
    }

    /** A finger lands on the board / leaves it. Cells touched in between belong to one stroke. */
    fun onStrokeStart() { touchStroke = Stroke() }
    fun onStrokeEnd() { touchStroke = null }

    fun toggleCrossMode(isCross: Boolean) {
        if (_state.value.isCrossMode != isCross) emit(GameEvent.PlaySound(SoundEffect.TAP))
        _state.update { it.copy(isCrossMode = isCross) }
    }

    fun selectColor(colorIndex: Int) {
        val cs = _state.value
        if (cs.selectedColorIndex != colorIndex || cs.isCrossMode) emit(GameEvent.PlaySound(SoundEffect.TAP))
        _state.update { it.copy(selectedColorIndex = colorIndex, isCrossMode = false) }
    }

    /** A colour button or its number key; a finished colour can't be picked any more. */
    fun pickColor(colorIndex: Int) {
        if (colorIndex !in _state.value.finishedColors) selectColor(colorIndex)
    }

    fun onActionPressed() { handleCellInteraction(_state.value.cursorRow, _state.value.cursorCol, placeStroke) }

    fun onCellClicked(row: Int, col: Int) {
        _state.update { it.copy(cursorRow = row, cursorCol = col) }
        handleCellInteraction(row, col, touchStroke)
    }

    /**
     * Past an edge the cursor comes back in on the other side. While the place button is held it stops there
     * instead: a run of fills must not jump across the board and cost a heart.
     */
    fun moveCursor(dRow: Int, dCol: Int) {
        val cs = _state.value; val size = cs.puzzle?.size ?: return
        fun moved(from: Int, by: Int) = if (placeStroke == null) (from + by).mod(size) else (from + by).coerceIn(0, size - 1)
        val nr = moved(cs.cursorRow, dRow)
        val nc = moved(cs.cursorCol, dCol)
        if (nr != cs.cursorRow || nc != cs.cursorCol) {
            _state.update { it.copy(cursorRow = nr, cursorCol = nc) }
            emit(GameEvent.TriggerTickHaptic)
            if (placeStroke != null) onActionPressed()
        }
    }

    /**
     * A move on one cell. Every mark is checked at once and final, a cross like a fill, so there is nothing
     * to undo; a [stroke] passes over cells that already have a mark.
     */
    private fun handleCellInteraction(row: Int, col: Int, stroke: Stroke?) {
        val cs = _state.value
        val puzzle = cs.puzzle ?: return
        if (cs.phase != GamePhase.PLAYING) return
        val currentGrid = cs.userGrid.map { it.toMutableList() }
        val targetValue = puzzle.grid[row][col]
        if (stroke?.isBlocked == true || currentGrid[row][col] != 0) return
        hasMoved = true
        if (cs.isCrossMode && targetValue == 0) {
            currentGrid[row][col] = -1
            setBoard(currentGrid, puzzle.grid) // a cross can settle which number a run belongs to
            emit(GameEvent.TriggerTickHaptic)
            emit(GameEvent.PlaySound(SoundEffect.CROSS))
            saveDraftSoon()
            return
        }
        val selectedColor = cs.selectedColorIndex
        if (!cs.isCrossMode && targetValue == selectedColor) {
            currentGrid[row][col] = selectedColor
            crossLeftovers(currentGrid, puzzle.grid, listOf(row), listOf(col))
            setBoard(currentGrid, puzzle.grid)
            // The colour just changed by itself: the rest of this drag was meant for the old one.
            if (_state.value.selectedColorIndex != selectedColor) stroke?.isBlocked = true
            emit(GameEvent.TriggerTickHaptic)
            // The win has its own sound; otherwise a finished row or column sounds different from a plain fill.
            if (!checkVictory(currentGrid, puzzle.grid)) {
                val line = GameSounds.completesLine(currentGrid, puzzle.grid, row, col)
                emit(GameEvent.PlaySound(if (line) SoundEffect.LINE_COMPLETE else SoundEffect.FILL))
            }
            saveDraftSoon()
            return
        }
        // A mistake costs a heart. A filled empty cell is crossed for good, so it can't cost another; a cell of
        // the picture (wrongly crossed, or another colour) stays open, or the picture could never be finished.
        stroke?.isBlocked = true
        currentGrid[row][col] = if (targetValue == 0) -1 else 0
        val mistakes = cs.mistakes + 1
        setBoard(currentGrid, puzzle.grid)
        _state.update { it.copy(mistakes = mistakes) }
        emit(GameEvent.MistakeFlash(row, col))
        emit(GameEvent.TriggerErrorHaptic)
        emit(GameEvent.PlaySound(SoundEffect.MISTAKE))
        saveDraft()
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
            var adRef = unusedReviveAd
            if (adRef == null && cs.reviveNeedsAd && !cs.isPro) {
                _state.update { it.copy(adInProgress = AdRewardKind.REVIVE) }
                val ad = watchRewardedAd(AdRewardKind.REVIVE)
                _state.update { it.copy(adInProgress = null) }
                if (ad is Resource.Error) {
                    _state.update { it.copy(isReviveBusy = false, actionError = ad.error.code) }
                    return@launch
                }
                adRef = ad.data!!.ref
            }
            val result = revivePlaySession(s.id, adRef)
            unusedReviveAd = adRef.takeIf { result is Resource.Error && result.error.code == ErrorCode.NETWORK }
            when (result) {
                is Resource.Success -> {
                    val revived = result.data!!
                    session = revived
                    _state.update {
                        it.copy(
                            phase = GamePhase.PLAYING,
                            heartsTotal = revived.heartsTotal,
                            revivesUsed = revived.revivesUsed,
                            canRevive = revived.canRevive,
                            isReviveBusy = false,
                        )
                    }
                    emit(GameEvent.Revived)
                    emit(GameEvent.PlaySound(SoundEffect.REVIVE))
                    startTimer()
                }
                is Resource.Error -> _state.update { it.copy(isReviveBusy = false, actionError = result.error.code) }
                is Resource.Loading -> Unit
            }
        }
    }

    /** Revive sheet dismissed: the puzzle is lost. */
    fun declineRevive() {
        val cs = _state.value
        if (cs.phase != GamePhase.OUT_OF_HEARTS) return
        if (cs.reviveNeedsAd && cs.adsAvailable) track(AnalyticsEvent.AdRefused(AdRewardKind.REVIVE.apiName))
        fail()
    }

    private fun fail() {
        timerJob?.cancel()
        reportFailed()
        _state.update { it.copy(phase = GamePhase.FAILED, isReviveBusy = false) }
        gameId?.let(gameDrafts::clear)
        ownsDraft = false
        if (_state.value.isQueued) queueResult(OfflineOutcome.FAILED)
        val s = session ?: return
        session = null
        val cs = _state.value
        val game = gameNumber
        resultJob = appScope.scope.launch {
            val result = failPlaySession(s.id, cs.timeElapsed, cs.mistakes)
            if (result is Resource.Success) {
                val failed = result.data!!
                val left = failed.wallet?.takeIf { !it.unlimitedCrystals }?.crystals
                if (game == gameNumber) _state.update { it.copy(crystalsLost = failed.crystalsLost, crystalsLeft = left) }
            } else if (result is Resource.Error && result.error.code == ErrorCode.NETWORK) {
                queueResult(s.id, OfflineOutcome.FAILED, cs)
            }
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
        if (cs.isQueued) {
            _state.update { it.copy(actionError = ErrorCode.HINTS_OFFLINE) }
            return
        }
        if (cs.isOffline) {
            val hint = HintFinder.next(puzzle.grid, cs.userGrid) ?: return
            applyHint(hint.row, hint.col, hint.value)
            return
        }
        if (!cs.unlimitedHints && cs.hintsLeft <= 0) {
            track(AnalyticsEvent.OutOfHints)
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
                    if (code == ErrorCode.NO_HINTS) track(AnalyticsEvent.OutOfHints)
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
        hasMoved = true
        crossLeftovers(grid, puzzle.grid, listOf(row), listOf(col))
        setBoard(grid, puzzle.grid)
        _state.update { it.copy(hintsUsed = it.hintsUsed + 1) }
        emit(GameEvent.HintRevealed(row, col, value))
        if (!checkVictory(grid, puzzle.grid)) emit(GameEvent.PlaySound(SoundEffect.HINT))
        saveDraft()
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
        // Watching an ad is not playing: the clock waits.
        timerJob?.cancel()
        viewModelScope.launch {
            val result = watchRewardedAd(kind)
            _state.update { it.copy(adInProgress = null) }
            if (_state.value.phase == GamePhase.PLAYING) startTimer()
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
     * The win dialog was closed. May show an interstitial (D§11: 3 wins and 3 min since the last,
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

    /** Whether the player had solved this puzzle before this game ("New best!" only makes sense then). */
    private fun wasSolvedBefore(cs: GameUiState): Boolean =
        cs.puzzle?.let { it.isCompleted || it.bestRating != null } == true ||
            cs.campaignLevel?.let { observeCampaignProgress().value?.bestRating(it) } != null

    /** Win dialog › Play again: the same puzzle once more, for a better rating. */
    fun playAgain() {
        if (_state.value.phase != GamePhase.WON) return
        onWinDismissed()
        retry()
    }

    /** Ends the game as a win when every filled cell is right; true when it did. */
    private fun checkVictory(userGrid: List<List<Int>>, puzzleGrid: List<List<Int>>): Boolean {
        for (i in puzzleGrid.indices) for (j in puzzleGrid[i].indices) {
            if (puzzleGrid[i][j] > 0 && userGrid[i][j] != puzzleGrid[i][j]) return false
        }
        timerJob?.cancel()
        val cs = _state.value
        val solvedBefore = wasSolvedBefore(cs)
        val localRating = EconomyRules.rating(cs.mode, cs.mistakes, cs.hintsUsed)
        reported()?.let { track(AnalyticsEvent.PuzzleWon(it, cs.timeElapsed, cs.mistakes, cs.hintsUsed)) }
        if (cs.isDaily) track(AnalyticsEvent.DailySolved)
        _state.update { it.copy(phase = GamePhase.WON, result = GameResult(rating = localRating, isConfirmed = cs.isOffline)) }
        gameId?.let(gameDrafts::clear)
        ownsDraft = false
        emit(GameEvent.PlaySound(SoundEffect.PUZZLE_COMPLETE))
        emit(GameEvent.TriggerSuccessHaptic)
        emit(GameEvent.PlayVictoryAnimation)
        val s = session
        if (s == null) {
            if (cs.isQueued) queueResult(OfflineOutcome.WON)
            emit(GameEvent.Rated(localRating))
            return true
        }
        session = null
        val game = gameNumber
        // Not the screen's scope: closing the dialog early must not lose the win.
        resultJob = appScope.scope.launch {
            when (val result = completePlaySession(s.id, cs.timeElapsed, cs.mistakes)) {
                is Resource.Success -> {
                    val r = result.data!!
                    if (game == gameNumber) _state.update {
                        it.copy(
                            result = GameResult(
                                r.rating, r.starsEarned, r.isNewBest && solvedBefore, r.totalStars, isConfirmed = true,
                                completedChapter = r.campaign?.takeIf { c -> c.isChapterCompleted }?.chapter,
                                chapterBonusHints = r.campaign?.chapterBonusHints ?: 0,
                            ),
                        )
                    }
                    sessionManager.updateStars(r.totalStars)
                    cs.puzzle?.id?.let(sessionManager::markSolved)
                    // The chapter bonus hint lands in the wallet on the server; reload it for home and the HUD.
                    if ((r.campaign?.chapterBonusHints ?: 0) > 0) getWallet()
                    if (r.campaign?.isChapterCompleted == true) emit(GameEvent.PlaySound(SoundEffect.CHAPTER_UNLOCK))
                    if (game == gameNumber) emit(GameEvent.Rated(r.rating))
                    offerNextLevel(game, cs.campaignLevel)
                }
                is Resource.Error -> {
                    // The connection went during the game: the win waits in the queue. Anything else (a
                    // refused time) stands on screen, but the server didn't count it.
                    if (result.error.code == ErrorCode.NETWORK) {
                        if (game == gameNumber) _state.update { it.copy(isResultWaiting = true) }
                        queueResult(s.id, OfflineOutcome.WON, cs)
                        moveOnOffline(cs.campaignLevel, localRating, game)
                    }
                    if (game == gameNumber) emit(GameEvent.Rated(localRating))
                }
                is Resource.Loading -> Unit
            }
        }
        return true
    }

    /** A campaign win: reload the progress (home follows it) and offer the next open level. */
    private suspend fun offerNextLevel(game: Int, level: Int?) {
        val next = getCampaignProgress().data?.nextLevelAfter(level ?: return) ?: return
        if (game == gameNumber) _state.update { it.copy(nextLevelId = CampaignProgress.puzzleIdOf(next)) }
    }

    // endregion

    /**
     * Leaving mid-game: quitting costs nothing, but leaving the revive sheet counts as a fail. A
     * board with moves stays as the draft, and its session stays open so the draft can continue in it.
     */
    override fun onCleared() {
        val cs = _state.value
        if (cs.phase == GamePhase.OUT_OF_HEARTS) gameId?.let(gameDrafts::clear) else saveDraft()
        if (cs.phase == GamePhase.OUT_OF_HEARTS) reportFailed()
        if (cs.phase == GamePhase.PLAYING) reported()?.let { track(AnalyticsEvent.PuzzleLeft(it, cs.timeElapsed, progressPercent(cs))) }
        val s = session ?: return
        session = null
        if (cs.phase == GamePhase.PLAYING && ownsDraft) return
        appScope.scope.launch {
            if (cs.phase == GamePhase.OUT_OF_HEARTS) {
                val result = failPlaySession(s.id, cs.timeElapsed, cs.mistakes)
                if (result is Resource.Error && result.error.code == ErrorCode.NETWORK) queueResult(s.id, OfflineOutcome.FAILED)
            } else abandonPlaySession(s.id)
        }
    }

    /**
     * [saveDraft] once the player pauses for a moment: writing a big board on every cell of a stroke made
     * drawing stutter. Leaving the screen or the app saves at once ([setScreenActive], [onCleared]).
     */
    private fun saveDraftSoon() {
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            delay(DRAFT_DELAY_MS.milliseconds)
            saveDraft()
        }
    }

    /**
     * Writes the board as the device's draft. Opening a game doesn't replace another game's draft;
     * the first move here does.
     */
    private fun saveDraft() {
        draftJob?.cancel()
        val cs = _state.value
        val puzzle = cs.puzzle ?: return
        val id = gameId ?: return
        if (cs.phase != GamePhase.PLAYING && cs.phase != GamePhase.OUT_OF_HEARTS) return
        if (!ownsDraft && !hasMoved) return
        gameDrafts.save(
            GameDraft(
                gameId = id,
                size = puzzle.size,
                progressPercent = progressPercent(cs),
                savedAtMillis = time.nowMillis(),
                userGrid = cs.userGrid,
                timeElapsed = cs.timeElapsed,
                mistakes = cs.mistakes,
                hintsUsed = cs.hintsUsed,
                mode = cs.mode.apiName,
                puzzleId = puzzle.id,
                sessionId = session?.id,
                puzzleGrid = puzzle.grid.takeIf { RANDOM_ID.matches(id) },
                offlineSessionId = offlineSessionId,
            )
        )
        ownsDraft = true
        // After a process death Android rebuilds this game from its saved state: continue the draft.
        savedStateHandle[RESUME_KEY] = true
    }

    private fun progressPercent(cs: GameUiState): Int {
        val grid = cs.puzzle?.grid ?: return 0
        val filled = grid.sumOf { row -> row.count { it > 0 } }
        val correct = grid.indices.sumOf { r -> grid[r].indices.count { c -> grid[r][c] > 0 && cs.userGrid[r][c] == grid[r][c] } }
        return if (filled == 0) 0 else correct * 100 / filled
    }

    /** This game as the usage statistics see it: its kind, never which puzzle (D§18). */
    private fun reported(): AnalyticsGame? {
        val cs = _state.value
        val type = when {
            cs.isRandom -> AnalyticsGame.RANDOM
            cs.isDaily -> AnalyticsGame.DAILY
            cs.campaignLevel != null -> AnalyticsGame.LEVEL
            else -> AnalyticsGame.COMMUNITY
        }
        return AnalyticsGame(type, cs.puzzle?.size ?: return null, cs.mode, cs.campaignLevel)
    }

    private fun reportFailed() {
        val cs = _state.value
        reported()?.let { track(AnalyticsEvent.PuzzleFailed(it, cs.timeElapsed, progressPercent(cs))) }
    }

    /** Haptics, sounds and the mistake flash go out only while their setting is on. */
    private fun emit(event: GameEvent) {
        val prefs = observePreferences().value
        val allowed = when (event) {
            GameEvent.TriggerErrorHaptic, GameEvent.TriggerTickHaptic, GameEvent.TriggerSuccessHaptic -> prefs.vibration
            is GameEvent.PlaySound -> prefs.soundEffects
            is GameEvent.MistakeFlash -> prefs.wrongMoveWarning
            else -> true
        }
        if (allowed) _event.tryEmit(event)
    }

    companion object {
        /** Navigation argument: open the game from its draft (resume card, level card "Continue"). */
        const val RESUME_KEY = "resume"

        private const val DRAFT_DELAY_MS = 400

        /** Offline random generator ids: `random-<size>`. */
        private val RANDOM_ID = Regex("random-(\\d+)")
        /** Daily ids: `daily-today` or `daily-<yyyy-MM-dd>` (the player's local date). */
        private val DAILY_ID = Regex("daily-(today|\\d{4}-\\d{2}-\\d{2})")
    }
}
