package com.neilb.nonocraft.presentation.screens.campaign

import com.neilb.nonocraft.data.session.ReloadSignal
import com.neilb.nonocraft.domain.model.LevelNodeState
import com.neilb.nonocraft.domain.use_case.campaign.LoadSolvedArt
import com.neilb.nonocraft.domain.use_case.campaign.ObserveSolvedArt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.use_case.campaign.GetCampaignProgress
import com.neilb.nonocraft.domain.use_case.campaign.ObserveCampaignProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import com.neilb.nonocraft.common.Constants.Offline
import com.neilb.nonocraft.domain.use_case.offline.ObserveDownloads
import com.neilb.nonocraft.domain.use_case.offline.RefreshAutoDownloads
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import kotlinx.coroutines.launch

/**
 * The campaign chapter map. Progress comes from the shared campaign repository, so a win in the game
 * (which reloads it) moves the map on without a request of its own.
 */
class CampaignMapViewModel(
    private val tokenManager: TokenManager,
    private val getCampaignProgress: GetCampaignProgress,
    private val observeCampaignProgress: ObserveCampaignProgress,
    private val observeSolvedArt: ObserveSolvedArt,
    private val loadSolvedArt: LoadSolvedArt,
    private val observeDownloads: ObserveDownloads,
    private val refreshAutoDownloads: RefreshAutoDownloads,
    private val observeEntitlement: ObserveEntitlement,
    reload: ReloadSignal = ReloadSignal(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(CampaignMapUiState())
    val uiState: StateFlow<CampaignMapUiState> = _uiState.asStateFlow()

    private val loadingArt = mutableSetOf<Int>()
    private val isGuest: Boolean get() = !tokenManager.isLoggedIn

    init {
        observeOffline()
        viewModelScope.launch { reload.events.collect { onReload() } }
        if (isGuest) {
            _uiState.update { it.copy(isLoading = false, progress = CampaignProgress.fresh(), selectedChapter = 1, isGuest = true) }
        } else {
            observe()
            refresh()
        }
    }

    fun onEvent(event: CampaignMapUiEvent) {
        when (event) {
            CampaignMapUiEvent.Refresh -> if (!isGuest) refresh()
            is CampaignMapUiEvent.SelectChapter -> select(event.number)
            CampaignMapUiEvent.PreviousChapter -> _uiState.value.chapter?.let { select(it.number - 1) }
            CampaignMapUiEvent.SaveOffline -> saveOffline()
            CampaignMapUiEvent.OfflineErrorShown -> _uiState.update { it.copy(offline = it.offline.copy(error = null)) }
            CampaignMapUiEvent.NextChapter -> _uiState.value.chapter?.let { select(it.number + 1) }
        }
    }

    private fun observeOffline() {
        viewModelScope.launch {
            combine(observeDownloads(), observeCampaignProgress(), observeEntitlement.isPro) { downloads, progress, isPro ->
                val current = progress?.currentLevel ?: return@combine Triple(0, 0, isPro)
                val saved = downloads.count { d -> CampaignProgress.levelOf(d.puzzle.id).let { it != null && it >= current } }
                Triple(saved, (minOf(Offline.AUTO_LEVELS_PRO, progress.totalLevels - current + 1) - saved).coerceAtLeast(0), isPro)
            }.collect { (saved, missing, isPro) ->
                _uiState.update { it.copy(offline = it.offline.copy(saved = if (isPro) saved else 0, missing = missing, isLocked = !isPro)) }
            }
        }
    }

    private fun saveOffline() {
        if (_uiState.value.offline.isSaving) return
        _uiState.update { it.copy(offline = it.offline.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            val result = refreshAutoDownloads(force = true)
            _uiState.update { it.copy(offline = it.offline.copy(isSaving = false, error = (result as? Resource.Error)?.error?.code)) }
        }
    }

    private fun select(number: Int) {
        val progress = _uiState.value.progress ?: return
        if (progress.chapter(number) == null) return
        _uiState.update { it.copy(selectedChapter = number) }
        loadArt()
    }

    /** Fetches the pictures of the chapter on screen when a solved level there has none yet. The map works without them. */
    private fun loadArt() {
        val state = _uiState.value
        val chapter = state.chapter?.number ?: return
        if (state.isGuest || chapter in loadingArt) return
        if (state.nodes.none { it.state == LevelNodeState.SOLVED && it.level !in state.solvedArt }) return
        loadingArt += chapter
        viewModelScope.launch {
            loadSolvedArt(chapter)
            loadingArt -= chapter
        }
    }

    private fun observe() {
        viewModelScope.launch { observeSolvedArt().collect { art -> _uiState.update { it.copy(solvedArt = art) } } }
        viewModelScope.launch {
            observeCampaignProgress().collect { progress ->
                if (progress == null) return@collect
                _uiState.update {
                    // Follow the player into a newly opened chapter; otherwise keep the chapter they picked.
                    val moved = progress.currentChapter != it.progress?.currentChapter
                    it.copy(
                        isLoading = false,
                        error = null,
                        progress = progress,
                        selectedChapter = if (moved || it.selectedChapter == null) progress.currentChapter ?: 1 else it.selectedChapter,
                    )
                }
                loadArt()
            }
        }
    }

    /** The guest account may only exist now that there is a connection. */
    private fun onReload() {
        if (isGuest) return
        if (_uiState.value.isGuest) {
            _uiState.update { CampaignMapUiState(offline = it.offline) }
            observe()
        }
        refresh()
    }

    private fun refresh() {
        viewModelScope.launch { reloadAll() }
    }

    /** Returns when the progress is there (pull to refresh). */
    suspend fun reloadAll() {
        if (isGuest) return
        _uiState.update { it.copy(isLoading = it.progress == null, error = null) }
        run {
            val result = getCampaignProgress()
            loadArt()
            if (result is Resource.Error) {
                _uiState.update { it.copy(isLoading = false, error = if (it.progress == null) result.error.code else null) }
            }
        }
    }
}
