package com.neilb.nonocraft.presentation.gameplay
import kotlinx.coroutines.delay
import com.neilb.nonocraft.presentation.screens.gameplay.WinNote
import com.neilb.nonocraft.data.FixedProMonetization
import com.neilb.nonocraft.domain.use_case.offline.*
import com.neilb.nonocraft.domain.platform.NetworkMonitor

import com.neilb.nonocraft.data.FakeOfflineRepository

import com.neilb.nonocraft.presentation.playlist.NoGuestAuth
import com.neilb.nonocraft.presentation.playlist.FakePlaylistRepository
import androidx.lifecycle.SavedStateHandle
import com.neilb.nonocraft.data.local.GameDraftStore
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.CompletedLevel
import com.neilb.nonocraft.domain.model.GameDraft
import com.neilb.nonocraft.domain.repository.CampaignRepository
import com.neilb.nonocraft.domain.use_case.campaign.GetCampaignProgress
import com.neilb.nonocraft.domain.use_case.campaign.ObserveCampaignProgress
import com.neilb.nonocraft.data.repository.AdsRepositoryImpl
import com.neilb.nonocraft.data.repository.MonetizationRepositoryImpl
import com.neilb.nonocraft.domain.model.AdReward
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.model.AdRewardStatus
import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.platform.AdService
import com.neilb.nonocraft.domain.platform.InterstitialOutcome
import com.neilb.nonocraft.domain.platform.RewardedAdOutcome
import com.neilb.nonocraft.domain.platform.StoreBilling
import com.neilb.nonocraft.domain.platform.StoreOfferingsResult
import com.neilb.nonocraft.domain.platform.StorePurchaseResult
import com.neilb.nonocraft.domain.use_case.monetization.AfterWinDismissed
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.domain.use_case.monetization.WatchRewardedAd
import com.neilb.nonocraft.domain.model.SoundEffect
import com.neilb.nonocraft.presentation.screens.gameplay.GameEvent
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.launch
import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.AppScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.data.RecordingAnalytics
import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.model.AnalyticsGame
import com.neilb.nonocraft.domain.use_case.analytics.TrackEvent
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.repository.DailyRepository
import com.neilb.nonocraft.domain.use_case.daily.GetDailyDays
import com.neilb.nonocraft.domain.use_case.daily.GetDailyPuzzle
import com.neilb.nonocraft.domain.model.DailyDayStatus
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.remote.createHttpClient
import com.neilb.nonocraft.data.remote.createJson
import com.neilb.nonocraft.data.remote.dto.CreateCommentRequest
import com.neilb.nonocraft.data.remote.dto.CreatePuzzleRequest
import com.neilb.nonocraft.data.remote.service.UserApiService
import com.neilb.nonocraft.data.repository.UserRepositoryImpl
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.Comment
import com.neilb.nonocraft.domain.model.CompletionResult
import com.neilb.nonocraft.domain.model.FailResult
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.HintResult
import com.neilb.nonocraft.domain.model.LikeResult
import com.neilb.nonocraft.domain.model.PlaySession
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.model.SessionResult
import com.neilb.nonocraft.domain.model.Wallet
import com.neilb.nonocraft.domain.repository.EconomyRepository
import com.neilb.nonocraft.domain.repository.PuzzleRepository
import com.neilb.nonocraft.domain.use_case.economy.AbandonPlaySession
import com.neilb.nonocraft.domain.use_case.economy.CompletePlaySession
import com.neilb.nonocraft.domain.use_case.economy.FailPlaySession
import com.neilb.nonocraft.domain.use_case.economy.GetWallet
import com.neilb.nonocraft.domain.use_case.economy.ObserveWallet
import com.neilb.nonocraft.domain.use_case.economy.RevivePlaySession
import com.neilb.nonocraft.domain.use_case.economy.StartPlaySession
import com.neilb.nonocraft.domain.use_case.economy.GetPlaySession
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import kotlin.reflect.KClass
import com.neilb.nonocraft.domain.use_case.economy.UseSessionHint
import com.neilb.nonocraft.domain.use_case.puzzle.GetPuzzle
import com.neilb.nonocraft.domain.use_case.user.GetMyProfile
import com.neilb.nonocraft.presentation.screens.gameplay.GamePhase
import com.neilb.nonocraft.presentation.screens.gameplay.GameViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.playground.PlaygroundViewModel
import kotlinx.coroutines.test.advanceTimeBy
import com.russhwolf.settings.MapSettings
import com.neilb.nonocraft.data.local.PreferencesStore
import com.neilb.nonocraft.domain.use_case.settings.ObservePreferences
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A 2×2 puzzle: top row filled (colour 1), bottom row empty. */
private val GRID = listOf(listOf(1, 1), listOf(0, 0))
private val WIDE = listOf(listOf(1, 1, 1, 1, 1)) + List(4) { listOf(0, 0, 0, 0, 0) }

private fun puzzle(id: String, grid: List<List<Int>> = GRID) = Puzzle(
    id = id, title = "t", description = null, userId = "other", username = null, size = grid.size,
    paletteHex = listOf("#FFFFFF", "#000000", "#FF0000"), grid = grid, type = "community", difficulty = null,
    isPublic = true, likeCount = 0, commentCount = 0, playCount = 0, isLiked = false, isCompleted = false,
    createdAt = null, dailyDate = null,
)

/** Today's daily is `daily-p`; any past date needs Pro, like the backend. */
private class FakeDaily(private val grid: List<List<Int>> = GRID, private val title: String = "t") : DailyRepository {
    val requested = mutableListOf<String>()
    override suspend fun getToday(): Resource<Puzzle> {
        requested += "today"
        return Resource.Success(puzzle("daily-p", grid).copy(dailyDate = "1970-01-01", title = title))
    }
    override suspend fun getByDate(date: String): Resource<Puzzle> {
        requested += date
        return Resource.Error(AppError(ErrorCode.PREMIUM_REQUIRED))
    }
    var days: List<DailyDay> = emptyList()
    override suspend fun getDays(from: String, to: String): Resource<List<DailyDay>> = error("unused")
    override suspend fun getFirstDate(): Resource<String?> = error("unused")
    override suspend fun getRecentDays(count: Int): Resource<List<DailyDay>> = Resource.Success(days)
}

/** Server progress: [next] is what a reload returns (after a win). */
private class FakeCampaign(var next: CampaignProgress = progress(current = 1)) : CampaignRepository {
    override val solvedArt = MutableStateFlow<Map<Int, com.neilb.nonocraft.domain.model.Avatar>>(emptyMap())
    override suspend fun loadSolvedArt(chapter: Int): Resource<Unit> = Resource.Success(Unit)
    override val progress = MutableStateFlow<CampaignProgress?>(null)
    var loads = 0
    override fun recordWin(level: Int, rating: Int) { progress.value = (progress.value ?: next).withWin(level, rating) }
    override suspend fun refresh(): Resource<CampaignProgress> {
        loads++
        progress.value = next
        return Resource.Success(next)
    }
    override fun clear() { progress.value = null }
}

private fun progress(current: Int?, total: Int = 150, solved: Int = (current ?: (total + 1)) - 1) = CampaignProgress(
    totalLevels = total, currentLevel = current, currentSize = 10,
    completed = (1..solved).map { CompletedLevel(it, 3) },
)

private class FakePuzzles(private val grid: List<List<Int>> = GRID, private val reachable: Boolean = true) : PuzzleRepository {
    override suspend fun getPuzzleById(id: String): Resource<Puzzle> =
        if (reachable) Resource.Success(puzzle(id, grid)) else Resource.Error(AppError(ErrorCode.NETWORK))
    override suspend fun getPuzzles(limit: Int?, offset: Int?, type: String?, difficulty: String?): Resource<List<Puzzle>> = error("unused")
    override suspend fun createPuzzle(request: CreatePuzzleRequest): Resource<String> = error("unused")
    override suspend fun deletePuzzle(id: String): Resource<Unit> = error("unused")
    override suspend fun likePuzzle(id: String): Resource<LikeResult> = error("unused")
    override suspend fun completePuzzle(id: String): Resource<CompletionResult> = error("unused")
    override suspend fun playPuzzle(id: String): Resource<Unit> = error("unused")
}

private class FakeEconomy : EconomyRepository {
    val calls = mutableListOf<String>()
    var startResult: Resource<PlaySession>? = null
    var completeError: ErrorCode? = null
    var completeDelay: Long? = null
    var reviveError: ErrorCode? = null
    var hearts = 3
    var isPro = false
    var hintsLeft = 2
    override val wallet = MutableStateFlow<Wallet?>(Wallet(crystals = 5, hints = 2, rewardedAdsLeft = 10))

    private fun session(mode: GameMode, revivesUsed: Int = 0) = PlaySession(
        id = "s1", mode = mode, hearts = if (mode == GameMode.HARDCORE) 0 else hearts,
        heartsTotal = (if (mode == GameMode.HARDCORE) 0 else hearts) + revivesUsed, revivesUsed = revivesUsed,
        revivesAllowed = if (mode == GameMode.HARDCORE) 0 else 1, reviveNeedsAd = !isPro,
        hintsAllowed = mode != GameMode.HARDCORE, isPro = isPro,
    )

    override suspend fun refreshWallet(): Resource<Wallet> { calls += "wallet"; return Resource.Success(wallet.value!!) }
    override suspend fun startSession(puzzleId: String, mode: GameMode): Resource<PlaySession> {
        calls += "start:${mode.apiName}"
        return startResult ?: Resource.Success(session(mode))
    }
    override suspend fun complete(sessionId: String, timeSeconds: Long, mistakes: Int): Resource<SessionResult> {
        calls += "complete:$mistakes"
        completeDelay?.let { delay(it) }
        completeError?.let { return Resource.Error(it) }
        return Resource.Success(SessionResult(rating = if (mistakes == 0) 3 else 2, bestRating = 3, isNewBest = true, starsEarned = 3, totalStars = 10))
    }
    override suspend fun fail(sessionId: String, timeSeconds: Long, mistakes: Int): Resource<FailResult> {
        calls += "fail:$mistakes"
        return Resource.Success(FailResult(crystalsLost = if (isPro) 0 else 1, wallet = null))
    }
    override suspend fun abandon(sessionId: String): Resource<Unit> { calls += "abandon"; return Resource.Success(Unit) }
    /** What GET /sessions/:id answers; by default the open classic session `s1` of `p1`. */
    var sessionLookup: Resource<PlaySession>? = null
    override suspend fun getSession(sessionId: String): Resource<PlaySession> {
        calls += "get:$sessionId"
        return sessionLookup ?: Resource.Success(session(GameMode.CLASSIC).copy(id = sessionId, puzzleId = "p1"))
    }
    /** Refs the "server" verified, and how many claims answer pending first. */
    val verifiedRefs = mutableSetOf<String>()
    var verifyAfterClaims = 1
    private var claims = 0

    override suspend fun revive(sessionId: String, adRef: String?): Resource<PlaySession> {
        calls += "revive:${adRef != null}"
        reviveError?.let { return Resource.Error(it) }
        return if (isPro || (adRef != null && adRef in verifiedRefs)) Resource.Success(session(GameMode.CLASSIC, revivesUsed = 1))
        else Resource.Error(AppError(ErrorCode.AD_REQUIRED))
    }
    override suspend fun claimAd(ref: String, kind: AdRewardKind): Resource<AdReward?> {
        calls += "claim:${kind.apiName}"
        if (++claims <= verifyAfterClaims) return Resource.Success(null)
        verifiedRefs += ref
        if (kind == AdRewardKind.HINT) wallet.value = wallet.value?.copy(hints = wallet.value!!.hints + 1)
        return Resource.Success(AdReward(kind, ref, AdRewardStatus.GRANTED, wallet.value))
    }
    override suspend fun hint(sessionId: String, board: List<List<Int>>): Resource<HintResult> {
        calls += "hint"
        if (!isPro && hintsLeft <= 0) return Resource.Error(AppError(ErrorCode.NO_HINTS))
        if (!isPro) hintsLeft--
        val col = if (board[0][0] == 1) 1 else 0
        return Resource.Success(HintResult(0, col, 1, hintsLeft, isPro))
    }
    override fun clear() { wallet.value = null }
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelEconomyTest {
    private val dispatcher = StandardTestDispatcher()
    private var economy = FakeEconomy()
    private var adService: FakeAdService = FakeAdService()
    private var billing = FakeBilling()
    private var daily = FakeDaily()
    private var campaign = FakeCampaign()
    private var drafts = GameDraftStore(MapSettings())
    private var prefs = PreferencesStore(MapSettings())
    private val created = mutableListOf<androidx.lifecycle.ViewModel>()
    private var offline = FakeOfflineRepository()
    private val network = object : NetworkMonitor {
        override val isOnline = MutableStateFlow(true)
        override val isUnmetered = MutableStateFlow(true)
    }
    private var serverReachable = true
    private val analytics = RecordingAnalytics()

    /** Runs a test and then cancels every ViewModel's scope (the game timer loops while playing). */
    private fun test(body: suspend TestScope.() -> Unit): TestResult = runTest(dispatcher) {
        try { body() } finally { created.forEach { it.viewModelScope.cancel() } }
    }

    private lateinit var monetization: MonetizationRepositoryImpl
    private lateinit var adsRepo: AdsRepositoryImpl

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private suspend fun TestScope.vm(
        gameId: String,
        mode: GameMode = GameMode.CLASSIC,
        loggedIn: Boolean = true,
        grid: List<List<Int>> = GRID,
        resume: Boolean = false,
    ): GameViewModel {
        val tokens = TokenManager(MapSettings()).apply { if (loggedIn) accessToken = "t" }
        val users = UserRepositoryImpl(UserApiService(createHttpClient(MockEngine {
            respond(PROFILE_JSON, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }, createJson(), tokens)))
        val sessionManager = SessionManager(tokens, GetMyProfile(users), economy, campaign, drafts, FakePlaylistRepository(), NoGuestAuth, FakeOfflineRepository())
        // The app loads the profile at splash; the ad's SSV user id comes from it.
        if (loggedIn) sessionManager.refreshSession()
        // Long-lived collectors (Pro, profile) live in backgroundScope so runTest doesn't wait on them.
        monetization = MonetizationRepositoryImpl(billing, economy, sessionManager, AppScope(backgroundScope))
        adsRepo = AdsRepositoryImpl(adService, monetization, MapSettings(), TimeProvider { 1_000_000L })
        val vm = GameViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf("gameId" to gameId, "mode" to mode.apiName) + (if (resume) mapOf(GameViewModel.RESUME_KEY to true) else emptyMap())
            ),
            getPuzzle = GetPuzzle(FakePuzzles(grid, serverReachable)),
            getDailyPuzzle = GetDailyPuzzle(daily),
            startPlaySession = StartPlaySession(economy),
            getPlaySession = GetPlaySession(economy),
            completePlaySession = CompletePlaySession(economy),
            failPlaySession = FailPlaySession(economy),
            abandonPlaySession = AbandonPlaySession(economy),
            revivePlaySession = RevivePlaySession(economy),
            useSessionHint = UseSessionHint(economy),
            getWallet = GetWallet(economy),
            observeWallet = ObserveWallet(economy),
            tokenManager = tokens,
            sessionManager = sessionManager,
            time = TimeProvider { 1_000_000L },
            appScope = AppScope(this),
            watchRewardedAd = WatchRewardedAd(adsRepo, economy, sessionManager, track = TrackEvent(analytics)),
            afterWinDismissed = AfterWinDismissed(adsRepo, com.neilb.nonocraft.data.local.PushStateStore(com.russhwolf.settings.MapSettings())),
            observeEntitlement = ObserveEntitlement(monetization),
            getCampaignProgress = GetCampaignProgress(campaign),
            observeCampaignProgress = ObserveCampaignProgress(campaign),
            gameDrafts = drafts,
            observePreferences = ObservePreferences(prefs),
            getDownloadedPuzzle = GetDownloadedPuzzle(offline),
            queueOfflineResult = QueueOfflineResult(offline),
            syncOfflineResults = SyncOfflineResults(offline, economy, campaign, tokens, sessionManager),
            recordOfflineWin = com.neilb.nonocraft.domain.use_case.offline.RecordOfflineWin(campaign),
            network = network,
            updatePreferences = com.neilb.nonocraft.domain.use_case.settings.UpdatePreferences(prefs),
            track = TrackEvent(analytics),
        )
        created += vm
        runCurrent()
        return vm
    }

    @Test
    fun aFinishedColourIsCrossedOutAndTheNextOneIsPicked() = test {
        val vm = vm("g", grid = listOf(listOf(1, 2, 3), listOf(0, 2, 0), listOf(0, 0, 3)))
        vm.pickColor(2)
        vm.onCellClicked(0, 1)
        assertEquals(emptyList(), vm.state.value.finishedColors)
        vm.onCellClicked(1, 1)
        assertEquals(listOf(2), vm.state.value.finishedColors)
        assertEquals(3, vm.state.value.selectedColorIndex)
        // It can't be picked again; after the last button the search starts over at the first.
        vm.pickColor(2)
        assertEquals(3, vm.state.value.selectedColorIndex)
        vm.onCellClicked(0, 2)
        vm.onCellClicked(2, 2)
        assertEquals(listOf(2, 3), vm.state.value.finishedColors)
        assertEquals(1, vm.state.value.selectedColorIndex)
        // The last colour is the win: nothing in the tool bar changes any more.
        vm.onCellClicked(0, 0)
        assertEquals(GamePhase.WON, vm.state.value.phase)
        assertEquals(listOf(2, 3), vm.state.value.finishedColors)
        assertEquals(1, vm.state.value.selectedColorIndex)
        assertEquals(0, vm.state.value.mistakes)
    }

    @Test
    fun aDragThatFinishesAColourDoesNotGoOnWithTheNext() = test {
        val vm = vm("g", grid = listOf(listOf(1, 1, 0), listOf(0, 0, 0), listOf(2, 0, 0)))
        vm.onStrokeStart()
        vm.onCellClicked(0, 0)
        vm.onCellClicked(0, 1)
        vm.onCellClicked(1, 1)
        assertEquals(2, vm.state.value.selectedColorIndex)
        assertEquals(0, vm.state.value.mistakes)
        vm.onStrokeEnd()
        vm.onCellClicked(2, 0)
        assertEquals(GamePhase.WON, vm.state.value.phase)
    }

    @Test
    fun todaysDailyResolvesThroughTheDailyApiAndStartsASessionOnItsRealId() = test {
        val vm = vm("daily-today")
        assertEquals(listOf("today"), daily.requested)
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals("daily-p", vm.state.value.puzzle?.id)
    }

    @Test
    fun aPastDailyWithoutProStopsWithPremiumRequired() = test {
        val vm = vm("daily-2026-11-10")
        assertEquals(listOf("2026-11-10"), daily.requested)
        assertEquals(GamePhase.ERROR, vm.state.value.phase)
        assertEquals(ErrorCode.PREMIUM_REQUIRED, vm.state.value.error)
    }

    @Test
    fun aGameReportsItsKindAndHowItEndedButNeverWhichPuzzle() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 1, 1, 1)) + List(3) { listOf(0, 0, 0, 0) })
        val game = AnalyticsGame(AnalyticsGame.COMMUNITY, 4, GameMode.CLASSIC)
        assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.PuzzleStarted(game, isResumed = false)), analytics.events)
        analytics.events.clear()
        vm.onCellClicked(0, 3)
        repeat(3) { vm.mistake(it) }
        vm.declineRevive()
        runCurrent()
        assertEquals(
            listOf(AnalyticsEvent.AdRefused("revive"), AnalyticsEvent.PuzzleFailed(game, seconds = 0, progressPercent = 25)), analytics.events,
        )
        analytics.events.clear()

        val random = vm("random-5")
        val solution = random.state.value.puzzle!!.grid
        for (r in solution.indices) for (c in solution.indices) if (solution[r][c] > 0) random.onCellClicked(r, c)
        assertEquals(listOf("puzzle_started", "puzzle_won"), analytics.events.map { it.name })
        assertEquals("random", analytics.events.last().params["type"])
        assertTrue(analytics.events.none { e -> e.params.values.any { it == "p1" || it == "me" } })
    }

    @Test
    fun freeReviveWatchesAnAdWaitsForTheServerThenRevivesWithItsRef() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 1, 1), listOf(0, 0, 0), listOf(0, 0, 0)))
        repeat(3) { vm.mistake(it) }
        assertEquals(true, vm.state.value.adsAvailable)
        vm.revive()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals(4, vm.state.value.heartsTotal)
        assertEquals(listOf("claim:revive", "claim:revive", "revive:true"), economy.calls.filter { it.startsWith("claim") || it.startsWith("revive") })
        val (user, custom) = adService.shown.single().split("|")
        assertEquals("me", user)
        assertTrue(custom.startsWith("revive:"))
        assertEquals(custom.removePrefix("revive:"), economy.verifiedRefs.single())
    }

    @Test
    fun playAgainWaitsUntilTheWinReachedTheServer() = test {
        economy.completeDelay = 5_000
        val vm = vm("p1")
        vm.onCellClicked(0, 0)
        vm.onCellClicked(0, 1)
        assertEquals(GamePhase.WON, vm.state.value.phase)
        vm.playAgain()
        runCurrent()
        assertEquals(1, economy.calls.count { it.startsWith("start") }, "the next game must not close the won session")
        advanceTimeBy(5_001)
        runCurrent()
        assertEquals(listOf("start:classic", "complete:0", "start:classic"), economy.calls.filter { it.startsWith("start") || it.startsWith("complete") })
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals(null, vm.state.value.result)
    }

    @Test
    fun aReviveThatDidNotReachTheServerDoesNotNeedASecondAd() = test {
        economy.reviveError = ErrorCode.NETWORK
        val vm = vm("p1", grid = listOf(listOf(1, 1, 1), listOf(0, 0, 0), listOf(0, 0, 0)))
        repeat(3) { vm.mistake(it) }
        vm.revive()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(ErrorCode.NETWORK, vm.state.value.actionError)
        economy.reviveError = null
        vm.revive()
        runCurrent()
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals(1, adService.shown.size)
    }

    @Test
    fun hintAdAddsAHintAndAnnouncesIt() = test {
        economy.hintsLeft = 0
        economy.wallet.value = Wallet(crystals = 5, hints = 0, rewardedAdsLeft = 10)
        economy.verifyAfterClaims = 0
        val vm = vm("p1")
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch { vm.event.collect { events += it } }
        vm.watchAdForHint()
        runCurrent()
        assertEquals(1, vm.state.value.hintsLeft)
        assertTrue(GameEvent.AdRewarded(AdRewardKind.HINT) in events)
        assertEquals(null, vm.state.value.adInProgress)
    }

    @Test
    fun noAdsAtTheDailyCapOrWithoutConsent() = test {
        economy.wallet.value = Wallet(crystals = 5, hints = 0, rewardedAdsLeft = 0)
        val capped = vm("p1")
        assertEquals(false, capped.state.value.adsAvailable)
        capped.watchAdForHint()
        runCurrent()
        assertEquals(ErrorCode.AD_DAILY_CAP, capped.state.value.actionError)

        economy.wallet.value = Wallet(crystals = 5, hints = 0, rewardedAdsLeft = 5)
        adService.canRequest = false
        val noConsent = vm("p2")
        assertEquals(false, noConsent.state.value.adsAvailable)
        noConsent.watchAdForHint()
        runCurrent()
        assertEquals(ErrorCode.AD_NOT_READY, noConsent.state.value.actionError)
        assertTrue(adService.shown.isEmpty())
    }

    @Test
    fun buyingProMidGameMakesTheReviveFreeAndHidesAds() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 1, 1), listOf(0, 0, 0), listOf(0, 0, 0)))
        repeat(3) { vm.mistake(it) }
        assertEquals(true, vm.state.value.reviveNeedsAd)
        billing.listener!!(Entitlement(isPro = true, productId = "nonocraft_pro_yearly"))
        economy.isPro = true
        runCurrent()
        assertEquals(false, vm.state.value.reviveNeedsAd)
        assertEquals(false, vm.state.value.adsAvailable)
        assertEquals(true, vm.state.value.unlimitedHints)
        vm.revive()
        runCurrent()
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertTrue(adService.shown.isEmpty())
        assertTrue("revive:false" in economy.calls)
    }

    @Test
    fun theFirstWinIsReportedOnceForTheTrackingPrompt() = test {
        val vm = vm("p1")
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch { vm.event.collect { events += it } }
        vm.selectColor(1); vm.onCellClicked(0, 0); vm.onCellClicked(0, 1)
        runCurrent()
        assertEquals(GamePhase.WON, vm.state.value.phase)
        vm.onWinDismissed(); vm.onWinDismissed()
        runCurrent()
        assertEquals(1, events.count { it == GameEvent.FirstWinDismissed })
        // First session: no interstitial.
        assertTrue("interstitial" !in adService.shown)
    }

    /** Places a wrong fill on the empty bottom row. */
    private fun GameViewModel.mistake(col: Int) { selectColor(1); onCellClicked(1, col) }

    @Test
    fun aWrongColourCostsAHeartButTheSquareCanStillBeFilled() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 2), listOf(0, 0)))
        vm.selectColor(1); vm.onCellClicked(0, 1)
        assertEquals(1, vm.state.value.mistakes)
        assertEquals(0, vm.state.value.userGrid[0][1])
        vm.onCellClicked(0, 0)
        vm.selectColor(2); vm.onCellClicked(0, 1)
        runCurrent()
        assertEquals(GamePhase.WON, vm.state.value.phase)
    }

    // region offline downloads (D§6)

    private fun pro() { economy.wallet.value = Wallet(crystals = 5, hints = 2, isPro = true) }

    @Test
    fun aDownloadedPuzzleOfflinePlaysWithoutTheServerAndQueuesTheWin() = test {
        pro()
        offline.saveManual(puzzle("p1"))
        network.isOnline.value = false
        offline.syncError = ErrorCode.NETWORK
        val vm = vm("p1")
        val s = vm.state.value
        assertEquals(GamePhase.PLAYING, s.phase)
        assertTrue(s.isQueued && s.isOffline)
        assertEquals(5, s.heartsTotal)
        assertEquals(false, s.canRevive)
        assertTrue(economy.calls.none { it.startsWith("start") })

        vm.selectColor(1); vm.onCellClicked(1, 0); vm.onCellClicked(0, 0); vm.onCellClicked(0, 1)
        runCurrent()
        assertEquals(GamePhase.WON, vm.state.value.phase)
        assertEquals(2, vm.state.value.result?.rating)
        val queued = offline.pendingResults.value.single()
        assertEquals("p1", queued.puzzleId)
        assertEquals("won", queued.outcome)
        assertEquals(1, queued.mistakes)
        assertEquals("classic", queued.mode)
        assertTrue(economy.calls.none { it.startsWith("complete") })
    }

    @Test
    fun aQueuedResultSyncsAtOnceWhenTheServerIsBack() = test {
        pro()
        offline.saveManual(puzzle("p1"))
        network.isOnline.value = false
        val vm = vm("p1")
        vm.selectColor(1); vm.onCellClicked(0, 0); vm.onCellClicked(0, 1)
        runCurrent()
        assertEquals("won", offline.synced.single().outcome)
        assertTrue(offline.pendingResults.value.isEmpty())
        // Something applied: the wallet and the campaign reload.
        assertTrue("wallet" in economy.calls)
        assertEquals(1, campaign.loads)
    }

    @Test
    fun anUnreachableServerFallsBackToTheDownloadedCopy() = test {
        pro()
        offline.saveManual(puzzle("p1"))
        serverReachable = false
        val vm = vm("p1")
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertTrue(vm.state.value.isQueued)
    }

    @Test
    fun withoutADownloadAnOfflinePuzzleStillShowsTheNetworkError() = test {
        network.isOnline.value = false
        serverReachable = false
        val vm = vm("p1")
        assertEquals(GamePhase.ERROR, vm.state.value.phase)
        assertEquals(ErrorCode.NETWORK, vm.state.value.error)
    }

    @Test
    fun anOfflineFailIsQueuedWithoutARevive() = test {
        pro()
        offline.saveManual(puzzle("p1", WIDE))
        network.isOnline.value = false
        offline.syncError = ErrorCode.NETWORK
        val vm = vm("p1", grid = WIDE)
        repeat(5) { vm.mistake(it) }
        assertEquals(GamePhase.FAILED, vm.state.value.phase)
        assertEquals("failed", offline.pendingResults.value.single().outcome)
        assertEquals(5, offline.pendingResults.value.single().mistakes)
    }

    @Test
    fun hintsNeedTheServer() = test {
        pro()
        offline.saveManual(puzzle("p1"))
        network.isOnline.value = false
        val vm = vm("p1")
        vm.useHint()
        assertEquals(ErrorCode.HINTS_OFFLINE, vm.state.value.actionError)
        assertEquals(0, vm.state.value.hintsUsed)
    }

    @Test
    fun aFreePlayersOldDownloadDoesntPlayOffline() = test {
        offline.saveManual(puzzle("p1"))
        network.isOnline.value = false
        serverReachable = false
        val vm = vm("p1")
        assertEquals(GamePhase.ERROR, vm.state.value.phase)
        assertEquals(ErrorCode.NETWORK, vm.state.value.error)
    }

    @Test
    fun aGameStartedOnlineAndFinishedOfflineKeepsItsResultForTheSync() = test {
        offline.syncError = ErrorCode.NETWORK
        val vm = vm("level-001")
        economy.completeError = ErrorCode.NETWORK
        vm.selectColor(1); vm.onCellClicked(0, 0); vm.onCellClicked(0, 1)
        runCurrent()
        val s = vm.state.value
        assertEquals(GamePhase.WON, s.phase)
        assertEquals(WinNote.STARS_LATER, s.winNote)
        val queued = offline.pendingResults.value.single()
        // The server's own session, so it closes with its real result.
        assertEquals("s1", queued.clientSessionId)
        assertEquals("won", queued.outcome)
        // The map already moved on.
        assertEquals(2, campaign.progress.value?.currentLevel)
    }

    @Test
    fun aCommunityPuzzlePlayedOfflinePromisesNoRankingStars() = test {
        pro()
        offline.saveManual(puzzle("p1"))
        network.isOnline.value = false
        offline.syncError = ErrorCode.NETWORK
        val vm = vm("p1")
        vm.selectColor(1); vm.onCellClicked(0, 0); vm.onCellClicked(0, 1)
        runCurrent()
        assertEquals(WinNote.SOLVED_LATER, vm.state.value.winNote)
    }

    @Test
    fun aDownloadedDailyPlaysOfflineByItsDate() = test {
        pro()
        offline.saveManual(puzzle("daily-p").copy(dailyDate = "2026-01-02", type = "daily"))
        network.isOnline.value = false
        val vm = vm("daily-2026-01-02")
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals("daily-p", vm.state.value.puzzle?.id)
        assertTrue(vm.state.value.isQueued)
    }

    @Test
    fun aGameBegunOfflineContinuesOfflineOnceTheConnectionIsBack() = test {
        pro()
        offline.saveManual(puzzle("p1"))
        network.isOnline.value = false
        offline.syncError = ErrorCode.NETWORK
        val first = vm("p1")
        first.selectColor(1); first.onCellClicked(0, 0)
        testScheduler.advanceTimeBy(500) // the board is saved once the player pauses
        testScheduler.runCurrent()
        val draftId = drafts.draft.value?.offlineSessionId
        assertTrue(draftId != null)

        network.isOnline.value = true
        val second = vm("p1", resume = true)
        assertTrue(second.state.value.isQueued)
        assertEquals(1, second.state.value.userGrid[0][0])
        second.onCellClicked(0, 1)
        runCurrent()
        assertEquals(draftId, offline.pendingResults.value.single().clientSessionId)
        assertTrue(economy.calls.none { it.startsWith("start") })
    }

    // endregion

    @Test
    fun aMistakeFlashesBuzzesAndSoundsWithTheDefaultSettings() = test {
        val vm = vm("p1")
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch { vm.event.collect { events += it } }
        runCurrent()
        vm.mistake(0)
        runCurrent()
        assertTrue(GameEvent.MistakeFlash(1, 0) in events)
        assertTrue(GameEvent.TriggerErrorHaptic in events)
        assertTrue(GameEvent.PlaySound(SoundEffect.MISTAKE) in events)
    }

    @Test
    fun fillsSoundPlainOrLineCompleteAndTheWinHasItsOwnSoundAndHaptic() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 1, 0), listOf(1, 0, 0), listOf(0, 0, 1)))
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch { vm.event.collect { events += it } }
        runCurrent()
        vm.selectColor(1)
        fun soundsAfter(row: Int, col: Int): List<SoundEffect> {
            events.clear()
            vm.onCellClicked(row, col)
            runCurrent()
            return events.filterIsInstance<GameEvent.PlaySound>().map { it.effect }
        }
        assertEquals(listOf(SoundEffect.FILL), soundsAfter(0, 0))
        assertTrue(GameEvent.TriggerTickHaptic in events)
        assertEquals(listOf(SoundEffect.LINE_COMPLETE), soundsAfter(0, 1))
        assertEquals(listOf(SoundEffect.LINE_COMPLETE), soundsAfter(1, 0))
        assertEquals(listOf(SoundEffect.PUZZLE_COMPLETE), soundsAfter(2, 2))
        assertTrue(GameEvent.TriggerSuccessHaptic in events)
        assertTrue(GameEvent.PlayVictoryAnimation in events)
    }

    @Test
    fun crossAndToolSwitchesSoundButReselectingTheSameToolDoesNot() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 1, 1), listOf(0, 0, 0), listOf(0, 0, 0)))
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch { vm.event.collect { events += it } }
        runCurrent()
        vm.toggleCrossMode(true)
        vm.onCellClicked(1, 1)
        vm.toggleCrossMode(true)
        vm.selectColor(1)
        vm.selectColor(1)
        runCurrent()
        assertEquals(
            listOf(SoundEffect.TAP, SoundEffect.CROSS, SoundEffect.TAP),
            events.filterIsInstance<GameEvent.PlaySound>().map { it.effect },
        )
    }

    @Test
    fun switchedOffSettingsSilenceTheFlashHapticsAndSoundsButMistakesStillCost() = test {
        prefs.update { it.copy(wrongMoveWarning = false, vibration = false, soundEffects = false) }
        val vm = vm("p1")
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch { vm.event.collect { events += it } }
        runCurrent()
        vm.mistake(0)
        vm.moveCursor(0, 1)
        runCurrent()
        assertEquals(1, vm.state.value.mistakes)
        assertTrue(events.none { it is GameEvent.MistakeFlash || it == GameEvent.TriggerErrorHaptic || it == GameEvent.TriggerTickHaptic || it is GameEvent.PlaySound }, "$events")
    }

    @Test
    fun theCursorComesBackInOnTheOtherSideButStopsAtTheEdgeWhilePlacing() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 1, 1), listOf(0, 0, 0), listOf(0, 0, 0)))
        fun at() = vm.state.value.cursorRow to vm.state.value.cursorCol
        val (row, col) = at()
        vm.moveCursor(-row, -col)
        vm.moveCursor(0, -1)
        assertEquals(0 to 2, at())
        vm.moveCursor(-1, 1)
        assertEquals(2 to 0, at())
        vm.moveCursor(1, 0)
        assertEquals(0 to 0, at())
        vm.setPlacePressed(true)
        repeat(4) { vm.moveCursor(0, 1) }
        assertEquals(0 to 2, at())
        assertEquals(0, vm.state.value.mistakes)
    }

    @Test
    fun onlineHeartsComeFromTheSession() = test {
        economy.hearts = 5
        val vm = vm("p1")
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals(5, vm.state.value.heartsTotal)
        assertEquals(listOf("start:classic"), economy.calls)
        val hard = vm("p2", GameMode.HARDCORE)
        assertEquals(0, hard.state.value.heartsTotal)
        assertEquals(false, hard.state.value.showsHearts)
        hard.mistake(0)
        runCurrent()
        assertEquals(GamePhase.FAILED, hard.state.value.phase)
        assertTrue("fail:1" in economy.calls)
    }

    @Test
    fun zeroCrystalsShowsTheSheet() = test {
        economy.startResult = Resource.Error(AppError(ErrorCode.NO_CRYSTALS))
        economy.wallet.value = Wallet(crystals = 0, nextCrystalAtMillis = 1_000_000L + 90_000, hints = 0)
        val vm = vm("p1")
        assertEquals(GamePhase.NO_CRYSTALS, vm.state.value.phase)
        assertEquals(90L, vm.state.value.crystalRefillSecondsLeft)
    }

    @Test
    fun freePlayerOutOfHeartsGetsTheReviveSheetThenFailsCostingACrystal() = test {
        val vm = vm("p1")
        repeat(2) { vm.mistake(it) }
        vm.onCellClicked(1, 0) // already marked: no second cost
        assertEquals(2, vm.state.value.mistakes)
        // Third mistake on a fresh cell needs a 3-wide board; use the cross toggle instead to reach 0.
        val big = vm("p3", grid = listOf(listOf(1, 1, 1), listOf(0, 0, 0), listOf(0, 0, 0)))
        repeat(3) { big.mistake(it) }
        assertEquals(GamePhase.OUT_OF_HEARTS, big.state.value.phase)
        assertEquals(true, big.state.value.reviveNeedsAd)
        adService.outcome = RewardedAdOutcome.DISMISSED
        big.revive()
        runCurrent()
        assertEquals(ErrorCode.AD_NOT_COMPLETED, big.state.value.actionError)
        assertTrue(economy.calls.none { it.startsWith("revive") })
        assertEquals(GamePhase.OUT_OF_HEARTS, big.state.value.phase)
        big.declineRevive()
        runCurrent()
        assertEquals(GamePhase.FAILED, big.state.value.phase)
        assertEquals(1, big.state.value.crystalsLost)
        assertTrue("fail:3" in economy.calls)
    }

    @Test
    fun proRevivesFreeAndKeepsPlaying() = test {
        economy.isPro = true
        economy.hearts = 3 // keep the board small
        val vm = vm("p1", grid = WIDE)
        repeat(5) { vm.mistake(it) }
        assertEquals(GamePhase.OUT_OF_HEARTS, vm.state.value.phase)
        vm.revive()
        runCurrent()
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals(4, vm.state.value.heartsTotal)
        assertEquals(1, vm.state.value.currentLives)
        assertEquals(false, vm.state.value.canRevive)
    }

    @Test
    fun aFinishedLineIsCrossedAndItsCrossesStay() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 0, 1), listOf(1, 1, 0), listOf(0, 0, 1)))
        vm.onCellClicked(0, 0)
        assertEquals(listOf(1, 0, 0), vm.state.value.userGrid[0])
        vm.onCellClicked(0, 2)
        assertEquals(listOf(1, -1, 1), vm.state.value.userGrid[0])
        assertEquals(listOf(listOf(true, true), listOf(false), listOf(false)), vm.state.value.rowCluesDone)
        // Neither the cross tool nor a fill changes it, and it never costs a heart.
        vm.onCellClicked(0, 1)
        vm.toggleCrossMode(true)
        vm.onCellClicked(0, 1)
        assertEquals(-1, vm.state.value.userGrid[0][1])
        assertEquals(0, vm.state.value.mistakes)
    }

    @Test
    fun aCrossCanSettleWhichNumberIsDone() = test {
        val row = listOf(0, 0, 1, 0, 1)
        val vm = vm("p1", grid = List(5) { row })
        vm.onCellClicked(0, 2)
        assertEquals(listOf(false, false), vm.state.value.rowCluesDone[0])
        vm.toggleCrossMode(true)
        vm.onCellClicked(0, 0)
        assertEquals(listOf(true, false), vm.state.value.rowCluesDone[0])
    }

    @Test
    fun aRightCrossIsFinal() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 1, 1), listOf(0, 0, 1), listOf(1, 1, 1)))
        vm.toggleCrossMode(true)
        vm.onCellClicked(1, 1)
        vm.onCellClicked(1, 1)
        vm.selectColor(1)
        vm.onCellClicked(1, 1)
        assertEquals(listOf(0, -1, 0), vm.state.value.userGrid[1])
        assertEquals(0, vm.state.value.mistakes)
    }

    @Test
    fun aWrongCrossCostsAHeartAndIsNotPlaced() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 1, 1), listOf(0, 0, 1), listOf(1, 1, 1)))
        vm.toggleCrossMode(true)
        vm.onStrokeStart()
        vm.onCellClicked(1, 0); vm.onCellClicked(1, 1); vm.onCellClicked(1, 2); vm.onCellClicked(2, 2)
        vm.onStrokeEnd()
        assertEquals(listOf(-1, -1, 0), vm.state.value.userGrid[1])
        assertEquals(1, vm.state.value.mistakes, "the stroke ends at its first mistake")
        vm.selectColor(1)
        vm.onCellClicked(1, 2)
        assertEquals(1, vm.state.value.userGrid[1][2])
    }

    @Test
    fun aWrongCrossFromAnOlderVersionOpensAgain() = test {
        drafts.save(GameDraft(gameId = "p1", size = 3, progressPercent = 0, savedAtMillis = 1, userGrid = listOf(listOf(-1, 0, 0), listOf(-1, 0, 0), listOf(0, 0, 0)), sessionId = "s1", mode = "classic", puzzleId = "p1"))
        val vm = vm("p1", grid = big)
        assertEquals(listOf(0, -1), vm.state.value.userGrid.take(2).map { it[0] })
    }

    @Test
    fun aFillStrokePassesOverCrossesAndStopsAtAMistake() = test {
        val vm = vm("p1", grid = listOf(listOf(1, 0, 1, 0, 0), listOf(1, 1, 1, 1, 1), listOf(1, 0, 0, 0, 0), listOf(1, 0, 0, 0, 0), listOf(1, 1, 1, 1, 1)))
        vm.toggleCrossMode(true)
        vm.onCellClicked(2, 1)
        vm.selectColor(1)
        vm.onStrokeStart()
        (0..4).forEach { vm.onCellClicked(2, it) }
        vm.onStrokeEnd()
        // (2,0) is right and finishes its row, so the rest is crossed; nothing was lost.
        assertEquals(0, vm.state.value.mistakes)
        vm.onStrokeStart()
        vm.onCellClicked(0, 1); vm.onCellClicked(0, 3); vm.onCellClicked(0, 4)
        vm.onStrokeEnd()
        assertEquals(1, vm.state.value.mistakes)
        // Filled cells are final.
        vm.onCellClicked(2, 0)
        assertEquals(1, vm.state.value.userGrid[2][0])
    }

    @Test
    fun aRevivePutsBackAHeartWithoutAddingAPlaceForIt() = test {
        economy.isPro = true
        val vm = vm("p1", grid = WIDE)
        repeat(5) { vm.mistake(it) }
        vm.revive()
        runCurrent()
        assertEquals(3, vm.state.value.heartsShown)
        assertEquals(1, vm.state.value.currentLives)
    }

    @Test
    fun theZoomHintShowsOnceOnTheFirstBigBoard() = test {
        assertEquals(false, vm("random-10").state.value.showsZoomHint)
        val vm = vm("random-15")
        assertEquals(true, vm.state.value.showsZoomHint)
        vm.dismissZoomHint()
        assertEquals(false, vm.state.value.showsZoomHint)
        assertEquals(false, vm("random-15").state.value.showsZoomHint)
    }

    @Test
    fun hintsUseTheServerAndEmptyInventoryOpensTheSheet() = test {
        economy.hintsLeft = 1
        val vm = vm("p1")
        vm.useHint()
        runCurrent()
        assertEquals(1, vm.state.value.userGrid[0][0])
        assertEquals(0, vm.state.value.hintsLeft)
        vm.useHint()
        assertEquals(ErrorCode.NO_HINTS, vm.state.value.actionError)
        assertEquals(1, economy.calls.count { it == "hint" })
        vm.dismissActionError()
        val hard = vm("p2", GameMode.HARDCORE)
        hard.useHint()
        assertEquals(ErrorCode.HINTS_NOT_ALLOWED, hard.state.value.actionError)
    }

    @Test
    fun winIsRatedLocallyThenByTheServer() = test {
        val vm = vm("p1")
        vm.selectColor(1)
        vm.onCellClicked(0, 0)
        vm.onCellClicked(0, 1)
        assertEquals(GamePhase.WON, vm.state.value.phase)
        assertEquals(3, vm.state.value.result?.rating)
        runCurrent()
        assertEquals(true, vm.state.value.result?.isConfirmed)
        assertEquals(3, vm.state.value.result?.starsEarned)
        assertTrue("complete:0" in economy.calls)
    }

    @Test
    fun randomGamesNeverCallTheServer() = test {
        economy.startResult = Resource.Error(AppError(ErrorCode.NO_CRYSTALS)) // would block an online game
        val vm = vm("random-5")
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals(true, vm.state.value.isOffline)
        assertEquals(3, vm.state.value.heartsTotal)
        vm.useHint()
        assertEquals(1, vm.state.value.hintsUsed)
        assertEquals(emptyList(), economy.calls)
    }

    @Test
    fun guestsPlayFeedPuzzlesOffline() = test {
        val vm = vm("p1", loggedIn = false)
        assertEquals(true, vm.state.value.isOffline)
        assertEquals(emptyList(), economy.calls)
    }

    @Test
    fun coloredFallsBackToClassicOnSingleColourPuzzles() = test {
        vm("p1", GameMode.COLORED)
        assertEquals("start:classic", economy.calls.last())
        vm("p2", GameMode.COLORED, grid = listOf(listOf(1, 2), listOf(0, 0)))
        assertEquals("start:colored", economy.calls.last())
    }

    @Test
    fun playgroundCountdownTicksLocallyAndConfirmsWithTheServer() = test {
        var now = 1_000_000L
        economy.wallet.value = Wallet(crystals = 4, nextCrystalAtMillis = now + 65_000, hints = 3)
        val tokens = TokenManager(MapSettings()).apply { accessToken = "t" }
        val users = UserRepositoryImpl(UserApiService(createHttpClient(MockEngine { error("no network") }, createJson(), tokens)))
        val vm = PlaygroundViewModel(tokens, SessionManager(tokens, GetMyProfile(users), economy, campaign, drafts, FakePlaylistRepository(), NoGuestAuth, FakeOfflineRepository()), GetWallet(economy), ObserveWallet(economy), TimeProvider { now }, GetDailyDays(daily), GetCampaignProgress(campaign), ObserveCampaignProgress(campaign), drafts)
        created += vm
        runCurrent()
        assertEquals(true, vm.uiState.value.hasWallet)
        assertEquals(4, vm.uiState.value.crystals)
        assertEquals(65L, vm.uiState.value.crystalRefillSecondsLeft)
        assertEquals(2, vm.uiState.value.crystalRefillMinutes)
        val refreshesBefore = economy.calls.count { it == "wallet" }
        now += 65_000
        advanceTimeBy(1_001)
        assertEquals(5, vm.uiState.value.crystals)
        assertEquals(null, vm.uiState.value.crystalRefillSecondsLeft)
        assertEquals(refreshesBefore + 1, economy.calls.count { it == "wallet" })
    }

    @Test
    fun playgroundShowsTheRealDailyStripAndStreak() = test {
        daily.days = listOf(
            DailyDay("2026-11-26", "d26", "t", 10, "easy", isCompleted = true, isToday = true),
            DailyDay("2026-11-25", "d25", "t", 10, "easy", isCompleted = false, isToday = false),
            DailyDay("2026-11-24", "d24", "t", 10, "easy", isCompleted = true, isToday = false),
        )
        economy.wallet.value = Wallet(crystals = 5, hints = 3, streakCount = 4, streakFreezes = 1, streakFreezeCap = 2)
        val tokens = TokenManager(MapSettings()).apply { accessToken = "t" }
        val users = UserRepositoryImpl(UserApiService(createHttpClient(MockEngine { error("no network") }, createJson(), tokens)))
        val vm = PlaygroundViewModel(tokens, SessionManager(tokens, GetMyProfile(users), economy, campaign, drafts, FakePlaylistRepository(), NoGuestAuth, FakeOfflineRepository()), GetWallet(economy), ObserveWallet(economy), TimeProvider { 1_000_000L }, GetDailyDays(daily), GetCampaignProgress(campaign), ObserveCampaignProgress(campaign), drafts)
        created += vm
        runCurrent()
        val state = vm.uiState.value
        assertEquals(true, state.isDailySolved)
        assertEquals(DailyDayStatus.SOLVED, state.dailyStatusOf("2026-11-26"))
        assertEquals(DailyDayStatus.MISSED, state.dailyStatusOf("2026-11-25"))
        assertEquals(DailyDayStatus.SOLVED, state.dailyStatusOf("2026-11-24"))
        assertEquals(DailyDayStatus.UNKNOWN, state.dailyStatusOf("2026-11-23"))
        assertEquals(4, state.streakCount)
        assertEquals(1, state.streakFreezes)
        assertEquals(false, state.copy(today = "2026-01-10").canPlayDaily("2026-01-04"))
        assertEquals(true, state.copy(today = "2026-01-10").canPlayDaily("2026-01-05"))
    }

    // ---------- campaign and home (S2) ----------

    private fun TestScope.playground(loggedIn: Boolean = true): PlaygroundViewModel {
        val tokens = TokenManager(MapSettings()).apply { if (loggedIn) accessToken = "t" else setGuestMode() }
        val users = UserRepositoryImpl(UserApiService(createHttpClient(MockEngine { error("no network") }, createJson(), tokens)))
        val vm = PlaygroundViewModel(
            tokens, SessionManager(tokens, GetMyProfile(users), economy, campaign, drafts, FakePlaylistRepository(), NoGuestAuth, FakeOfflineRepository()), GetWallet(economy), ObserveWallet(economy),
            TimeProvider { 1_000_000L }, GetDailyDays(daily), GetCampaignProgress(campaign), ObserveCampaignProgress(campaign), drafts,
        )
        created += vm
        runCurrent()
        return vm
    }

    @Test
    fun homeShowsTheServersCurrentLevelAndNoResumeCardWithoutADraft() = test {
        campaign = FakeCampaign(progress(current = 7))
        val state = playground().uiState.value
        assertEquals(7, state.currentLevelNumber)
        assertEquals("level-007", state.currentLevelId)
        assertEquals(10, state.currentLevelSize)
        assertEquals(false, state.hasDraft)
    }

    @Test
    fun homeShowsTheResumeCardOnlyWithARealDraft() = test {
        val vm = playground()
        assertEquals(false, vm.uiState.value.hasDraft)
        drafts.save(GameDraft(gameId = "level-004", size = 15, progressPercent = 40, savedAtMillis = 1))
        runCurrent()
        assertEquals(true, vm.uiState.value.hasDraft)
        assertEquals(15, vm.uiState.value.draftSize)
        assertEquals(40, vm.uiState.value.draftProgress)
        drafts.clear("level-004")
        runCurrent()
        assertEquals(false, vm.uiState.value.hasDraft)
    }

    @Test
    fun homeWithEveryLevelSolvedHasNoLevelToContinue() = test {
        campaign = FakeCampaign(progress(current = null))
        val state = playground().uiState.value
        assertEquals(true, state.isCampaignFinished)
        assertEquals(null, state.currentLevelId)
    }

    @Test
    fun guestsStartOnLevelOneWithoutAServerCall() = test {
        val state = playground(loggedIn = false).uiState.value
        assertEquals(1, state.currentLevelNumber)
        assertEquals(0, campaign.loads)
    }

    @Test
    fun aLockedLevelDoesNotStart() = test {
        campaign = FakeCampaign(progress(current = 3))
        val vm = vm("level-005")
        assertEquals(GamePhase.ERROR, vm.state.value.phase)
        assertEquals(ErrorCode.LEVEL_LOCKED, vm.state.value.error)
        assertTrue(economy.calls.none { it.startsWith("start") })
        // Solved and current levels open.
        assertEquals(GamePhase.PLAYING, vm("level-002").state.value.phase)
        assertEquals(GamePhase.PLAYING, vm("level-003").state.value.phase)
    }

    @Test
    fun winningALevelOffersTheNextOneAndMovesHomeOn() = test {
        campaign = FakeCampaign(progress(current = 3))
        val home = playground()
        assertEquals(3, home.uiState.value.currentLevelNumber)
        val vm = vm("level-003")
        assertEquals(3, vm.state.value.campaignLevel)
        campaign.next = progress(current = 4)
        vm.selectColor(1); vm.onCellClicked(0, 0); vm.onCellClicked(0, 1)
        runCurrent()
        assertEquals(GamePhase.WON, vm.state.value.phase)
        assertEquals("level-004", vm.state.value.nextLevelId)
        assertEquals(4, home.uiState.value.currentLevelNumber)
    }

    @Test
    fun theLastLevelAndNonCampaignWinsOfferNoNextLevel() = test {
        campaign = FakeCampaign(progress(current = 150))
        campaign.next = progress(current = null)
        val last = vm("level-150")
        last.selectColor(1); last.onCellClicked(0, 0); last.onCellClicked(0, 1)
        runCurrent()
        assertEquals(GamePhase.WON, last.state.value.phase)
        assertEquals(null, last.state.value.nextLevelId)

        val community = vm("p1")
        community.selectColor(1); community.onCellClicked(0, 0); community.onCellClicked(0, 1)
        runCurrent()
        assertEquals(null, community.state.value.campaignLevel)
        assertEquals(null, community.state.value.nextLevelId)
    }

    @Test
    fun aWinClearsThatGamesDraft() = test {
        drafts.save(GameDraft(gameId = "p1", size = 2, progressPercent = 50, savedAtMillis = 1))
        val vm = vm("p1")
        vm.selectColor(1); vm.onCellClicked(0, 0); vm.onCellClicked(0, 1)
        runCurrent()
        assertEquals(null, drafts.draft.value)
    }

    @Test
    fun onlyNamedLevelsAndDailiesHaveAnAnswerToReveal() = test {
        assertEquals(null, vm("p1").state.value.answer, "a community post keeps its own title")
        daily = FakeDaily(title = "Daily 1970-01-01")
        assertEquals(null, vm("daily-today").state.value.answer)
        daily = FakeDaily(title = "Tree")
        assertEquals("Tree", vm("daily-today").state.value.answer?.text)
    }

    // region S4: resume and pause

    private val big = listOf(listOf(1, 1, 1), listOf(0, 0, 0), listOf(0, 0, 0))

    /** Leaves the game the way navigation does (the ViewModel's store is cleared). */
    private fun leave(vm: GameViewModel) {
        val store = ViewModelStore()
        ViewModelProvider.create(store, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T = vm as T
        })[GameViewModel::class]
        store.clear()
    }

    @Test
    fun everyMoveWritesTheDraftAndLeavingKeepsItsSessionOpen() = test {
        val vm = vm("p1", grid = big)
        vm.selectColor(1); vm.onCellClicked(0, 0)
        vm.mistake(1)
        val draft = drafts.draft.value!!
        assertEquals("p1", draft.gameId)
        assertEquals("p1", draft.puzzleId)
        assertEquals("s1", draft.sessionId)
        assertEquals(1, draft.mistakes)
        assertEquals("classic", draft.mode)
        assertEquals(33, draft.progressPercent)
        // The wrong cell, plus the rest of the column the fill finished.
        assertEquals(listOf(listOf(1, 0, 0), listOf(-1, -1, 0), listOf(-1, 0, 0)), draft.userGrid)
        leave(vm)
        runCurrent()
        assertEquals(false, "abandon" in economy.calls)
    }

    @Test
    fun leavingWithoutAMoveAbandonsAndKeepsTheOtherGamesDraft() = test {
        drafts.save(GameDraft(gameId = "level-004", size = 15, progressPercent = 40, savedAtMillis = 1))
        val vm = vm("p1", grid = big)
        leave(vm)
        runCurrent()
        assertEquals("level-004", drafts.draft.value?.gameId)
        assertTrue("abandon" in economy.calls)
    }

    @Test
    fun aDraftContinuesInItsOwnSessionWithBoardTimeAndMistakes() = test {
        val first = vm("p1", grid = big)
        first.selectColor(1); first.onCellClicked(0, 0)
        advanceTimeBy(7_500)
        first.mistake(1)
        leave(first)
        runCurrent()
        economy.calls.clear()

        val vm = vm("p1", grid = big)
        val state = vm.state.value
        assertEquals(GamePhase.PLAYING, state.phase)
        assertEquals(listOf("get:s1"), economy.calls.filter { it.startsWith("get") || it.startsWith("start") })
        assertEquals(1, state.userGrid[0][0])
        assertEquals(1, state.mistakes)
        assertEquals(7L, state.timeElapsed)
        // The mistake cell stays settled: tapping it again costs nothing.
        vm.mistake(1)
        assertEquals(1, vm.state.value.mistakes)
        // The win completes the same session with the restored mistakes.
        vm.selectColor(1); vm.onCellClicked(0, 1); vm.onCellClicked(0, 2)
        runCurrent()
        assertEquals(GamePhase.WON, vm.state.value.phase)
        assertTrue("complete:1" in economy.calls)
        assertEquals(null, drafts.draft.value)
    }

    @Test
    fun aClosedSessionDropsTheDraftAndStartsOver() = test {
        drafts.save(GameDraft(gameId = "p1", size = 3, progressPercent = 33, savedAtMillis = 1, userGrid = listOf(listOf(1, 0, 0), listOf(0, 0, 0), listOf(0, 0, 0)), sessionId = "old", mode = "classic", puzzleId = "p1"))
        economy.sessionLookup = Resource.Error(AppError(ErrorCode.SESSION_CLOSED))
        val vm = vm("p1", grid = big)
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals(0, vm.state.value.userGrid[0][0])
        assertTrue("start:classic" in economy.calls)
        assertEquals(null, drafts.draft.value)
    }

    @Test
    fun aNetworkErrorWhileResumingKeepsTheDraftForARetry() = test {
        drafts.save(GameDraft(gameId = "p1", size = 3, progressPercent = 33, savedAtMillis = 1, userGrid = listOf(listOf(1, 0, 0), listOf(0, 0, 0), listOf(0, 0, 0)), sessionId = "s1", mode = "classic", puzzleId = "p1"))
        economy.sessionLookup = Resource.Error(AppError(ErrorCode.NETWORK))
        val vm = vm("p1", grid = big)
        assertEquals(GamePhase.ERROR, vm.state.value.phase)
        assertEquals("s1", drafts.draft.value?.sessionId)
        economy.sessionLookup = null
        vm.retry()
        runCurrent()
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals(1, vm.state.value.userGrid[0][0])
    }

    @Test
    fun yesterdaysDailyTodayDraftIsNotRestoredOnTodaysPuzzle() = test {
        drafts.save(GameDraft(gameId = "daily-today", size = 2, progressPercent = 50, savedAtMillis = 1, userGrid = listOf(listOf(1, 0), listOf(0, 0)), sessionId = "s0", mode = "classic", puzzleId = "daily-yesterday"))
        val vm = vm("daily-today")
        assertEquals(0, vm.state.value.userGrid[0][0])
        assertEquals(false, economy.calls.any { it.startsWith("get:") })
    }

    @Test
    fun aDraftInAnotherModeOnlyContinuesFromTheResumeEntry() = test {
        val hardcoreDraft = GameDraft(gameId = "p1", size = 3, progressPercent = 33, savedAtMillis = 1, userGrid = listOf(listOf(1, 0, 0), listOf(0, 0, 0), listOf(0, 0, 0)), sessionId = "s1", mode = "hardcore", puzzleId = "p1")
        economy.sessionLookup = Resource.Success(PlaySession("s1", GameMode.HARDCORE, 0, 0, 0, 0, false, false, false, puzzleId = "p1"))
        drafts.save(hardcoreDraft)
        val fresh = vm("p1", grid = big)
        assertEquals(GameMode.CLASSIC, fresh.state.value.mode)
        assertEquals(0, fresh.state.value.userGrid[0][0])
        drafts.save(hardcoreDraft)
        val resumed = vm("p1", grid = big, resume = true)
        assertEquals(GameMode.HARDCORE, resumed.state.value.mode)
        assertEquals(1, resumed.state.value.userGrid[0][0])
    }

    @Test
    fun aRandomBoardComesBackOnlyWhenResumed() = test {
        val first = vm("random-5", loggedIn = false)
        val solution = first.state.value.puzzle!!.grid
        val (r, c) = solution.indices.flatMap { r -> solution[r].indices.map { r to it } }.first { (r, c) -> solution[r][c] > 0 }
        first.selectColor(1); first.onCellClicked(r, c)
        leave(first)
        assertEquals(solution, drafts.draft.value?.puzzleGrid)

        val again = vm("random-5", loggedIn = false)
        assertEquals(0, again.state.value.userGrid[r][c])
        leave(again)
        val resumed = vm("random-5", loggedIn = false, resume = true)
        assertEquals(solution, resumed.state.value.puzzle?.grid)
        assertEquals(1, resumed.state.value.userGrid[r][c])
    }

    @Test
    fun theTimerStopsWhileTheScreenIsAwayAndSavesTheDraft() = test {
        val vm = vm("p1", grid = big)
        vm.selectColor(1); vm.onCellClicked(0, 0)
        advanceTimeBy(3_500)
        assertEquals(3L, vm.state.value.timeElapsed)
        vm.setScreenActive(false)
        assertEquals(3L, drafts.draft.value?.timeElapsed)
        advanceTimeBy(60_000)
        assertEquals(3L, vm.state.value.timeElapsed)
        vm.setScreenActive(true)
        advanceTimeBy(2_500)
        assertEquals(5L, vm.state.value.timeElapsed)
    }

    @Test
    fun aDraftSavedOnTheReviveSheetComesBackToIt() = test {
        drafts.save(GameDraft(gameId = "p1", size = 3, progressPercent = 0, savedAtMillis = 1, userGrid = listOf(listOf(0, 0, 0), listOf(-1, -1, -1), listOf(0, 0, 0)), mistakes = 3, sessionId = "s1", mode = "classic", puzzleId = "p1"))
        val vm = vm("p1", grid = big)
        assertEquals(GamePhase.OUT_OF_HEARTS, vm.state.value.phase)
    }

    // endregion
}


private const val PROFILE_JSON =
    """{"success":true,"data":{"id":"me","username":"me","email":"me@x","isPremium":false,"emailVerified":true,"stars":0,"streakCount":0}}"""

private class FakeAdService : AdService {
    var outcome = RewardedAdOutcome.EARNED
    var canRequest = true
    val shown = mutableListOf<String>()
    override fun start(onReady: () -> Unit) = onReady()
    override fun canRequestAds() = canRequest
    override fun isPrivacyOptionsRequired() = false
    override fun showPrivacyOptions(onDone: () -> Unit) = onDone()
    override fun showRewarded(userId: String, customData: String, onResult: (RewardedAdOutcome) -> Unit) {
        shown += "$userId|$customData"
        onResult(outcome)
    }
    override fun showInterstitial(onClosed: (InterstitialOutcome) -> Unit) {
        shown += "interstitial"
        onClosed(InterstitialOutcome.SHOWN)
    }
}

private class FakeBilling : StoreBilling {
    var listener: ((Entitlement) -> Unit)? = null
    override fun identify(appUserId: String?) = Unit
    override fun setEntitlementListener(listener: (Entitlement) -> Unit) { this.listener = listener }
    override fun fetchProducts(callback: (StoreOfferingsResult) -> Unit) = callback(StoreOfferingsResult())
    override fun purchase(productId: String, callback: (StorePurchaseResult) -> Unit) = callback(StorePurchaseResult())
    override fun restore(callback: (StorePurchaseResult) -> Unit) = callback(StorePurchaseResult())
}
