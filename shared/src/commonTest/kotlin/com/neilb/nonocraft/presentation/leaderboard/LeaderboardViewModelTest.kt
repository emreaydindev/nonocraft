package com.neilb.nonocraft.presentation.leaderboard

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.FollowListKind
import com.neilb.nonocraft.domain.model.FollowPage
import com.neilb.nonocraft.domain.model.LeaderboardEntry
import com.neilb.nonocraft.domain.model.LeaderboardPage
import com.neilb.nonocraft.domain.model.LeaderboardTab
import com.neilb.nonocraft.domain.model.LibraryPage
import com.neilb.nonocraft.domain.model.PublicProfile
import com.neilb.nonocraft.domain.repository.ProfileRepository
import com.neilb.nonocraft.domain.repository.RankingRepository
import com.neilb.nonocraft.domain.use_case.profile.GetAvatar
import com.neilb.nonocraft.domain.use_case.ranking.GetLeaderboard
import com.neilb.nonocraft.presentation.library.testSession
import com.neilb.nonocraft.presentation.screens.leaderboard.LeaderboardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val HOUR = 3_600_000L

private fun entry(id: String, rank: Int?, stars: Int, self: Boolean = false, badge: Int? = null) = LeaderboardEntry(
    id = id, username = "name_$id", avatarPuzzleId = "av_$id", isPremium = false, stars = stars, rank = rank,
    weeklyBadge = badge, isSelf = self,
)

private class FakeRanking : RankingRepository {
    val calls = mutableListOf<String>()
    var fail = false
    val rows = mapOf(
        LeaderboardTab.WEEKLY to listOf(entry("a", 1, 30, badge = 1), entry("b", 2, 20), entry("c", 3, 10)),
        LeaderboardTab.MONTHLY to listOf(entry("me", 1, 50, self = true)),
    )
    val pageSize = 2

    override suspend fun getLeaderboard(tab: LeaderboardTab, limit: Int, offset: Int): Resource<LeaderboardPage> {
        calls += "$tab $offset"
        if (fail) return Resource.Error(AppError(ErrorCode.NETWORK))
        val all = rows[tab].orEmpty()
        val me = all.firstOrNull { it.isSelf } ?: entry("me", if (tab == LeaderboardTab.WEEKLY) 9 else null, if (tab == LeaderboardTab.WEEKLY) 1 else 0, self = true)
        val resets = if (tab == LeaderboardTab.ALL_TIME) null else 2 * 24 * HOUR + 5 * HOUR + 1
        return Resource.Success(LeaderboardPage(all.drop(offset).take(pageSize), me, resets, hasMore = offset + pageSize < all.size))
    }
}

private class FakeAvatars : ProfileRepository {
    val requested = mutableListOf<String>()
    override suspend fun getProfile(userId: String): Resource<PublicProfile> = Resource.Error(AppError(ErrorCode.UNKNOWN))
    override suspend fun getPuzzles(userId: String, limit: Int, offset: Int): Resource<LibraryPage> = Resource.Error(AppError(ErrorCode.UNKNOWN))
    override suspend fun getFollowList(userId: String, kind: FollowListKind, limit: Int, offset: Int): Resource<FollowPage> = Resource.Error(AppError(ErrorCode.UNKNOWN))
    override suspend fun getAvatar(puzzleId: String): Resource<Avatar> {
        requested += puzzleId
        return Resource.Success(Avatar(listOf(listOf(1)), listOf(0xFF00FF00)))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LeaderboardViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val ranking = FakeRanking()
    private val avatars = FakeAvatars()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private suspend fun TestScope.vm(): LeaderboardViewModel {
        val vm = LeaderboardViewModel(GetLeaderboard(ranking), GetAvatar(avatars), TimeProvider { 0L }, testSession(true))
        advanceUntilIdle()
        return vm
    }

    @Test
    fun `opens on weekly with the own row pinned and the reset countdown`() = runTest(dispatcher) {
        val state = vm().uiState.value
        assertEquals(LeaderboardTab.WEEKLY, state.tab)
        assertEquals(listOf("a", "b"), state.entries.map { it.id })
        assertEquals(1, state.entries.first().weeklyBadge)
        assertEquals(9, state.me?.rank)
        assertTrue(state.showPinnedMe)
        assertEquals(2, state.resetDays)
        assertEquals(5, state.resetHours)
        assertTrue(state.canLoadMore)
        assertTrue("av_a" in state.avatars && "av_me" in state.avatars)
    }

    @Test
    fun `pages and switching tabs loads once then reuses the tab`() = runTest(dispatcher) {
        val vm = vm()
        vm.loadMore(); advanceUntilIdle()
        assertEquals(listOf("a", "b", "c"), vm.uiState.value.entries.map { it.id })
        assertFalse(vm.uiState.value.canLoadMore)

        vm.selectTab(LeaderboardTab.MONTHLY); advanceUntilIdle()
        val monthly = vm.uiState.value
        assertEquals(listOf("me"), monthly.entries.map { it.id })
        assertFalse(monthly.showPinnedMe, "own row is in the list: no pinned copy")

        vm.selectTab(LeaderboardTab.WEEKLY); advanceUntilIdle()
        assertEquals(3, vm.uiState.value.entries.size)
        assertEquals(listOf("WEEKLY 0", "WEEKLY 2", "MONTHLY 0"), ranking.calls)
    }

    @Test
    fun `all-time has no countdown and an unranked own row keeps a null rank`() = runTest(dispatcher) {
        val vm = vm()
        vm.selectTabNamed("ALL_TIME"); advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(LeaderboardTab.ALL_TIME, state.tab)
        assertNull(state.resetDays)
        assertTrue(state.entries.isEmpty())
        assertNull(state.me?.rank)
        assertTrue(state.showPinnedMe)
    }

    @Test
    fun `a failed first load shows the error and retry clears it`() = runTest(dispatcher) {
        ranking.fail = true
        val vm = vm()
        assertEquals(ErrorCode.NETWORK, vm.uiState.value.error)
        ranking.fail = false
        vm.retry(); advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        assertEquals(2, vm.uiState.value.entries.size)
    }

    @Test
    fun `refresh after a failure keeps the rows`() = runTest(dispatcher) {
        val vm = vm()
        ranking.fail = true
        vm.refresh(); advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(2, state.entries.size)
        assertNull(state.error, "rows already shown: no full-screen error")
        assertFalse(state.isRefreshing)
    }
}
