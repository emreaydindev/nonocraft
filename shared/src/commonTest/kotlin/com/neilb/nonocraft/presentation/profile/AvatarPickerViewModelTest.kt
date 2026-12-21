package com.neilb.nonocraft.presentation.profile

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.model.LibraryList
import com.neilb.nonocraft.domain.use_case.library.GetLibraryPage
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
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

    @Test
    fun ownPuzzlesComeFirstAndPickingClosesThePicker() = runTest(dispatcher) {
        val vm = AvatarPickerViewModel(GetLibraryPage(library), SetAvatar(FakeAvatarUsers), testSession(true))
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
        val vm = AvatarPickerViewModel(GetLibraryPage(library), SetAvatar(FakeAvatarUsers), testSession(false))
        advanceUntilIdle()
        assertEquals(ErrorCode.UNAUTHORIZED, vm.uiState.value.error)
    }
}
