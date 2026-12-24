package com.neilb.nonocraft.presentation.campaign

import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.DailyRepository
import com.neilb.nonocraft.domain.use_case.offline.ObserveDownloads
import com.neilb.nonocraft.domain.use_case.offline.OfflineAllowance
import com.neilb.nonocraft.domain.use_case.offline.RefreshAutoDownloads
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.domain.platform.NetworkMonitor
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.use_case.campaign.LoadSolvedArt
import com.neilb.nonocraft.domain.use_case.campaign.ObserveSolvedArt
import kotlin.test.assertNotNull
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
    override fun recordWin(level: Int, rating: Int) = Unit
    override fun clear() { flow.value = null }
    override val solvedArt = MutableStateFlow<Map<Int, Avatar>>(emptyMap())
    val artRequests = mutableListOf<Int>()
    /** Levels the server has a picture for. */
    var artLevels = 1..30
    override suspend fun loadSolvedArt(chapter: Int): Resource<Unit> {
        artRequests += chapter
        val solved = flow.value!!.completed.map { it.level }.filter { it in artLevels && CampaignProgress.chapterOf(it) == chapter }
        solvedArt.value += solved.associateWith { Avatar(listOf(listOf(1)), listOf(0xFFFFFFFF)) }
        return Resource.Success(Unit)
    }
    fun publish(p: CampaignProgress) { flow.value = p }
}

/** Mobile data: the button downloads anyway. */
private object OnlineNetwork : NetworkMonitor {
    override val isOnline = MutableStateFlow(true)
    override val isUnmetered = MutableStateFlow(false)
}

private fun savedPuzzle(id: String, date: String? = null) = Puzzle(
    id = id, title = "t", description = null, userId = "o", username = null, size = 1, paletteHex = listOf("#000000"), grid = listOf(listOf(1)),
    type = "level", difficulty = null, isPublic = true, likeCount = 0, commentCount = 0, playCount = 0, isLiked = false, isCompleted = false,
    createdAt = null, dailyDate = date,
)

private object TodaysDaily : DailyRepository {
    override suspend fun getToday(): Resource<Puzzle> = Resource.Success(savedPuzzle("daily", "1970-01-01"))
    override suspend fun getByDate(date: String): Resource<Puzzle> = error("unused")
    override suspend fun getDays(from: String, to: String): Resource<List<DailyDay>> = error("unused")
    override suspend fun getFirstDate(): Resource<String?> = error("unused")
    override suspend fun getRecentDays(count: Int): Resource<List<DailyDay>> = error("unused")
}

@OptIn(ExperimentalCoroutinesApi::class)
class CampaignMapViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private val offline = com.neilb.nonocraft.data.FakeOfflineRepository()

    private fun viewModel(repo: FakeCampaign, loggedIn: Boolean = true, isPro: Boolean = false): CampaignMapViewModel {
        val monetization = com.neilb.nonocraft.data.FixedProMonetization(isPro)
        val tokens = TokenManager(MapSettings()).apply { if (loggedIn) accessToken = "t" else setGuestMode() }
        return CampaignMapViewModel(tokens, GetCampaignProgress(repo), ObserveCampaignProgress(repo), ObserveSolvedArt(repo), LoadSolvedArt(repo),
            ObserveDownloads(offline), RefreshAutoDownloads(offline, OnlineNetwork, OfflineAllowance(monetization), tokens, TodaysDaily, TimeProvider { 0L }), ObserveEntitlement(monetization))
    }

    @Test
    fun proSavesTheNextLevelsOnAnyConnectionAndFreeDoesnt() = runTest(dispatcher) {
        // 30 levels in all: 13 are left.
        offline.autoLevels = (18..30).map { savedPuzzle(CampaignProgress.puzzleIdOf(it)) }
        val free = viewModel(FakeCampaign(Resource.Success(progress(solved = 17))))
        advanceUntilIdle()
        assertTrue(free.uiState.value.offline.isLocked)
        free.onEvent(CampaignMapUiEvent.SaveOffline)
        advanceUntilIdle()
        assertTrue(offline.downloads.value.isEmpty())

        val pro = viewModel(FakeCampaign(Resource.Success(progress(solved = 17))), isPro = true)
        advanceUntilIdle()
        assertEquals(13, pro.uiState.value.offline.missing)
        pro.onEvent(CampaignMapUiEvent.SaveOffline)
        advanceUntilIdle()
        assertTrue(pro.uiState.value.offline.isDone)
        assertEquals(13, pro.uiState.value.offline.saved)
        // Today's daily came along.
        assertEquals("1970-01-01", offline.downloads.value.first { it.puzzle.dailyDate != null }.puzzle.dailyDate)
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
        assertEquals(100, s.chapters.size)
        assertNull(s.error)
    }

    @Test
    fun aFailedFirstLoadShowsTheError() = runTest(dispatcher) {
        val vm = viewModel(FakeCampaign(Resource.Error(ErrorCode.NETWORK)))
        advanceUntilIdle()
        assertEquals(ErrorCode.NETWORK, vm.uiState.value.error)
    }

    @Test
    fun solvedLevelsShowTheirPictureOneChapterAtATime() = runTest(dispatcher) {
        val repo = FakeCampaign(Resource.Success(progress(solved = 17)))
        val vm = viewModel(repo)
        advanceUntilIdle()
        assertEquals(listOf(2), repo.artRequests)
        val nodes = vm.uiState.value.nodes
        assertNotNull(vm.uiState.value.artOf(nodes[1]))
        assertNull(vm.uiState.value.artOf(nodes[2]), "the current level stays a surprise")
        vm.onEvent(CampaignMapUiEvent.PreviousChapter)
        advanceUntilIdle()
        vm.onEvent(CampaignMapUiEvent.NextChapter)
        advanceUntilIdle()
        assertEquals(listOf(2, 1), repo.artRequests, "a loaded chapter isn't asked for again")
        repo.publish(progress(solved = 18))
        advanceUntilIdle()
        assertEquals(listOf(2, 1, 2), repo.artRequests, "a new win brings its picture")
    }

    @Test
    fun aGuestWithoutAnAccountAsksForNoPictures() = runTest(dispatcher) {
        val repo = FakeCampaign(Resource.Error(ErrorCode.UNAUTHORIZED))
        viewModel(repo, loggedIn = false)
        advanceUntilIdle()
        assertTrue(repo.artRequests.isEmpty())
    }
}
