package com.neilb.nonocraft.presentation.daily

import com.neilb.nonocraft.domain.use_case.offline.ObserveDownloads
import com.neilb.nonocraft.domain.use_case.offline.OfflineAllowance
import com.neilb.nonocraft.domain.use_case.offline.DownloadDailies
import com.neilb.nonocraft.domain.model.AdReward
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.Wallet
import com.neilb.nonocraft.domain.repository.EconomyRepository
import com.neilb.nonocraft.domain.use_case.economy.ObserveWallet
import kotlinx.coroutines.flow.MutableStateFlow
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.LocalDates
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.DailyRepository
import com.neilb.nonocraft.domain.use_case.daily.GetDailyMonth
import com.neilb.nonocraft.domain.use_case.daily.GetFirstDailyDate
import com.neilb.nonocraft.presentation.screens.daily.DailyCalendarUiEvent
import com.neilb.nonocraft.presentation.screens.daily.DailyCalendarUiState
import com.neilb.nonocraft.presentation.screens.daily.DailyCalendarViewModel
import com.neilb.nonocraft.presentation.screens.daily.DailyDayAction
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** Dailies on every day from 14 November 2025 to 10 January 2026; the listed ones are solved. */
private class CalendarDailies(var today: String, val solved: MutableSet<String>) : DailyRepository {
    val requests = mutableListOf<String>()
    var isOffline = false
    override suspend fun getToday(): Resource<Puzzle> = error("unused")
    override suspend fun getByDate(date: String): Resource<Puzzle> = if (isOffline) Resource.Error(ErrorCode.NETWORK) else Resource.Success(
        Puzzle(
            id = "id-$date", title = "House", description = null, userId = "o", username = null, size = 1, paletteHex = listOf("#FF0000"), grid = listOf(listOf(1)),
            type = "daily", difficulty = "easy", isPublic = true, likeCount = 0, commentCount = 0, playCount = 0, isLiked = false, isCompleted = false,
            createdAt = null, dailyDate = date,
        )
    )
    override suspend fun getRecentDays(count: Int): Resource<List<DailyDay>> = error("unused")
    override suspend fun getFirstDate(): Resource<String?> = Resource.Success("2025-11-14")
    override suspend fun getDays(from: String, to: String): Resource<List<DailyDay>> {
        requests += from.take(7)
        if (isOffline) return Resource.Error(ErrorCode.NETWORK)
        return Resource.Success(generateSequence(from) { LocalDates.plusDays(it, 1) }.takeWhile { it <= to && it <= today }.filter { it >= "2025-11-14" }.map {
            DailyDay(it, "id-$it", "House", 1, "easy", it in solved, it == today, grid = listOf(listOf(1)).takeIf { _ -> it in solved }, paletteHex = listOf("#FF0000"))
        }.toList())
    }
}

private class CalendarEconomy(var server: Wallet) : EconomyRepository {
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

@OptIn(ExperimentalCoroutinesApi::class)
class DailyCalendarViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private val daily = CalendarDailies("2026-01-10", mutableSetOf("2026-01-02", "2025-12-31"))

    private val offline = com.neilb.nonocraft.data.FakeOfflineRepository()

    private fun TestScope.viewModel(isPro: Boolean = false): DailyCalendarViewModel {
        val time = object : TimeProvider {
            override fun nowMillis() = 0L
            override fun localDate() = daily.today
        }
        return DailyCalendarViewModel(GetDailyMonth(daily), GetFirstDailyDate(daily), ObserveWallet(CalendarEconomy(Wallet(crystals = 5, hints = 2, isPro = isPro)).also { it.wallet.value = it.server }), time,
            ObserveDownloads(offline), DownloadDailies(offline, daily, OfflineAllowance(com.neilb.nonocraft.data.FixedProMonetization(isPro)))).also { advanceUntilIdle() }
    }

    @Test
    fun proSavesTheMonthAndSeesItWithoutAConnection() = runTest(dispatcher) {
        val vm = viewModel(isPro = true)
        assertEquals(9, vm.uiState.value.datesToSave.size)
        vm.onEvent(DailyCalendarUiEvent.SaveOffline)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.offline.isDone)
        assertTrue(vm.uiState.value.isSaved("2026-01-03"))
        assertFalse(vm.uiState.value.isSaved("2026-01-02"), "a solved day needs no copy")

        daily.isOffline = true
        val later = viewModel(isPro = true).uiState.value
        assertNull(later.error)
        assertEquals(DailyDayAction.PLAY, later.actionOf("2026-01-03"))
        assertNull(later.artOf("2026-01-03"))
    }

    @Test
    fun aFreePlayersButtonIsLocked() = runTest(dispatcher) {
        val vm = viewModel()
        assertTrue(vm.uiState.value.offline.isLocked)
        vm.onEvent(DailyCalendarUiEvent.SaveOffline)
        advanceUntilIdle()
        assertEquals(ErrorCode.PREMIUM_REQUIRED, vm.uiState.value.offlineError)
        assertTrue(offline.downloads.value.isEmpty())
    }

    @Test
    fun aMonthShowsSolvedPicturesAndHidesTheRest() = runTest(dispatcher) {
        val s = viewModel().uiState.value
        assertEquals(2026 to 1, s.year to s.month)
        assertEquals(1 to 10, s.solvedCount to s.dayCount)
        assertNotNull(s.artOf("2026-01-02"))
        assertEquals("House", s.titleOf("2026-01-02").name?.text)
        assertNull(s.artOf("2026-01-03"))
        assertNull(s.titleOf("2026-01-03").name, "an unsolved day never says what it is")
        assertEquals(DailyDayAction.SHOW_PICTURE, s.actionOf("2026-01-02"))
        assertEquals(DailyDayAction.GO_PRO, s.actionOf("2026-01-03"))
        assertEquals(DailyDayAction.PLAY, s.actionOf("2026-01-10"))
        assertEquals("daily-today", s.gameIdOf("2026-01-10"))
        assertEquals(DailyDayAction.NONE, s.actionOf("2026-01-11"))
        assertFalse(s.canPlay("2026-01-02"))
        // The last five days are open to everyone.
        assertEquals(DailyDayAction.GO_PRO, s.actionOf("2026-01-04"))
        assertEquals(DailyDayAction.PLAY, s.actionOf("2026-01-05"))
        assertEquals("daily-2026-01-05", s.gameIdOf("2026-01-05"))
    }

    @Test
    fun proPlaysMissedDays() = runTest(dispatcher) {
        val s = viewModel(isPro = true).uiState.value
        assertEquals(DailyDayAction.PLAY, s.actionOf("2026-01-03"))
        assertEquals("daily-2026-01-03", s.gameIdOf("2026-01-03"))
        assertTrue(s.canPlay("2026-01-02"))
        assertFalse(s.canPlay("2026-01-11"), "not even Pro plays a day that hasn't come")
        assertEquals(DailyDayAction.NONE, s.actionOf("2026-01-11"))
    }

    @Test
    fun monthsRunFromTheFirstDailyToTodayAndLoadOnce() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onEvent(DailyCalendarUiEvent.NextMonth)
        assertEquals(1, vm.uiState.value.month, "nothing after today's month")
        repeat(5) { vm.onEvent(DailyCalendarUiEvent.PreviousMonth); advanceUntilIdle() }
        assertEquals(2025 to 11, vm.uiState.value.let { it.year to it.month })
        assertFalse(vm.uiState.value.canGoBack)
        vm.onEvent(DailyCalendarUiEvent.NextMonth)
        advanceUntilIdle()
        assertEquals(listOf("2026-01", "2025-12", "2025-11"), daily.requests)
    }

    @Test
    fun aYearOpensTheNearestMonthThatHasDailies() = runTest(dispatcher) {
        val vm = viewModel()
        assertEquals(listOf(2025, 2026), vm.uiState.value.years)
        vm.onEvent(DailyCalendarUiEvent.SelectYear(2025))
        advanceUntilIdle()
        assertEquals(2025 to 11, vm.uiState.value.let { it.year to it.month })
        vm.onEvent(DailyCalendarUiEvent.SelectYear(2026))
        advanceUntilIdle()
        assertEquals(2026 to 1, vm.uiState.value.let { it.year to it.month })
        vm.onEvent(DailyCalendarUiEvent.SelectYear(2024))
        assertEquals(2026, vm.uiState.value.year)
    }

    @Test
    fun aSolvedDayAppearsOnReturnAndAFailureCanBeRetried() = runTest(dispatcher) {
        val vm = viewModel()
        daily.solved += "2026-01-10"
        vm.onEvent(DailyCalendarUiEvent.Refresh)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.artOf("2026-01-10"))
        daily.isOffline = true
        vm.onEvent(DailyCalendarUiEvent.Refresh)
        advanceUntilIdle()
        assertNull(vm.uiState.value.error, "a loaded month stays")
        vm.onEvent(DailyCalendarUiEvent.PreviousMonth)
        advanceUntilIdle()
        assertEquals(ErrorCode.NETWORK, vm.uiState.value.error)
        daily.isOffline = false
        vm.onEvent(DailyCalendarUiEvent.Refresh)
        advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        assertEquals(1, vm.uiState.value.solvedCount)
    }

    @Test
    fun weeksStartOnTheRegionsFirstDay() {
        // 1 February 2026 is a Sunday.
        val s = DailyCalendarUiState(today = "2026-02-10", year = 2026, month = 2)
        assertEquals(4, s.weeks(firstDayOfWeek = 7).size)
        val monday = s.weeks(firstDayOfWeek = 1)
        assertEquals(5, monday.size)
        assertEquals(listOf(null, null, null, null, null, null, "2026-02-01"), monday.first())
        assertTrue(monday.all { it.size == 7 })
        assertEquals(29, LocalDates.daysInMonth(2028, 2))
        assertEquals(31, LocalDates.daysInMonth(2026, 12))
    }
}
