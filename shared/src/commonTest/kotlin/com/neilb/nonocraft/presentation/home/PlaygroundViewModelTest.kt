package com.neilb.nonocraft.presentation.home

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.GameDraftStore
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.model.AdReward
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.model.DailyDayStatus
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.model.Wallet
import com.neilb.nonocraft.domain.repository.CampaignRepository
import com.neilb.nonocraft.domain.repository.DailyRepository
import com.neilb.nonocraft.domain.repository.EconomyRepository
import com.neilb.nonocraft.domain.use_case.campaign.GetCampaignProgress
import com.neilb.nonocraft.domain.use_case.campaign.ObserveCampaignProgress
import com.neilb.nonocraft.domain.use_case.daily.GetDailyDays
import com.neilb.nonocraft.domain.use_case.economy.GetWallet
import com.neilb.nonocraft.domain.use_case.economy.ObserveWallet
import com.neilb.nonocraft.presentation.library.testSession
import com.neilb.nonocraft.presentation.screens.dashboard.playground.PlaygroundViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class HomeEconomy(var server: Wallet) : EconomyRepository {
    override val wallet = MutableStateFlow<Wallet?>(null)
    var refreshes = 0
    override suspend fun refreshWallet(): Resource<Wallet> { refreshes++; wallet.value = server; return Resource.Success(server) }
    override suspend fun startSession(puzzleId: String, mode: GameMode) = error("unused")
    override suspend fun getSession(sessionId: String) = error("unused")
    override suspend fun complete(sessionId: String, timeSeconds: Long, mistakes: Int) = error("unused")
    override suspend fun fail(sessionId: String, timeSeconds: Long, mistakes: Int) = error("unused")
    override suspend fun abandon(sessionId: String) = error("unused")
    override suspend fun revive(sessionId: String, adRef: String?) = error("unused")
    override suspend fun claimAd(ref: String, kind: AdRewardKind): Resource<AdReward?> = error("unused")
    override suspend fun hint(sessionId: String, board: List<List<Int>>) = error("unused")
    override fun clear() { wallet.value = null }
}

private class HomeCampaign(var next: CampaignProgress) : CampaignRepository {
    override val solvedArt = MutableStateFlow<Map<Int, com.neilb.nonocraft.domain.model.Avatar>>(emptyMap())
    override suspend fun loadSolvedArt(chapter: Int): Resource<Unit> = Resource.Success(Unit)
    override val progress = MutableStateFlow<CampaignProgress?>(null)
    override suspend fun refresh(): Resource<CampaignProgress> { progress.value = next; return Resource.Success(next) }
    override fun recordWin(level: Int, rating: Int) = Unit
    override fun clear() { progress.value = null }
}

private class HomeDaily : DailyRepository {
    var todaySolved = false
    var calls = 0
    override suspend fun getToday(): Resource<Puzzle> = error("unused")
    override suspend fun getByDate(date: String): Resource<Puzzle> = error("unused")
    override suspend fun getDays(from: String, to: String): Resource<List<DailyDay>> = error("unused")
    override suspend fun getFirstDate(): Resource<String?> = error("unused")
    override suspend fun getRecentDays(count: Int): Resource<List<DailyDay>> {
        calls++
        return Resource.Success(listOf(day("2026-12-20", solved = false, today = false), day("2026-12-21", todaySolved, today = true)))
    }
    private fun day(date: String, solved: Boolean, today: Boolean) = DailyDay(date, date, date, 10, "easy", solved, today)
}

@OptIn(ExperimentalCoroutinesApi::class)
class PlaygroundViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private val economy = HomeEconomy(Wallet(crystals = 3, nextCrystalAtMillis = 5_000, hints = 2, streakCount = 4))
    private val campaign = HomeCampaign(CampaignProgress(totalLevels = 150, currentLevel = 7, currentSize = 10, completed = emptyList()))
    private val daily = HomeDaily()

    private suspend fun TestScope.viewModel(loggedIn: Boolean = true) = PlaygroundViewModel(
        TokenManager(MapSettings()).apply { if (loggedIn) accessToken = "t" }, testSession(loggedIn),
        GetWallet(economy), ObserveWallet(economy), TimeProvider { testScheduler.currentTime },
        GetDailyDays(daily), GetCampaignProgress(campaign), ObserveCampaignProgress(campaign), GameDraftStore(MapSettings()),
    ).also { runCurrent() }

    /** Full pool: ends the countdown loop, so `runTest` can finish. */
    private fun TestScope.stopTicking() { economy.wallet.value = Wallet(crystals = 5, hints = 2, streakCount = 4); runCurrent() }

    @Test
    fun homeShowsLevelWalletAndDailyStrip() = runTest(dispatcher) {
        val s = viewModel().uiState.value
        assertEquals(7, s.currentLevelNumber)
        assertEquals(10, s.currentLevelSize)
        assertEquals(3, s.crystals)
        assertEquals(5L, s.crystalRefillSecondsLeft)
        assertEquals(4, s.streakCount)
        assertFalse(s.isDailySolved)
        assertEquals(2, s.dailyStatus.size)
        stopTicking()
    }

    @Test
    fun aCrystalArrivesOnTimeAndIsConfirmedOnce() = runTest(dispatcher) {
        val vm = viewModel()
        assertEquals(1, economy.refreshes)
        economy.server = Wallet(crystals = 5, hints = 2, streakCount = 4)
        advanceTimeBy(5_001)
        runCurrent()
        assertEquals(2, economy.refreshes)
        assertEquals(5, vm.uiState.value.crystals)
        assertNull(vm.uiState.value.crystalRefillSecondsLeft)
    }

    @Test
    fun solvingTheDailyReloadsTheStripAndAWinMovesTheLevel() = runTest(dispatcher) {
        val vm = viewModel()
        val before = daily.calls
        daily.todaySolved = true
        economy.wallet.value = Wallet(crystals = 5, hints = 2, streakCount = 5)
        runCurrent()
        assertEquals(before + 1, daily.calls)
        assertTrue(vm.uiState.value.isDailySolved)
        assertEquals(DailyDayStatus.SOLVED, vm.uiState.value.dailyStatus["2026-12-21"])

        campaign.progress.value = campaign.next.copy(currentLevel = null, currentSize = null)
        runCurrent()
        assertTrue(vm.uiState.value.isCampaignFinished)
        assertEquals(150, vm.uiState.value.currentLevelNumber)
    }

    @Test
    fun withoutAnAccountItStartsAtLevelOneAndAsksNothing() = runTest(dispatcher) {
        val vm = viewModel(loggedIn = false)
        assertEquals(1, vm.uiState.value.currentLevelNumber)
        assertFalse(vm.uiState.value.hasWallet)
        assertEquals(0, economy.refreshes)
        assertNull(campaign.progress.value)
    }

    @Test
    fun homeLeftOpenPastMidnightMovesToTheNewDay() = runTest(dispatcher) {
        daily.todaySolved = true
        economy.server = Wallet(crystals = 5, hints = 2, streakCount = 4)
        val vm = viewModel()
        val first = vm.uiState.value.today
        assertTrue(vm.uiState.value.isDailySolved)
        val screen = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()
        val calls = daily.calls
        advanceTimeBy(60_000)
        assertEquals(calls, daily.calls, "same day: nothing to reload")

        daily.todaySolved = false
        advanceTimeBy(24 * 60 * 60 * 1000L)
        runCurrent()
        assertTrue(vm.uiState.value.today > first)
        assertFalse(vm.uiState.value.isDailySolved)
        assertEquals(calls + 1, daily.calls)
        screen.cancel()
        runCurrent()
    }
}
