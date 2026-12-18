package com.neilb.nonocraft.presentation.crafting

import androidx.lifecycle.viewModelScope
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
import com.neilb.nonocraft.presentation.screens.crafting.CraftingUiEvent as E
import com.neilb.nonocraft.presentation.screens.crafting.CraftingViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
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

@OptIn(ExperimentalCoroutinesApi::class)
class CraftingViewModelTest {
    private val puzzles = FakePuzzles()
    private val dispatcher = StandardTestDispatcher()
    private val settings = MapSettings()
    private val created = mutableListOf<CraftingViewModel>()

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        try { body() } finally { created.forEach { it.viewModelScope.cancel() } }
    }

    private fun TestScope.vm(pro: Boolean = false, signedIn: Boolean = true): CraftingViewModel {
        val tokens = TokenManager(MapSettings()).apply { if (signedIn) accessToken = "t" else setGuestMode() }
        return CraftingViewModel(
            CraftDraftStore(settings), ObserveEntitlement(FakeMonetization(pro)), TimeProvider { 42L }, PublishPuzzle(puzzles), tokens,
        ).also {
            it.checkDispatcher = dispatcher
            created += it
            it.onEvent(E.Open(null))
            advanceUntilIdle()
        }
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
        vm.tap(0, 0); vm.tap(1, 1)
        assertNull(vm.uiState.value.check, "pending while the debounce runs")
        advanceUntilIdle()
        assertEquals(EditorCheck.Status.Ambiguous, vm.uiState.value.check?.status)
        vm.onEvent(E.SelectTool(EditorTool.Fill))
        vm.tap(4, 4)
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
}
