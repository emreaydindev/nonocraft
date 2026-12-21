package com.neilb.nonocraft.presentation.social

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.use_case.social.GetBlockedUsers
import com.neilb.nonocraft.domain.use_case.social.SetBlocked
import com.neilb.nonocraft.presentation.screens.settings.subscreens.blocked.BlockedUsersViewModel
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
class BlockedUsersViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun unblockingRemovesTheRowAndAFailureKeepsIt() = runTest(dispatcher) {
        val social = FakeSocialRepository()
        social.setBlocked("a", true)
        social.setBlocked("b", true)
        val vm = BlockedUsersViewModel(GetBlockedUsers(social), SetBlocked(social))
        advanceUntilIdle()
        assertEquals(listOf("a", "b"), vm.uiState.value.users.map { it.id })

        vm.unblock("a"); advanceUntilIdle()
        assertEquals(listOf("b"), vm.uiState.value.users.map { it.id })

        social.failNext = ErrorCode.NETWORK
        vm.unblock("b"); advanceUntilIdle()
        assertEquals(listOf("b"), vm.uiState.value.users.map { it.id })
        assertTrue(vm.uiState.value.actionFailed)
        assertTrue(vm.uiState.value.pending.isEmpty())
    }
}
