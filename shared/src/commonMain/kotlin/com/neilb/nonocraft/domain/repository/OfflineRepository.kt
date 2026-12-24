package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.DownloadedPuzzle
import com.neilb.nonocraft.domain.model.OfflineResult
import com.neilb.nonocraft.domain.model.OfflineSyncSummary
import com.neilb.nonocraft.domain.model.Puzzle
import kotlinx.coroutines.flow.StateFlow

/** Downloaded puzzles and the queue of offline results (DECISIONS.md §6). */
interface OfflineRepository {
    /** Newest first. */
    val downloads: StateFlow<List<DownloadedPuzzle>>
    val pendingResults: StateFlow<List<OfflineResult>>

    fun get(puzzleId: String): DownloadedPuzzle?

    /** The copy of the daily of [date] (`yyyy-MM-dd`). */
    fun getDaily(date: String): DownloadedPuzzle?

    /** Keeps [puzzle] as a manual download (replacing an older copy). */
    fun saveManual(puzzle: Puzzle)
    /** Keeps [puzzle] until the next refresh, like the auto levels. */
    fun saveAuto(puzzle: Puzzle)
    fun remove(puzzleId: String)

    /** `GET /puzzles/levels/offline`: replaces the auto-downloaded levels (today's daily stays); returns how many there are now. */
    suspend fun refreshAutoLevels(count: Int): Resource<Int>
    fun clearAuto()

    fun enqueue(result: OfflineResult)

    /** Sends the queue in batches; applied and refused results leave it, the rest stay for later. */
    suspend fun sync(): Resource<OfflineSyncSummary>

    /** Logout: the queue belonged to that account. Downloads stay (they are public puzzles). */
    fun clearQueue()
}
