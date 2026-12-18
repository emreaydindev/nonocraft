package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.domain.model.DownloadedPuzzle
import com.neilb.nonocraft.domain.model.OfflineResult
import com.neilb.nonocraft.domain.repository.OfflineRepository
import kotlinx.coroutines.flow.StateFlow

/** Downloaded puzzles (newest first) and the results still waiting to sync. */
class ObserveDownloads(private val repository: OfflineRepository) {
    operator fun invoke(): StateFlow<List<DownloadedPuzzle>> = repository.downloads
    val pendingResults: StateFlow<List<OfflineResult>> get() = repository.pendingResults
}
