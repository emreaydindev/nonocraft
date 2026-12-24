package com.neilb.nonocraft.presentation.screens.leaderboard

import com.neilb.nonocraft.data.session.ReloadSignal
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.LeaderboardEntry
import com.neilb.nonocraft.domain.model.LeaderboardTab
import com.neilb.nonocraft.domain.model.registeredId
import com.neilb.nonocraft.domain.use_case.profile.GetAvatar
import com.neilb.nonocraft.domain.use_case.ranking.GetLeaderboard
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What one tab has loaded; kept per tab so switching back shows it at once. */
data class LeaderboardTabState(
    val entries: List<LeaderboardEntry> = emptyList(),
    /** The caller's own row, pinned at the bottom. */
    val me: LeaderboardEntry? = null,
    val resetsAtMs: Long? = null,
    val isLoaded: Boolean = false,
    val canLoadMore: Boolean = false,
    val error: ErrorCode? = null,
)

data class LeaderboardUiState(
    val tab: LeaderboardTab = LeaderboardTab.WEEKLY,
    val tabs: Map<LeaderboardTab, LeaderboardTabState> = emptyMap(),
    /** Avatars by avatar puzzle id, filled in as they load. */
    val avatars: Map<String, Avatar> = emptyMap(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    /** A guest has no follows: the Following tab invites them to link an account. */
    val isGuest: Boolean = false,
    /** Clock read when the tab loaded, for the reset countdown. */
    val nowMs: Long = 0,
) {
    val current: LeaderboardTabState get() = tabs[tab] ?: LeaderboardTabState()
    val entries: List<LeaderboardEntry> get() = current.entries
    val me: LeaderboardEntry? get() = current.me
    val error: ErrorCode? get() = current.error.takeIf { current.entries.isEmpty() }
    val canLoadMore: Boolean get() = current.canLoadMore

    /** The pinned row shows while the caller's own row isn't among the loaded rows. */
    val showPinnedMe: Boolean get() = me != null && entries.none { it.isSelf }

    /** Whole days and remaining hours until the tab resets; null for all-time. */
    val resetDays: Int? get() = remainingHours()?.let { (it / 24).toInt() }
    val resetHours: Int? get() = remainingHours()?.let { (it % 24).toInt() }

    private fun remainingHours(): Long? = current.resetsAtMs?.let { ((it - nowMs).coerceAtLeast(0) / 3_600_000L) }

    fun avatarOf(entry: LeaderboardEntry): Avatar? = entry.avatarPuzzleId?.let { avatars[it] }
}

/** Leaderboards (D§9): Weekly (default), Monthly, All-time and Following, paged, with your row pinned. */
class LeaderboardViewModel(
    private val getLeaderboard: GetLeaderboard,
    private val getAvatar: GetAvatar,
    private val time: TimeProvider,
    sessionManager: SessionManager,
    reload: ReloadSignal = ReloadSignal(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(LeaderboardUiState(nowMs = time.nowMillis()))
    val uiState: StateFlow<LeaderboardUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val requestedAvatars = mutableSetOf<String>()

    init {
        viewModelScope.launch { reload.events.collect { load(_uiState.value.tab, refresh = _uiState.value.current.isLoaded) } }
        viewModelScope.launch {
            sessionManager.userProfile.collect { user ->
                _uiState.update { it.copy(isGuest = user != null && user.registeredId() == null) }
            }
        }
        load(LeaderboardTab.WEEKLY, refresh = false)
    }

    fun selectTab(tab: LeaderboardTab) {
        if (tab == _uiState.value.tab) return
        val loaded = _uiState.value.tabs[tab]?.isLoaded == true
        _uiState.update { it.copy(tab = tab, isLoading = !loaded, isRefreshing = false, isLoadingMore = false) }
        if (!loaded) load(tab, refresh = false) else loadJob?.cancel()
    }

    /** Selects a tab by its enum name (Swift passes strings). */
    fun selectTabNamed(name: String) {
        LeaderboardTab.entries.firstOrNull { it.name == name }?.let(::selectTab)
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        load(_uiState.value.tab, refresh = true)
    }

    fun retry() = load(_uiState.value.tab, refresh = false)

    private fun load(tab: LeaderboardTab, refresh: Boolean) {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = !refresh, isRefreshing = refresh, isLoadingMore = false) }
        loadJob = viewModelScope.launch {
            val result = getLeaderboard(tab, offset = 0)
            ensureActive()
            _uiState.update { s ->
                val old = s.tabs[tab] ?: LeaderboardTabState()
                val next = when (result) {
                    is Resource.Success -> result.data!!.let { page ->
                        LeaderboardTabState(page.entries, page.me, page.resetsAtMs, isLoaded = true, canLoadMore = page.hasMore)
                    }
                    is Resource.Error -> old.copy(error = result.error.code)
                    is Resource.Loading -> old
                }
                s.copy(tabs = s.tabs + (tab to next), isLoading = false, isRefreshing = false, nowMs = time.nowMillis())
            }
            loadAvatars()
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.canLoadMore || state.isLoading || state.isRefreshing || state.isLoadingMore) return
        val tab = state.tab
        _uiState.update { it.copy(isLoadingMore = true) }
        loadJob = viewModelScope.launch {
            val result = getLeaderboard(tab, offset = state.entries.size)
            ensureActive()
            _uiState.update { s ->
                val old = s.tabs[tab] ?: LeaderboardTabState()
                val next = when (result) {
                    is Resource.Success -> result.data!!.let { page ->
                        old.copy(
                            entries = (old.entries + page.entries).distinctBy { it.id },
                            me = page.me ?: old.me,
                            canLoadMore = page.hasMore,
                        )
                    }
                    is Resource.Error -> old.copy(canLoadMore = false)
                    is Resource.Loading -> old
                }
                s.copy(tabs = s.tabs + (tab to next), isLoadingMore = false)
            }
            loadAvatars()
        }
    }

    private fun loadAvatars() {
        val state = _uiState.value
        val rows = state.tabs.values.flatMap { it.entries + listOfNotNull(it.me) }
        rows.mapNotNull { it.avatarPuzzleId }.filter { requestedAvatars.add(it) }.forEach { puzzleId ->
            viewModelScope.launch {
                val result = getAvatar(puzzleId)
                if (result is Resource.Success) _uiState.update { it.copy(avatars = it.avatars + (puzzleId to result.data!!)) }
            }
        }
    }
}
