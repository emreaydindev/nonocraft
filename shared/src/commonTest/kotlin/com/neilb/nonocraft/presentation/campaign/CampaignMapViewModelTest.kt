package com.neilb.nonocraft.presentation.campaign

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.CompletedLevel
import com.neilb.nonocraft.domain.model.LevelNodeState
import com.neilb.nonocraft.domain.repository.CampaignRepository
import com.neilb.nonocraft.domain.use_case.campaign.GetCampaignProgress
import com.neilb.nonocraft.domain.use_case.campaign.ObserveCampaignProgress
import com.neilb.nonocraft.presentation.screens.campaign.CampaignMapUiEvent
import com.neilb.nonocraft.presentation.screens.campaign.CampaignMapViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun solvedUpTo(n: Int) = (1..n).map { CompletedLevel(it, 2) }

private fun progress(solved: Int, total: Int = 30) =
    CampaignProgress(total, currentLevel = (solved + 1).takeIf { it <= total }, currentSize = 5, completed = solvedUpTo(solved))

private class FakeCampaign(var next: Resource<CampaignProgress>) : CampaignRepository {
    private val flow = MutableStateFlow<CampaignProgress?>(null)
    override val progress: StateFlow<CampaignProgress?> = flow
    override suspend fun refresh(): Resource<CampaignProgress> = next.also { if (it is Resource.Success) flow.value = it.data }
    override fun clear() { flow.value = null }
    fun publish(p: CampaignProgress) { flow.value = p }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CampaignMapViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private fun viewModel(repo: FakeCampaign, loggedIn: Boolean = true): CampaignMapViewModel {
        val tokens = TokenManager(MapSettings()).apply { if (loggedIn) accessToken = "t" else setGuestMode() }
        return CampaignMapViewModel(tokens, GetCampaignProgress(repo), ObserveCampaignProgress(repo))
    }

    @Test
    fun opensOnTheCurrentChapter() = runTest(dispatcher) {
        val vm = viewModel(FakeCampaign(Resource.Success(progress(solved = 17))))
        advanceUntilIdle()
        val s = vm.uiState.value
        assertEquals(2, s.chapter?.number)
        assertEquals(15, s.nodes.size)
        assertEquals(LevelNodeState.CURRENT, s.nodes[2].state)
        assertTrue(s.canGoBack)
    }

    @Test
    fun keepsThePickedChapterUntilTheCurrentChapterMoves() = runTest(dispatcher) {
        val repo = FakeCampaign(Resource.Success(progress(solved = 3)))
        val vm = viewModel(repo)
        advanceUntilIdle()
        vm.onEvent(CampaignMapUiEvent.NextChapter)
        assertEquals(2, vm.uiState.value.chapter?.number)
        repo.publish(progress(solved = 4)) // a win inside chapter 1
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.chapter?.number)
        vm.onEvent(CampaignMapUiEvent.SelectChapter(1))
        repo.publish(progress(solved = 15)) // chapter 1 finished: follow into chapter 2
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.chapter?.number)
        assertTrue(vm.uiState.value.chapter!!.isUnlocked)
    }

    @Test
    fun aGuestSeesChapterOneWithoutARequest() = runTest(dispatcher) {
        val vm = viewModel(FakeCampaign(Resource.Error(ErrorCode.UNAUTHORIZED)), loggedIn = false)
        advanceUntilIdle()
        val s = vm.uiState.value
        assertTrue(s.isGuest)
        assertEquals(1, s.chapter?.number)
        assertEquals(10, s.chapters.size)
        assertNull(s.error)
    }

    @Test
    fun aFailedFirstLoadShowsTheError() = runTest(dispatcher) {
        val vm = viewModel(FakeCampaign(Resource.Error(ErrorCode.NETWORK)))
        advanceUntilIdle()
        assertEquals(ErrorCode.NETWORK, vm.uiState.value.error)
    }
}
