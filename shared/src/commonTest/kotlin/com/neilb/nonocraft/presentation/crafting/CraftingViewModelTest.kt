package com.neilb.nonocraft.presentation.crafting

import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.Resource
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

@OptIn(ExperimentalCoroutinesApi::class)
class CraftingViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val settings = MapSettings()
    private val created = mutableListOf<CraftingViewModel>()

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        try { body() } finally { created.forEach { it.viewModelScope.cancel() } }
    }

    private fun TestScope.vm(pro: Boolean = false): CraftingViewModel =
        CraftingViewModel(CraftDraftStore(settings), ObserveEntitlement(FakeMonetization(pro)), TimeProvider { 42L }).also {
            it.checkDispatcher = dispatcher
            created += it
            it.onEvent(E.Open(null))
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
}
