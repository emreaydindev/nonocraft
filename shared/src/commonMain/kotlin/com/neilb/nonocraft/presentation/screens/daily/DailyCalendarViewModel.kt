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
import kotlinx.coroutines.launch

/** The daily calendar (home and Collection › Daily Journey). Months stay loaded while the page is open. */
class DailyCalendarViewModel(
    private val getDailyMonth: GetDailyMonth,
    private val getFirstDailyDate: GetFirstDailyDate,
    private val observeWallet: ObserveWallet,
    private val time: TimeProvider,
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
        refresh()
    }

    fun onEvent(event: DailyCalendarUiEvent) {
        when (event) {
            DailyCalendarUiEvent.Refresh -> refresh()
            DailyCalendarUiEvent.PreviousMonth -> if (_uiState.value.canGoBack) moveBy(-1)
            DailyCalendarUiEvent.NextMonth -> if (_uiState.value.canGoForward) moveBy(1)
            is DailyCalendarUiEvent.SelectYear -> selectYear(event.year)
        }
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
                    is Resource.Error -> if (state.year == year && state.month == month && state.isLoading) state.copy(error = result.error.code) else state
                    is Resource.Loading -> state
                }
            }
        }
    }
}
