package com.neilb.nonocraft.presentation.profile

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.model.LibraryList
import com.neilb.nonocraft.domain.use_case.library.GetLibraryPage
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
import com.neilb.nonocraft.domain.use_case.user.SetAvatarDrawing
import com.neilb.nonocraft.data.local.CraftDraftStore
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.CraftDraft
import com.russhwolf.settings.MapSettings
import com.neilb.nonocraft.presentation.library.FakeAvatarUsers
import com.neilb.nonocraft.presentation.library.FakeLibraryRepository
import com.neilb.nonocraft.presentation.library.awaitUntil
import com.neilb.nonocraft.presentation.library.libraryPuzzle
import com.neilb.nonocraft.presentation.library.testSession
import com.neilb.nonocraft.presentation.screens.avatar.AvatarPickerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AvatarPickerViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private val library = FakeLibraryRepository(
        lists = mapOf(
            LibraryList.SHARED to listOf(libraryPuzzle("mine")),
            LibraryList.SOLVED to listOf(libraryPuzzle("mine"), libraryPuzzle("s1")),
        ),
    )

    private val drafts = CraftDraftStore(MapSettings())
    private fun draft(id: String, cell: Int) =
        CraftDraft(id = id, size = 5, palette = listOf("#FFFFFF", "#111111"), cells = List(5) { List(5) { cell } }, updatedAt = 1)

    @Test
    fun aDraftIsUsedWithoutPublishingAndNewOnesShowUpOnTheNextOpening() = runTest(dispatcher) {
        drafts.save(draft("d1", 1)); drafts.save(draft("empty", 0))
        val vm = AvatarPickerViewModel(GetLibraryPage(library), SetAvatar(FakeAvatarUsers), SetAvatarDrawing(FakeAvatarUsers), drafts, testSession(true))
        assertEquals(listOf("d1"), vm.uiState.value.puzzles.map { it.id })
        assertEquals(false, vm.uiState.value.showsLoading)
        advanceUntilIdle()
        assertEquals(listOf("d1", "mine", "s1"), vm.uiState.value.puzzles.map { it.id })
        drafts.save(draft("d2", 1))
        vm.open()
        advanceUntilIdle()
        assertEquals(setOf("d1", "d2"), vm.uiState.value.puzzles.filter { it.isDraft }.map { it.id }.toSet())
        vm.pick("d1")
        awaitUntil { vm.uiState.value.isDone }
        assertEquals("drawn-d1", vm.uiState.value.currentPuzzleId)
        vm.closed()
        vm.open()
        advanceUntilIdle()
        assertEquals(false, vm.uiState.value.isDone)
    }

    @Test
    fun aFullPictureCoversTheCircleAndALoneSubjectDoesNot() {
        val full = Avatar(cells = List(6) { List(6) { 1 } }, colors = listOf(0xFF111111))
        val subject = Avatar(cells = List(6) { r -> List(6) { c -> if (r in 1..4 && c in 1..4) 1 else 0 } }, colors = listOf(0xFF111111))
        val scene = subject.copy(cells = subject.cells.dropLast(1) + listOf(List(6) { 1 }))
        assertEquals(listOf(true, false, false, true), listOf(full, subject, scene, scene.copy(background = 0xFFAACCFF)).map { it.coversCircle })
        val heart = Avatar(
            cells = listOf(listOf(1, 1, 0, 1, 1), List(5) { 1 }, List(5) { 1 }, listOf(0, 1, 1, 1, 0), listOf(0, 0, 1, 0, 0)),
            colors = listOf(0xFF111111), background = 0xFFAACCFF,
        )
        assertEquals(false, heart.coversCircle)
    }

    @Test
    fun aFrameHasThePicturesOwnColour() {
        val sky = 0xFFAACCFF
        val full = Avatar(cells = List(4) { r -> List(4) { if (r == 3) 2 else 1 } }, colors = listOf(sky, 0xFFCC8800))
        assertEquals(sky, full.frameColor(full.colors))
        val subject = Avatar(cells = List(4) { r -> List(4) { c -> if (r in 1..2 && c in 1..2) 1 else 0 } }, colors = listOf(0xFF111111))
        assertEquals(listOf(null, sky), listOf(subject, subject.copy(background = sky)).map { it.frameColor(it.colors) })
        // A white board is a plain one: the screen's own colour goes around it.
        assertEquals(listOf(null, sky), listOf(0xFFFFFFFF, sky).map { Avatar.ofDrawing(subject.cells, listOf(it, 0xFF111111)).background })
    }

    @Test
    fun ownPuzzlesComeFirstAndPickingClosesThePicker() = runTest(dispatcher) {
        val vm = AvatarPickerViewModel(GetLibraryPage(library), SetAvatar(FakeAvatarUsers), SetAvatarDrawing(FakeAvatarUsers), drafts, testSession(true))
        advanceUntilIdle()
        assertEquals(listOf("mine", "s1"), vm.uiState.value.puzzles.map { it.id })
        vm.pick("s1")
        assertEquals("s1", vm.uiState.value.savingId)
        awaitUntil { vm.uiState.value.isDone }
        assertTrue(vm.uiState.value.isDone)
        assertEquals("s1", vm.uiState.value.currentPuzzleId)
    }

    @Test
    fun withoutAnAccountItAsksToSignIn() = runTest(dispatcher) {
        val vm = AvatarPickerViewModel(GetLibraryPage(library), SetAvatar(FakeAvatarUsers), SetAvatarDrawing(FakeAvatarUsers), drafts, testSession(false))
        advanceUntilIdle()
        assertEquals(ErrorCode.UNAUTHORIZED, vm.uiState.value.error)
    }
}
