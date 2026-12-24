package com.neilb.nonocraft.presentation.screens.daily

import kotlinx.coroutines.Job
import com.neilb.nonocraft.data.session.ReloadSignal
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.domain.use_case.daily.GetDailyMonth
import com.neilb.nonocraft.domain.use_case.daily.GetFirstDailyDate
import com.neilb.nonocraft.domain.use_case.economy.ObserveWallet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.LocalDates
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.model.OfflineOutcome
import com.neilb.nonocraft.domain.use_case.offline.DownloadDailies
import com.neilb.nonocraft.domain.use_case.offline.ObserveDownloads
import kotlinx.coroutines.launch

/** The daily calendar (home and Collection › Daily Journey). Months stay loaded while the page is open. */
class DailyCalendarViewModel(
    private val getDailyMonth: GetDailyMonth,
    private val getFirstDailyDate: GetFirstDailyDate,
    private val observeWallet: ObserveWallet,
    private val time: TimeProvider,
    private val observeDownloads: ObserveDownloads,
    private val downloadDailies: DownloadDailies,
    reload: ReloadSignal = ReloadSignal(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        time.localDate().let { DailyCalendarUiState(today = it, year = it.take(4).toInt(), month = it.substring(5, 7).toInt()) }
    )
    val uiState: StateFlow<DailyCalendarUiState> = _uiState.asStateFlow()

    private val loading = mutableSetOf<Pair<Int, Int>>()

    init {
        viewModelScope.launch { reload.events.collect { refresh() } }
        viewModelScope.launch {
            observeWallet().collect { wallet -> _uiState.update { it.copy(isPro = wallet?.isPro == true) } }
        }
        viewModelScope.launch {
            observeDownloads().collect { list -> _uiState.update { it.copy(savedDates = list.mapNotNull { d -> d.puzzle.dailyDate }.toSet()) } }
        }
        refresh()
    }

    fun onEvent(event: DailyCalendarUiEvent) {
        when (event) {
            DailyCalendarUiEvent.Refresh -> refresh()
            DailyCalendarUiEvent.PreviousMonth -> if (_uiState.value.canGoBack) moveBy(-1)
            DailyCalendarUiEvent.NextMonth -> if (_uiState.value.canGoForward) moveBy(1)
            DailyCalendarUiEvent.SaveOffline -> saveOffline()
            DailyCalendarUiEvent.OfflineErrorShown -> _uiState.update { it.copy(offlineError = null) }
            is DailyCalendarUiEvent.SelectYear -> selectYear(event.year)
        }
    }

    private fun saveOffline() {
        val state = _uiState.value
        if (state.isSavingOffline || state.datesToSave.isEmpty()) return
        _uiState.update { it.copy(isSavingOffline = true, offlineError = null) }
        viewModelScope.launch {
            val result = downloadDailies(state.datesToSave)
            _uiState.update { it.copy(isSavingOffline = false, offlineError = (result as? Resource.Error)?.error?.code) }
        }
    }

    /**
     * Without a connection the month still shows the dailies on this device, with the ones won
     * meanwhile solved. Null when there are none: then the error stands.
     */
    private fun savedMonth(year: Int, month: Int): List<DailyDay>? {
        val prefix = LocalDates.of(year, month, 1).take(7)
        val today = time.localDate()
        val won = observeDownloads.pendingResults.value.filter { it.outcome == OfflineOutcome.WON.apiName }.map { it.puzzleId }.toSet()
        return observeDownloads().value.map { it.puzzle }.filter { it.dailyDate?.startsWith(prefix) == true }.map { p ->
            val isWon = p.id in won
            DailyDay(
                date = p.dailyDate!!, puzzleId = p.id, title = p.title, size = p.size, difficulty = p.difficulty, isCompleted = isWon,
                isToday = p.dailyDate == today, grid = if (isWon) p.grid else null, paletteHex = p.paletteHex, titleTr = p.titleTr, backgroundHex = p.backgroundHex,
            )
        }.takeIf { it.isNotEmpty() && _uiState.value.isPro }
    }

    /** On every return: a day may have been solved, or a new one begun. */
    private fun refresh() {
        _uiState.update { it.copy(today = time.localDate()) }
        if (_uiState.value.firstDate == null) {
            viewModelScope.launch {
                val first = getFirstDailyDate().data ?: return@launch
                _uiState.update { it.copy(firstDate = first) }
            }
        }
        load()
    }

    private fun moveBy(months: Int) {
        val state = _uiState.value
        val index = state.year * 12 + state.month - 1 + months
        show(index / 12, index % 12 + 1)
    }

    /** The same month of [year], or the nearest one that has dailies. */
    private fun selectYear(year: Int) {
        val state = _uiState.value
        if (year !in state.years || year == state.year) return
        val first = state.firstDate ?: state.today
        val month = when (year) {
            state.today.take(4).toInt() -> state.month.coerceAtMost(state.today.substring(5, 7).toInt())
            else -> state.month
        }
        show(year, if (year == first.take(4).toInt()) month.coerceAtLeast(first.substring(5, 7).toInt()) else month)
    }

    private fun show(year: Int, month: Int) {
        _uiState.update { it.copy(year = year, month = month, error = null) }
        if (_uiState.value.isLoading) load()
    }

    /** Returns when the month on screen is there (pull to refresh). */
    suspend fun reloadAll() {
        refresh()
        loadJob?.join()
    }

    private var loadJob: Job? = null

    private fun load() {
        val (year, month) = _uiState.value.let { it.year to it.month }
        if (!loading.add(year to month)) return
        _uiState.update { it.copy(error = null) }
        loadJob = viewModelScope.launch {
            val result = getDailyMonth(year, month)
            loading -= year to month
            _uiState.update { state ->
                when (result) {
                    is Resource.Success -> state.copy(
                        days = state.days + result.data.orEmpty().associateBy { it.date },
                        loadedMonths = state.loadedMonths + "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}",
                    )
                    // A month that is already there stays; another month on screen isn't touched.
                    is Resource.Error -> {
                        val saved = if (result.error.code == ErrorCode.NETWORK) savedMonth(year, month) else null
                        if (saved != null) state.copy(days = saved.associateBy { it.date } + state.days, loadedMonths = state.loadedMonths + LocalDates.of(year, month, 1).take(7))
                        else if (state.year == year && state.month == month && state.isLoading) state.copy(error = result.error.code) else state
                    }
                    is Resource.Loading -> state
                }
            }
        }
    }
}
