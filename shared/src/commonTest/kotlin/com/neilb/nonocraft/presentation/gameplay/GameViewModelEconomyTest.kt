package com.neilb.nonocraft.presentation.gameplay

import androidx.lifecycle.SavedStateHandle
import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.AppScope
import com.neilb.nonocraft.common.ErrorCode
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
import com.neilb.nonocraft.domain.use_case.economy.UseSessionHint
import com.neilb.nonocraft.domain.use_case.puzzle.GetPuzzle
import com.neilb.nonocraft.domain.use_case.user.GetMyProfile
import com.neilb.nonocraft.presentation.screens.gameplay.GamePhase
import com.neilb.nonocraft.presentation.screens.gameplay.GameViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.playground.PlaygroundViewModel
import kotlinx.coroutines.test.advanceTimeBy
import com.russhwolf.settings.MapSettings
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

private fun puzzle(id: String, grid: List<List<Int>> = GRID) = Puzzle(
    id = id, title = "t", description = null, userId = "other", username = null, size = grid.size,
    paletteHex = listOf("#FFFFFF", "#000000", "#FF0000"), grid = grid, type = "community", difficulty = null,
    isPublic = true, likeCount = 0, commentCount = 0, playCount = 0, isLiked = false, isCompleted = false,
    createdAt = null, dailyDate = null,
)

private class FakePuzzles(private val grid: List<List<Int>> = GRID) : PuzzleRepository {
    override suspend fun getPuzzleById(id: String): Resource<Puzzle> = Resource.Success(puzzle(id, grid))
    override suspend fun getPuzzles(limit: Int?, offset: Int?, type: String?, difficulty: String?): Resource<List<Puzzle>> = error("unused")
    override suspend fun createPuzzle(request: CreatePuzzleRequest): Resource<Puzzle> = error("unused")
    override suspend fun deletePuzzle(id: String): Resource<Unit> = error("unused")
    override suspend fun likePuzzle(id: String): Resource<LikeResult> = error("unused")
    override suspend fun unlikePuzzle(id: String): Resource<LikeResult> = error("unused")
    override suspend fun completePuzzle(id: String): Resource<CompletionResult> = error("unused")
    override suspend fun playPuzzle(id: String): Resource<Unit> = error("unused")
    override suspend fun getComments(puzzleId: String): Resource<List<Comment>> = error("unused")
    override suspend fun createComment(puzzleId: String, request: CreateCommentRequest): Resource<Comment> = error("unused")
}

private class FakeEconomy : EconomyRepository {
    val calls = mutableListOf<String>()
    var startResult: Resource<PlaySession>? = null
    var hearts = 3
    var isPro = false
    var hintsLeft = 2
    override val wallet = MutableStateFlow<Wallet?>(Wallet(crystals = 5, hints = 2))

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
        return Resource.Success(SessionResult(rating = if (mistakes == 0) 3 else 2, bestRating = 3, isNewBest = true, starsEarned = 3, totalStars = 10))
    }
    override suspend fun fail(sessionId: String, timeSeconds: Long, mistakes: Int): Resource<FailResult> {
        calls += "fail:$mistakes"
        return Resource.Success(FailResult(crystalsLost = if (isPro) 0 else 1, wallet = null))
    }
    override suspend fun abandon(sessionId: String): Resource<Unit> { calls += "abandon"; return Resource.Success(Unit) }
    override suspend fun revive(sessionId: String, adWatched: Boolean): Resource<PlaySession> {
        calls += "revive"
        return if (isPro) Resource.Success(session(GameMode.CLASSIC, revivesUsed = 1)) else Resource.Error(AppError(ErrorCode.AD_REQUIRED))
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
    private val created = mutableListOf<androidx.lifecycle.ViewModel>()

    /** Runs a test and then cancels every ViewModel's scope (the game timer loops while playing). */
    private fun test(body: suspend TestScope.() -> Unit): TestResult = runTest(dispatcher) {
        try { body() } finally { created.forEach { it.viewModelScope.cancel() } }
    }

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private fun TestScope.vm(gameId: String, mode: GameMode = GameMode.CLASSIC, loggedIn: Boolean = true, grid: List<List<Int>> = GRID): GameViewModel {
        val tokens = TokenManager(MapSettings()).apply { if (loggedIn) accessToken = "t" }
        val users = UserRepositoryImpl(UserApiService(createHttpClient(MockEngine { error("no network") }, createJson(), tokens)))
        val vm = GameViewModel(
            savedStateHandle = SavedStateHandle(mapOf("gameId" to gameId, "mode" to mode.apiName)),
            getPuzzle = GetPuzzle(FakePuzzles(grid)),
            startPlaySession = StartPlaySession(economy),
            completePlaySession = CompletePlaySession(economy),
            failPlaySession = FailPlaySession(economy),
            abandonPlaySession = AbandonPlaySession(economy),
            revivePlaySession = RevivePlaySession(economy),
            useSessionHint = UseSessionHint(economy),
            getWallet = GetWallet(economy),
            observeWallet = ObserveWallet(economy),
            tokenManager = tokens,
            sessionManager = SessionManager(tokens, GetMyProfile(users), economy),
            time = TimeProvider { 1_000_000L },
            appScope = AppScope(this),
        )
        created += vm
        runCurrent()
        return vm
    }

    /** Places a wrong fill on the empty bottom row. */
    private fun GameViewModel.mistake(col: Int) { selectColor(1); onCellClicked(1, col) }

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
        big.revive()
        runCurrent()
        assertEquals(ErrorCode.AD_REQUIRED, big.state.value.actionError)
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
        val vm = vm("p1", grid = listOf(listOf(1, 1, 1), listOf(0, 0, 0), listOf(0, 0, 0)))
        repeat(3) { vm.mistake(it) }
        assertEquals(GamePhase.OUT_OF_HEARTS, vm.state.value.phase)
        vm.revive()
        runCurrent()
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals(4, vm.state.value.heartsTotal)
        assertEquals(1, vm.state.value.currentLives)
        assertEquals(false, vm.state.value.canRevive)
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
        val vm = PlaygroundViewModel(tokens, SessionManager(tokens, GetMyProfile(users), economy), GetWallet(economy), ObserveWallet(economy), TimeProvider { now })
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
}
