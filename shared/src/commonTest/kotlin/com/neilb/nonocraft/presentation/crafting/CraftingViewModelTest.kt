package com.neilb.nonocraft.presentation.crafting

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runCurrent
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.data.RecordingAnalytics
import com.neilb.nonocraft.domain.use_case.analytics.TrackEvent
import com.neilb.nonocraft.domain.engine.PuzzleEditor
import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.remote.dto.CreateCommentRequest
import com.neilb.nonocraft.data.remote.dto.CreatePuzzleRequest
import com.neilb.nonocraft.domain.model.Comment
import com.neilb.nonocraft.domain.model.CompletionResult
import com.neilb.nonocraft.domain.model.LikeResult
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.PuzzleRepository
import com.neilb.nonocraft.domain.use_case.puzzle.PublishPuzzle
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.CraftDraftStore
import com.neilb.nonocraft.domain.engine.EditorCheck
import com.neilb.nonocraft.domain.engine.EditorTool
import com.neilb.nonocraft.domain.engine.MirrorMode
import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.model.PurchaseResult
import com.neilb.nonocraft.domain.model.StoreProduct
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.domain.use_case.monetization.WatchRewardedAd
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.AdReward
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.model.AdRewardStatus
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.Wallet
import com.neilb.nonocraft.domain.platform.RewardedAdOutcome
import com.neilb.nonocraft.domain.repository.AdsRepository
import com.neilb.nonocraft.domain.repository.EconomyRepository
import com.neilb.nonocraft.presentation.library.testSession
import com.neilb.nonocraft.domain.model.AiBoard
import com.neilb.nonocraft.domain.model.AiFeature
import com.neilb.nonocraft.domain.model.AiFeatureQuota
import com.neilb.nonocraft.domain.model.AiGenerateProgress
import com.neilb.nonocraft.domain.model.AiHint
import com.neilb.nonocraft.domain.model.AiQuota
import com.neilb.nonocraft.domain.model.CellChange
import com.neilb.nonocraft.domain.repository.AiRepository
import com.neilb.nonocraft.domain.model.PuzzleOrigin
import com.neilb.nonocraft.presentation.model.MadeWith
import com.neilb.nonocraft.domain.use_case.ai.ColorizeDrawing
import com.neilb.nonocraft.domain.use_case.ai.GenerateAiPuzzle
import com.neilb.nonocraft.domain.use_case.ai.GetAiQuota
import com.neilb.nonocraft.domain.use_case.ai.PhotoToPuzzle
import com.neilb.nonocraft.domain.use_case.ai.SuggestDrawingFix
import com.neilb.nonocraft.presentation.screens.crafting.AiNotice
import com.neilb.nonocraft.data.FakeConfigRepository
import com.neilb.nonocraft.domain.use_case.config.ObserveRemoteConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import com.neilb.nonocraft.presentation.screens.crafting.CraftingUiEvent as E
import com.neilb.nonocraft.presentation.screens.crafting.CraftingViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import androidx.lifecycle.SavedStateHandle
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeMonetization(pro: Boolean) : MonetizationRepository {
    override val entitlement = MutableStateFlow(Entitlement(isPro = pro))
    override val isPro = MutableStateFlow(pro)
    override fun identify(userId: String?) = Unit
    override suspend fun products(): Resource<List<StoreProduct>> = Resource.Success(emptyList())
    override suspend fun purchase(productId: String): Resource<PurchaseResult> = error("unused")
    override suspend fun restore(): Resource<PurchaseResult> = error("unused")
}

private class FakePuzzles : PuzzleRepository {
    val created = mutableListOf<CreatePuzzleRequest>()
    var result: Resource<String> = Resource.Success("pz1")
    override suspend fun createPuzzle(request: CreatePuzzleRequest): Resource<String> { created += request; return result }
    override suspend fun getPuzzleById(id: String): Resource<Puzzle> = error("unused")
    override suspend fun getPuzzles(limit: Int?, offset: Int?, type: String?, difficulty: String?): Resource<List<Puzzle>> = error("unused")
    override suspend fun deletePuzzle(id: String): Resource<Unit> = error("unused")
    override suspend fun likePuzzle(id: String): Resource<LikeResult> = error("unused")
    override suspend fun completePuzzle(id: String): Resource<CompletionResult> = error("unused")
    override suspend fun playPuzzle(id: String): Resource<Unit> = error("unused")
}

private class FakeAds : AdsRepository {
    var outcome = RewardedAdOutcome.EARNED
    val shown = mutableListOf<String>()
    override var rewardedAvailable = true
    override val isPrivacyOptionsRequired = false
    override fun start() = Unit
    override suspend fun showPrivacyOptions() = Unit
    override suspend fun showRewarded(userId: String, customData: String): RewardedAdOutcome { shown += customData; return outcome }
    override suspend fun afterWinDismissed(isDaily: Boolean) = 0
}

/** Confirms every ad and adds the drawing to [ai]'s quota. */
private class AdEconomy(private val ai: FakeAi) : EconomyRepository {
    override val wallet = MutableStateFlow<Wallet?>(null)
    override suspend fun claimAd(ref: String, kind: AdRewardKind): Resource<AdReward?> {
        ai.remaining[AiFeature.Generate] = 1
        return Resource.Success(AdReward(kind, ref, AdRewardStatus.GRANTED, null))
    }
    override suspend fun refreshWallet() = error("unused")
    override suspend fun startSession(puzzleId: String, mode: GameMode) = error("unused")
    override suspend fun getSession(sessionId: String) = error("unused")
    override suspend fun complete(sessionId: String, timeSeconds: Long, mistakes: Int) = error("unused")
    override suspend fun fail(sessionId: String, timeSeconds: Long, mistakes: Int) = error("unused")
    override suspend fun abandon(sessionId: String) = error("unused")
    override suspend fun revive(sessionId: String, adRef: String?) = error("unused")
    override suspend fun hint(sessionId: String, board: List<List<Int>>) = error("unused")
    override fun clear() = Unit
}

private class FakeAi : AiRepository {
    var remaining = mutableMapOf(AiFeature.Generate to 3, AiFeature.Photo to 1, AiFeature.Colorize to 0, AiFeature.Hint to 1)
    var enabled = true
    var quotaIsPro = false
    var adDrawingsLeft = 0
    var generateDelay = 0L
    var generated: List<AiGenerateProgress> = emptyList()
    var hintResult: Resource<AiHint> = Resource.Success(AiHint(false, emptyList()))
    var photoResult: Resource<AiBoard> = Resource.Error(ErrorCode.AI_FAILED)
    var colorizeResult: Resource<AiBoard> = Resource.Error(ErrorCode.PREMIUM_REQUIRED)
    val calls = mutableListOf<String>()
    /** So many quota checks are refused before one gets through. */
    var quotaRefusals = 0
    override suspend fun quota(): Resource<AiQuota> = if (quotaRefusals-- > 0) Resource.Error(ErrorCode.RATE_LIMITED) else Resource.Success(
        AiQuota(enabled, quotaIsPro, remaining.mapValues { (_, n) -> AiFeatureQuota(0, n, n) }, null, adDrawingsLeft)
    )
    override fun generate(prompt: String, size: Int, colors: Int): Flow<AiGenerateProgress> { calls += "generate:$size:$colors"; return flow { delay(generateDelay); generated.forEach { emit(it) } } }
    override suspend fun photo(pixelsBase64: String, width: Int, height: Int, size: Int, colors: Int): Resource<AiBoard> { calls += "photo"; return photoResult }
    override suspend fun colorize(cells: List<List<Int>>, colors: Int, title: String?): Resource<AiBoard> { calls += "colorize:$title"; return colorizeResult }
    override suspend fun hint(cells: List<List<Int>>): Resource<AiHint> { calls += "hint"; return hintResult }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CraftingViewModelTest {
    private val puzzles = FakePuzzles()
    private val ai = FakeAi()
    private val ads = FakeAds()
    private lateinit var session: SessionManager
    private val config = FakeConfigRepository()
    private val dispatcher = StandardTestDispatcher()
    private val settings = MapSettings()
    private val created = mutableListOf<CraftingViewModel>()

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        session = testSession(loggedIn = true)
        try { body() } finally { created.forEach { it.viewModelScope.cancel() } }
    }

    private val analytics = RecordingAnalytics()

    private fun TestScope.vm(pro: Boolean = false, signedIn: Boolean = true, handle: SavedStateHandle = SavedStateHandle()): CraftingViewModel {
        val tokens = TokenManager(MapSettings()).apply { if (signedIn) accessToken = "t" else setGuestMode() }
        return CraftingViewModel(
            CraftDraftStore(settings), ObserveEntitlement(FakeMonetization(pro)), TimeProvider { 42L }, PublishPuzzle(puzzles), tokens,
            GetAiQuota(ai), GenerateAiPuzzle(ai), PhotoToPuzzle(ai), ColorizeDrawing(ai), SuggestDrawingFix(ai),
            ObserveRemoteConfig(config), WatchRewardedAd(ads, AdEconomy(ai), session), handle, track = TrackEvent(analytics),
        ).also {
            it.checkDispatcher = dispatcher
            created += it
            it.onEvent(E.Open(null))
            advanceUntilIdle()
        }
    }

    @Test
    fun aNewDrawingIsReportedOnceAndASavedOneNotAgain() = test {
        val vm = vm()
        vm.onEvent(E.SetSize(15))
        assertTrue(analytics.events.isEmpty(), "an empty board isn't a drawing")
        repeat(3) { vm.tap(0, it) }
        assertEquals(listOf("drawing_started"), analytics.events.map { it.name })
        vm.onEvent(E.Save)
        val saved = vm.uiState.value.draftId
        vm.onEvent(E.NewBoard)
        vm.onEvent(E.OpenDraft(saved!!))
        vm.tap(1, 1)
        assertEquals(1, analytics.events.size)
    }

    @Test
    fun openingAnotherDrawingWhileTheAiDrawsKeepsBoth() = test {
        val vm = vm()
        vm.tap(0, 0)
        vm.onEvent(E.Save)
        val saved = vm.uiState.value.draftId!!
        vm.onEvent(E.NewBoard)
        ai.generateDelay = 5_000
        val picture = List(10) { List(10) { 1 } }
        ai.generated = listOf(AiGenerateProgress.Done(AiBoard("Cat", listOf("#FFFFFF", "#000000"), picture)))
        vm.onEvent(E.SetAiPrompt("cat"))
        vm.onEvent(E.GenerateFromPrompt)
        runCurrent()
        vm.onEvent(E.OpenDraft(saved))
        assertTrue(vm.uiState.value.ai.isRunning, "progress and Cancel stay on screen")
        assertTrue(vm.uiState.value.ai.isAdReady)
        advanceUntilIdle()
        assertEquals(picture, vm.uiState.value.cells)
        assertEquals(null, vm.uiState.value.draftId)
        assertEquals(1, vm.uiState.value.drafts.size)
        vm.onEvent(E.OpenDraft(saved))
        assertEquals(1, vm.uiState.value.filledCount)
    }

    @Test
    fun aPlayersOwnColourIsAddedOnceAndSelected() = test {
        val vm = vm()
        vm.onEvent(E.SetColored(true))
        val before = vm.uiState.value.palette.size
        vm.onEvent(E.AddColor("#12ab9f"))
        assertEquals("#12AB9F", vm.uiState.value.palette.last())
        assertEquals(before, vm.uiState.value.selectedColor)
        vm.onEvent(E.SelectColor(1))
        vm.onEvent(E.AddColor("#12AB9F"))
        vm.onEvent(E.AddColor("teal"))
        assertEquals(before + 1, vm.uiState.value.palette.size)
        assertEquals(before, vm.uiState.value.selectedColor)
        repeat(20) { vm.onEvent(E.AddColor("#0000" + (it + 16).toString(16))) }
        assertEquals(PuzzleEditor.MAX_COLORS + 1, vm.uiState.value.palette.size)
        assertFalse(vm.uiState.value.canAddColor)
    }

    @Test
    fun aRemovedColourLeavesTheBoardAndUndoBringsItBack() = test {
        val vm = vm()
        vm.onEvent(E.SetColored(true))
        val palette = vm.uiState.value.palette
        for (color in 1..3) { vm.onEvent(E.SelectColor(color)); vm.onEvent(E.StrokeStart(0, color)); vm.onEvent(E.StrokeEnd) }
        vm.onEvent(E.SelectColor(2))
        vm.onEvent(E.RemoveSelectedColor)
        assertEquals(palette.filterIndexed { i, _ -> i != 2 }, vm.uiState.value.palette)
        assertEquals(listOf(1, 0, 2), vm.uiState.value.cells[0].subList(1, 4))
        vm.onEvent(E.Undo)
        assertEquals(palette, vm.uiState.value.palette)
        assertEquals(listOf(1, 2, 3), vm.uiState.value.cells[0].subList(1, 4))
        repeat(20) { vm.onEvent(E.RemoveSelectedColor) }
        assertEquals(3, vm.uiState.value.palette.size)
        assertTrue(vm.uiState.value.selectedColor in 1..2)
    }

    @Test
    fun aFreshPurchaseUnlocksTheAiToolsWithoutReopeningThePage() = test {
        val vm = vm(pro = true)
        // The server hasn't heard of the purchase yet: no lock and no "daily limit".
        assertTrue(vm.uiState.value.isQuotaPending)
        assertFalse(vm.uiState.value.isProOnly(AiFeature.Colorize))
        drawFrame(vm)
        vm.onEvent(E.Colorize)
        advanceUntilIdle()
        assertEquals(ErrorCode.PRO_PENDING, vm.uiState.value.ai.error)
        assertFalse(vm.uiState.value.showPaywall)
        // It has now: the same tap works.
        ai.quotaIsPro = true
        ai.remaining[AiFeature.Colorize] = 20
        vm.onEvent(E.Colorize)
        advanceUntilIdle()
        assertTrue(ai.calls.any { it.startsWith("colorize") })
    }

    @Test
    fun aBoardSavedOnLeavingReopensAfterProcessDeath() = test {
        val handle = SavedStateHandle()
        val before = vm(handle = handle)
        drawFrame(before)
        before.onEvent(E.Leave)
        advanceUntilIdle()
        val savedId = before.uiState.value.draftId
        assertNotNull(savedId)

        // Android restores the handle into a new ViewModel; the route still says "new board".
        val restored = vm(handle = handle)

        assertEquals(savedId, restored.uiState.value.draftId)
        assertEquals(before.uiState.value.cells, restored.uiState.value.cells)
        assertEquals(0, vm().uiState.value.filledCount)
    }

    /** A 5×5 frame: line logic solves it to one answer. */
    private fun TestScope.drawFrame(vm: CraftingViewModel) {
        vm.onEvent(E.SetSize(5))
        for (i in 0 until 5) { vm.tap(0, i); vm.tap(4, i) }
        for (i in 1 until 4) { vm.tap(i, 0); vm.tap(i, 4) }
        advanceUntilIdle()
    }

    private fun CraftingViewModel.tap(r: Int, c: Int) { onEvent(E.StrokeStart(r, c)); onEvent(E.StrokeEnd) }

    @Test
    fun aStrokeIsOneUndoStepAndRedoBringsItBack() = test {
        val vm = vm()
        vm.onEvent(E.StrokeStart(0, 0))
        vm.onEvent(E.StrokeMove(0, 1))
        vm.onEvent(E.StrokeMove(0, 2))
        vm.onEvent(E.StrokeEnd)
        assertEquals(listOf(1, 1, 1), vm.uiState.value.cells[0].take(3))
        vm.onEvent(E.Undo)
        assertEquals(0, vm.uiState.value.filledCount)
        assertFalse(vm.uiState.value.canUndo)
        vm.onEvent(E.Redo)
        assertEquals(3, vm.uiState.value.filledCount)
    }

    @Test
    fun penOnAFilledCellErasesForTheWholeStroke() = test {
        val vm = vm()
        vm.tap(0, 0); vm.tap(0, 1)
        vm.onEvent(E.StrokeStart(0, 0))
        vm.onEvent(E.StrokeMove(0, 1))
        vm.onEvent(E.StrokeEnd)
        assertEquals(0, vm.uiState.value.filledCount)
    }

    @Test
    fun mirrorAndFillWork() = test {
        val vm = vm()
        vm.onEvent(E.SetMirror(MirrorMode.Both))
        vm.tap(0, 0)
        val s = vm.uiState.value
        assertEquals(setOf(0 to 0, 0 to 9, 9 to 0, 9 to 9), s.cells.flatMapIndexed { r, row -> row.mapIndexedNotNull { c, v -> if (v > 0) r to c else null } }.toSet())
        vm.onEvent(E.SetMirror(MirrorMode.Off))
        vm.onEvent(E.SelectTool(EditorTool.Fill))
        vm.tap(5, 5)
        assertEquals(100, vm.uiState.value.filledCount)
    }

    @Test
    fun freePlayersHitThePaywallAbove15AndProGoesTo30() = test {
        val free = vm(pro = false)
        free.onEvent(E.SetSize(20))
        assertEquals(10, free.uiState.value.size)
        assertTrue(free.uiState.value.showPaywall)
        free.onEvent(E.PaywallShown)
        free.onEvent(E.SetSize(15))
        assertEquals(15, free.uiState.value.size)

        val pro = vm(pro = true)
        pro.onEvent(E.SetSize(30))
        assertEquals(30, pro.uiState.value.size)
        assertFalse(pro.uiState.value.showPaywall)
    }

    @Test
    fun liveCheckSettlesAfterEdits() = test {
        val vm = vm()
        vm.onEvent(E.SetSize(5))
        for (i in 0 until 5) vm.tap(i, i)
        assertTrue(vm.uiState.value.isChecking, "pending while the debounce runs")
        advanceUntilIdle()
        assertEquals(EditorCheck.Status.Ambiguous, vm.uiState.value.check?.status)
        // The next cell doesn't take the message away; only a new result after a pause changes it.
        vm.tap(0, 1)
        advanceTimeBy(900)
        vm.tap(0, 1)
        advanceTimeBy(900)
        assertTrue(vm.uiState.value.isChecking)
        assertEquals(EditorCheck.Status.Ambiguous, vm.uiState.value.check?.status)
        assertTrue(vm.uiState.value.canShowGuessCells)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isChecking)
        vm.onEvent(E.SelectTool(EditorTool.Fill))
        vm.tap(4, 0)
        advanceUntilIdle()
        assertEquals(EditorCheck.Status.Solvable, vm.uiState.value.check?.status)
    }

    @Test
    fun colourModeKeepsTheDrawingAndMonoFoldsColours() = test {
        val vm = vm()
        vm.onEvent(E.SetColored(true))
        vm.onEvent(E.SelectColor(3))
        vm.tap(0, 0)
        assertEquals(3, vm.uiState.value.cells[0][0])
        assertEquals(vm.uiState.value.palette.size, vm.uiState.value.paletteArgb.size)
        vm.onEvent(E.SetColored(false))
        assertEquals(1, vm.uiState.value.cells[0][0])
        assertEquals(1, vm.uiState.value.selectedColor)
        vm.onEvent(E.Undo)
        assertEquals(3, vm.uiState.value.cells[0][0])
    }

    @Test
    fun comingBackToTheScreenKeepsTheBoard() = test {
        val vm = vm()
        vm.tap(1, 1)
        vm.onEvent(E.Leave) // paywall on top: saved
        vm.onEvent(E.Open(null)) // screen re-enters composition
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.cells[1][1])
        vm.onEvent(E.NewBoard)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.filledCount)
        assertEquals(1, vm.uiState.value.drafts.size)
    }

    @Test
    fun draftsSaveReopenAndDelete() = test {
        val vm = vm()
        vm.onEvent(E.Save)
        assertTrue(vm.uiState.value.drafts.isEmpty(), "an empty board isn't saved")
        vm.tap(2, 3)
        vm.onEvent(E.SetTitle("Heart"))
        vm.onEvent(E.Leave)
        advanceUntilIdle()
        val id = assertNotNull(vm.uiState.value.draftId)
        assertFalse(vm.uiState.value.isDirty)
        vm.onEvent(E.SetTitle("Heart"))
        assertFalse(vm.uiState.value.isDirty, "the same title echoed back is no change")

        // A new ViewModel (process death) reads the same store.
        val again = vm()
        assertEquals(listOf("Heart"), again.uiState.value.drafts.map { it.title })
        again.onEvent(E.OpenDraft(id))
        advanceUntilIdle()
        assertEquals(1, again.uiState.value.cells[2][3])
        assertEquals("Heart", again.uiState.value.title)
        again.onEvent(E.DeleteDraft(id))
        advanceUntilIdle()
        assertTrue(again.uiState.value.drafts.isEmpty())
        assertNull(again.uiState.value.draftId)
    }

    @Test
    fun publishSendsTheBoardAndDropsTheLocalDraft() = test {
        val vm = vm()
        drawFrame(vm)
        vm.onEvent(E.SetTitle("  Frame "))
        vm.onEvent(E.SetDescription("square"))
        vm.onEvent(E.Save)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.drafts.size)
        assertTrue(vm.uiState.value.canPublish)
        vm.onEvent(E.OpenPublish)
        vm.onEvent(E.Publish)
        advanceUntilIdle()
        val sent = puzzles.created.single()
        assertEquals("Frame", sent.title)
        assertEquals("square", sent.description)
        assertEquals("community", sent.type)
        assertEquals(5, sent.size)
        assertEquals(vm.uiState.value.cells, sent.grid.cells)
        assertEquals("pz1", vm.uiState.value.publish?.publishedId)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.drafts.isEmpty(), "the published board leaves the drafts")
        vm.onEvent(E.DismissPublish)
        assertNull(vm.uiState.value.publish)
        assertEquals(0, vm.uiState.value.filledCount, "a fresh board after publishing")
    }

    @Test
    fun publishNeedsASolvableBoardATitleAndAnAccount() = test {
        val vm = vm()
        vm.onEvent(E.SetSize(5))
        vm.tap(0, 0); vm.tap(1, 1)
        advanceUntilIdle()
        vm.onEvent(E.OpenPublish)
        assertNull(vm.uiState.value.publish, "ambiguous boards can't open the sheet")

        drawFrame(vm.also { it.onEvent(E.Clear) })
        vm.onEvent(E.OpenPublish)
        vm.onEvent(E.Publish)
        advanceUntilIdle()
        assertTrue(puzzles.created.isEmpty(), "no title, nothing sent")

        val guest = vm(signedIn = false)
        drawFrame(guest)
        guest.onEvent(E.SetTitle("Frame"))
        guest.onEvent(E.OpenPublish)
        assertFalse(guest.uiState.value.isSignedIn)
        guest.onEvent(E.Publish)
        advanceUntilIdle()
        assertTrue(puzzles.created.isEmpty(), "guests are asked to sign in")
    }

    @Test
    fun aRefusedPublishKeepsTheBoardAndShowsTheCode() = test {
        puzzles.result = Resource.Error(AppError(ErrorCode.PUZZLE_NOT_UNIQUE, 403))
        val vm = vm()
        drawFrame(vm)
        vm.onEvent(E.SetTitle("Frame"))
        vm.onEvent(E.OpenPublish)
        vm.onEvent(E.Publish)
        advanceUntilIdle()
        assertEquals(ErrorCode.PUZZLE_NOT_UNIQUE, vm.uiState.value.publish?.error)
        assertEquals(16, vm.uiState.value.filledCount)
        vm.onEvent(E.DismissPublish)
        assertEquals(16, vm.uiState.value.filledCount)
    }

    @Test
    fun anUnverifiedEmailAsksForTheCodeThenPublishesAgain() = test {
        puzzles.result = Resource.Error(AppError(ErrorCode.EMAIL_NOT_VERIFIED, 403))
        val vm = vm()
        drawFrame(vm)
        vm.onEvent(E.SetTitle("Frame"))
        vm.onEvent(E.OpenPublish)
        vm.onEvent(E.Publish)
        advanceUntilIdle()
        assertEquals(true, vm.uiState.value.publish?.needsEmailVerification)
        assertNull(vm.uiState.value.publish?.error, "the code sheet, not an error")

        vm.onEvent(E.DismissEmailVerification)
        assertEquals(false, vm.uiState.value.publish?.needsEmailVerification)

        puzzles.result = Resource.Success("pz2")
        vm.onEvent(E.EmailVerified)
        advanceUntilIdle()
        assertEquals(2, puzzles.created.size, "published again after the code")
        assertEquals("pz2", vm.uiState.value.publish?.publishedId)
    }

    @Test
    fun aGeneratedBoardReplacesTheBoardAsOneUndoStep() = test {
        val stairs = List(5) { r -> List(5) { c -> if (c <= r) 1 else 0 } }
        ai.generated = listOf(
            AiGenerateProgress.Attempt(1, 5),
            AiGenerateProgress.Done(AiBoard("Stairs", listOf("#FFFFFF", "#000000"), stairs)),
        )
        val vm = vm()
        vm.onEvent(E.SetSize(5))
        vm.tap(0, 4)
        assertTrue(vm.uiState.value.ai.isAvailable)
        vm.onEvent(E.OpenAiPrompt)
        vm.onEvent(E.SetAiPrompt("stairs"))
        vm.onEvent(E.GenerateFromPrompt)
        advanceUntilIdle()
        val s = vm.uiState.value
        assertEquals(stairs, s.cells)
        assertEquals("Stairs", s.title)
        assertFalse(s.ai.isPromptOpen)
        assertEquals(AiNotice.Applied, s.ai.notice)
        assertEquals(listOf("generate:5:2"), ai.calls)
        vm.onEvent(E.Undo)
        assertEquals(1, vm.uiState.value.filledCount, "undo brings the drawing back")
        assertEquals(MadeWith.HAND, vm.uiState.value.madeWith, "and what it says about itself")
        vm.onEvent(E.Redo)
        assertEquals(MadeWith.AI, vm.uiState.value.madeWith)
        vm.tap(0, 4)
        assertEquals(MadeWith.AI, vm.uiState.value.madeWith, "touching up AI art doesn't make it hand-drawn")
        vm.onEvent(E.Clear)
        assertEquals(MadeWith.HAND, vm.uiState.value.madeWith)
    }

    @Test
    fun aiColoursAreStatedAndTravelWithTheDraftAndThePost() = test {
        ai.remaining[AiFeature.Colorize] = 2
        val vm = vm(pro = true)
        vm.onEvent(E.SetSize(5))
        val stairs = List(5) { r -> List(5) { c -> if (c <= r) 1 else 0 } }
        for (r in 0..4) for (c in 0..r) vm.tap(r, c)
        assertEquals(stairs, vm.uiState.value.cells)
        ai.colorizeResult = Resource.Success(AiBoard("", listOf("#FFFFFF", "#FF0000", "#00FF00"), stairs))
        vm.onEvent(E.Colorize)
        advanceUntilIdle()
        assertEquals(MadeWith.HAND_AI_COLORS, vm.uiState.value.madeWith)
        vm.onEvent(E.SetTitle("Stairs"))
        vm.onEvent(E.Save)
        advanceUntilIdle()
        assertEquals(PuzzleOrigin.HAND to true, CraftDraftStore(settings).drafts.value.last().let { it.origin to it.isAiColored })
        vm.onEvent(E.OpenPublish)
        vm.onEvent(E.Publish)
        advanceUntilIdle()
        assertEquals("hand" to true, puzzles.created.last().let { it.origin to it.aiColored })
        vm.onEvent(E.SetColored(false))
        assertEquals(MadeWith.HAND, vm.uiState.value.madeWith, "the AI colours are gone")
    }

    @Test
    fun aFreePlayerOutOfAFeatureGetsThePaywallWithoutARequest() = test {
        ai.remaining[AiFeature.Photo] = 0
        val vm = vm()
        vm.onEvent(E.StartPhoto)
        assertTrue(vm.uiState.value.showPaywall)
        assertFalse(vm.uiState.value.ai.pickPhoto)
        vm.onEvent(E.PaywallShown)
        vm.tap(0, 0)
        advanceUntilIdle()
        vm.onEvent(E.Colorize) // not in the free plan
        assertTrue(vm.uiState.value.showPaywall)
        assertTrue(ai.calls.isEmpty())
    }

    @Test
    fun outOfDrawingsAnAdGivesOneMoreAndDrawsIt() = test {
        ai.remaining[AiFeature.Generate] = 0
        ai.adDrawingsLeft = 3
        ai.generated = listOf(AiGenerateProgress.Attempt(1, 1))
        val vm = vm()
        vm.onEvent(E.OpenAiPrompt)
        assertTrue(vm.uiState.value.ai.isPromptOpen)
        assertFalse(vm.uiState.value.showPaywall)
        vm.onEvent(E.SetAiPrompt("a cat"))
        vm.onEvent(E.GenerateFromPrompt)
        advanceUntilIdle()
        assertTrue(ads.shown.single().startsWith("drawing:"))
        assertEquals(listOf("generate:10:2"), ai.calls)
        assertFalse(vm.uiState.value.ai.isWatchingAd)
    }

    @Test
    fun aRefusedQuotaCheckIsRepeatedUntilTheNumberIsRight() = test {
        val vm = vm()
        advanceUntilIdle()
        ai.remaining[AiFeature.Generate] = 0
        ai.quotaRefusals = 2
        vm.onEvent(E.RefreshAi)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.ai.remaining(AiFeature.Generate))
    }

    @Test
    fun anAdClosedEarlyDrawsNothingAndSaysWhy() = test {
        ai.remaining[AiFeature.Generate] = 0
        ai.adDrawingsLeft = 3
        ads.outcome = RewardedAdOutcome.DISMISSED
        val vm = vm()
        vm.onEvent(E.OpenAiPrompt)
        vm.onEvent(E.SetAiPrompt("a cat"))
        vm.onEvent(E.GenerateFromPrompt)
        advanceUntilIdle()
        assertTrue(ai.calls.isEmpty())
        assertEquals(ErrorCode.AD_NOT_COMPLETED, vm.uiState.value.ai.error)
        assertTrue(vm.uiState.value.ai.isPromptOpen)
    }

    @Test
    fun withoutAnAdToOfferTheEmptyQuotaOpensThePaywall() = test {
        ai.remaining[AiFeature.Generate] = 0
        ai.adDrawingsLeft = 3
        ads.rewardedAvailable = false
        val vm = vm()
        vm.onEvent(E.OpenAiPrompt)
        assertTrue(vm.uiState.value.showPaywall)
    }

    @Test
    fun theAiHintAppliesItsChangesAndMarksThem() = test {
        val vm = vm()
        vm.onEvent(E.SetSize(5))
        // A diagonal: line logic can't tell it from any other order of the rows.
        for (i in 0 until 5) vm.tap(i, i)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canAskAiHint)
        ai.hintResult = Resource.Success(AiHint(false, listOf(CellChange(2, 2, 1, 0))))
        vm.onEvent(E.AskAiHint)
        advanceUntilIdle()
        val s = vm.uiState.value
        assertEquals(0, s.cells[2][2])
        assertEquals(setOf(2 * 5 + 2), s.ai.changedCells)
        assertEquals(AiNotice.Applied, s.ai.notice)
        vm.tap(0, 0)
        assertTrue(vm.uiState.value.ai.changedCells.isEmpty(), "the marks go with the next edit")
    }

    @Test
    fun theKillSwitchHidesAiAndAFailedPhotoKeepsTheBoard() = test {
        val vm = vm()
        vm.tap(0, 0)
        vm.onEvent(E.StartPhoto)
        assertTrue(vm.uiState.value.ai.pickPhoto)
        vm.onEvent(E.PhotoPickerShown)
        vm.onEvent(E.PhotoReady("AAAA", 60))
        advanceUntilIdle()
        assertEquals(ErrorCode.AI_FAILED, vm.uiState.value.ai.error)
        assertEquals(1, vm.uiState.value.filledCount)

        ai.enabled = false
        vm.onEvent(E.RefreshAi)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.ai.isAvailable)
        assertFalse(vm.uiState.value.canAskAiHint)
    }

    @Test
    fun aFastStrokeDrawsTheCellsItSkipped() = test {
        val vm = vm()
        vm.onEvent(E.StrokeStart(0, 0))
        vm.onEvent(E.StrokeMove(0, 4))
        vm.onEvent(E.StrokeEnd)
        assertEquals(listOf(1, 1, 1, 1, 1), vm.uiState.value.cells[0].take(5))
    }

    @Test
    fun remoteConfigKillSwitchHidesAiAndClosesThePrompt() = test {
        val vm = vm()
        assertTrue(vm.uiState.value.ai.isAvailable)
        vm.onEvent(E.OpenAiPrompt)
        assertTrue(vm.uiState.value.ai.isPromptOpen)

        config.config.value = config.config.value.copy(aiEnabled = false)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.ai.isAvailable)
        assertFalse(vm.uiState.value.ai.isPromptOpen)
        assertFalse(vm.uiState.value.canAskAiHint)

        // The quota still says enabled; only the config switch is back on.
        config.config.value = config.config.value.copy(aiEnabled = true)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.ai.isAvailable)
    }

    @Test
    fun everyRowAndColumnNeedsACellAndTheLineToolsFillOne() = test {
        val vm = vm()
        vm.onEvent(E.SetSize(5))
        vm.onEvent(E.SelectTool(EditorTool.Row))
        vm.tap(1, 3)
        advanceUntilIdle()
        val check = vm.uiState.value.check!!
        assertEquals(EditorCheck.Status.EmptyLines, check.status)
        assertEquals(setOf(0, 2, 3, 4), check.emptyRows)
        assertEquals(List(5) { 1 }, vm.uiState.value.cells[1])
        assertEquals(setOf(0, 2, 3, 4), vm.uiState.value.markedEmptyRows)
        assertFalse(vm.uiState.value.canPublish)
        vm.onEvent(E.SelectTool(EditorTool.Column))
        vm.tap(0, 0)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canPublish)
        // Publish right after a change checks the board as it is now, not the last result.
        vm.onEvent(E.SelectTool(EditorTool.Eraser))
        vm.tap(1, 4); vm.tap(1, 3)
        assertTrue(vm.uiState.value.canPublish)
        vm.onEvent(E.OpenPublish)
        advanceUntilIdle()
        assertNull(vm.uiState.value.publish)
        assertFalse(vm.uiState.value.canPublish)
        vm.onEvent(E.Undo); vm.onEvent(E.Undo)
        vm.onEvent(E.OpenPublish)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.publish)
        vm.onEvent(E.DismissPublish)
        vm.onEvent(E.SelectTool(EditorTool.Column))
        vm.tap(4, 0) // the same column again clears it
        assertEquals(4, vm.uiState.value.filledCount)
    }

    @Test
    fun aNewPictureLeavesTheSavedDraftAlone() = test {
        val stairs = List(5) { r -> List(5) { c -> if (c <= r) 1 else 0 } }
        ai.generated = listOf(AiGenerateProgress.Done(AiBoard("Stairs", listOf("#FFFFFF", "#000000"), stairs)))
        val vm = vm()
        vm.tap(0, 0)
        vm.onEvent(E.SetTitle("Mine"))
        vm.onEvent(E.Save)
        val saved = vm.uiState.value.draftId!!
        vm.onEvent(E.SetAiPrompt("stairs"))
        vm.onEvent(E.GenerateFromPrompt)
        advanceUntilIdle()
        assertEquals("Stairs", vm.uiState.value.title)
        vm.onEvent(E.Leave)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.drafts.size)
        assertEquals(1, vm.uiState.value.drafts.first { it.id == saved }.filledCount)
    }

    @Test
    fun clearingAlsoRemovesTheAiMarks() = test {
        val vm = vm()
        vm.onEvent(E.SetSize(5))
        for (i in 0 until 5) vm.tap(i, i)
        advanceUntilIdle()
        ai.hintResult = Resource.Success(AiHint(false, listOf(CellChange(2, 3, 0, 1))))
        vm.onEvent(E.AskAiHint)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.ai.changedCells.size)
        vm.onEvent(E.Clear)
        assertTrue(vm.uiState.value.ai.changedCells.isEmpty())
    }
}
