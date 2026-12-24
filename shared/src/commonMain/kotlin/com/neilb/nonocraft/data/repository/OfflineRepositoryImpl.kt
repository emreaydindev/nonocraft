package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.Constants.Offline
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.OfflineStore
import com.neilb.nonocraft.data.mapper.toPuzzle
import com.neilb.nonocraft.data.remote.dto.OfflineResultDto
import com.neilb.nonocraft.data.remote.dto.OfflineSyncRequest
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.service.OfflineApiService
import com.neilb.nonocraft.domain.model.DownloadedPuzzle
import com.neilb.nonocraft.domain.model.OfflineOutcome
import com.neilb.nonocraft.domain.model.OfflineResult
import com.neilb.nonocraft.domain.model.OfflineSyncSummary
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.OfflineRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class OfflineRepositoryImpl(
    private val api: OfflineApiService,
    private val store: OfflineStore,
    private val time: TimeProvider,
) : OfflineRepository {

    /** One sync at a time, so a result is never sent by two overlapping syncs. */
    private val syncLock = Mutex()

    override val downloads: StateFlow<List<DownloadedPuzzle>> = store.downloads
    override val pendingResults: StateFlow<List<OfflineResult>> = store.queue

    override fun get(puzzleId: String): DownloadedPuzzle? = store.downloads.value.firstOrNull { it.puzzle.id == puzzleId }

    override fun getDaily(date: String): DownloadedPuzzle? = store.downloads.value.firstOrNull { it.puzzle.dailyDate == date }

    override fun saveAuto(puzzle: Puzzle) = store.put(puzzle, isAuto = true, nowMillis = time.nowMillis())

    override fun saveManual(puzzle: Puzzle) = store.put(puzzle, isAuto = false, nowMillis = time.nowMillis())

    override fun remove(puzzleId: String) = store.remove(setOf(puzzleId))

    override suspend fun refreshAutoLevels(count: Int): Resource<Int> {
        return when (val r = safeApiCall { api.getOfflineLevels(count) }) {
            is Resource.Success -> {
                val levels = r.data!!.levels.map { it.toPuzzle() }
                val ids = levels.map { it.id }.toSet()
                // Levels solved meanwhile (no longer in the bundle) leave; the bundle comes in.
                store.remove(store.downloads.value.filter { it.isAuto && it.puzzle.id !in ids && it.puzzle.dailyDate != time.localDate() }.map { it.puzzle.id }.toSet())
                store.putAll(levels, isAuto = true, nowMillis = time.nowMillis())
                Resource.Success(levels.size)
            }
            is Resource.Error -> Resource.Error(r.error)
            is Resource.Loading -> Resource.Loading()
        }
    }

    override fun clearAuto() = store.remove(store.downloads.value.filter { it.isAuto }.map { it.puzzle.id }.toSet())

    override fun enqueue(result: OfflineResult) {
        store.setQueue(store.queue.value.filterNot { it.clientSessionId == result.clientSessionId } + result)
    }

    override suspend fun sync(): Resource<OfflineSyncSummary> = syncLock.withLock {
        var applied = 0
        var rejected = 0
        var stars = 0
        var total: Int? = null
        val solved = mutableSetOf<String>()
        while (true) {
            val batch = store.queue.value.sortedBy { it.playedAtMillis }.take(Offline.SYNC_BATCH)
            if (batch.isEmpty()) break
            val r = safeApiCall { api.sync(OfflineSyncRequest(batch.map { it.toDto() })) }
            if (r is Resource.Error) {
                // Offline or a server error: everything stays queued. A refused batch would never pass; drop it.
                if (r.error.code != ErrorCode.VALIDATION) return@withLock Resource.Error(r.error)
                store.setQueue(store.queue.value - batch.toSet())
                rejected += batch.size
                continue
            }
            val answers = r.data?.results.orEmpty()
            val done = mutableSetOf<String>()
            batch.forEachIndexed { i, sent ->
                val answer = answers.getOrNull(i) ?: return@forEachIndexed
                when (answer.status) {
                    // A duplicate carries the stars its first sync earned; count them once.
                    "applied" -> {
                        applied++
                        stars += answer.starsEarned ?: 0
                        answer.totalStars?.let { total = it }
                        if (sent.outcome == OfflineOutcome.WON.apiName) solved += sent.puzzleId
                        done += sent.clientSessionId
                    }
                    "duplicate" -> { applied++; done += sent.clientSessionId }
                    "rejected" -> { rejected++; done += sent.clientSessionId }
                }
            }
            store.setQueue(store.queue.value.filterNot { it.clientSessionId in done })
            if (done.isEmpty()) break
        }
        Resource.Success(OfflineSyncSummary(applied, rejected, store.queue.value.size, stars, total, solved))
    }

    override fun clearQueue() = store.setQueue(emptyList())

    private fun OfflineResult.toDto() = OfflineResultDto(
        clientSessionId, puzzleId, mode, outcome, timeSeconds, mistakes, localDate, playedAtMillis,
    )
}
