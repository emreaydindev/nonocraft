package com.neilb.nonocraft.data

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.DownloadedPuzzle
import com.neilb.nonocraft.domain.model.OfflineResult
import com.neilb.nonocraft.domain.model.OfflineSyncSummary
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.OfflineRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory downloads and queue; [syncError] makes the next syncs fail (offline). */
class FakeOfflineRepository(var syncError: ErrorCode? = null) : OfflineRepository {
    override val downloads = MutableStateFlow<List<DownloadedPuzzle>>(emptyList())
    override val pendingResults = MutableStateFlow<List<OfflineResult>>(emptyList())
    val synced = mutableListOf<OfflineResult>()
    var autoLevels: List<Puzzle> = emptyList()

    override fun get(puzzleId: String) = downloads.value.firstOrNull { it.puzzle.id == puzzleId }
    override fun getDaily(date: String) = downloads.value.firstOrNull { it.puzzle.dailyDate == date }
    override fun saveAuto(puzzle: Puzzle) {
        downloads.value = listOf(DownloadedPuzzle(puzzle, true, 0L)) + downloads.value.filter { it.puzzle.id != puzzle.id }
    }
    override fun saveManual(puzzle: Puzzle) {
        downloads.value = listOf(DownloadedPuzzle(puzzle, false, 0L)) + downloads.value.filter { it.puzzle.id != puzzle.id }
    }
    override fun remove(puzzleId: String) { downloads.value = downloads.value.filter { it.puzzle.id != puzzleId } }
    override suspend fun refreshAutoLevels(count: Int): Resource<Int> {
        val manual = downloads.value.filter { !it.isAuto || it.puzzle.dailyDate != null }
        downloads.value = manual + autoLevels.take(count).filter { a -> manual.none { it.puzzle.id == a.id } }.map { DownloadedPuzzle(it, true, 0L) }
        return Resource.Success(downloads.value.count { it.isAuto })
    }
    override fun clearAuto() { downloads.value = downloads.value.filter { !it.isAuto } }
    override fun enqueue(result: OfflineResult) { pendingResults.value = pendingResults.value + result }
    override suspend fun sync(): Resource<OfflineSyncSummary> {
        syncError?.let { return Resource.Error(it) }
        val sent = pendingResults.value
        synced += sent
        pendingResults.value = emptyList()
        return Resource.Success(OfflineSyncSummary(sent.size, 0, 0, 0))
    }
    override fun clearQueue() { pendingResults.value = emptyList() }
}

/** Only [isPro] is used by the offline use cases. */
class FixedProMonetization(pro: Boolean = false) : com.neilb.nonocraft.domain.repository.MonetizationRepository {
    override val entitlement = MutableStateFlow(com.neilb.nonocraft.domain.model.Entitlement())
    override val isPro = MutableStateFlow(pro)
    override fun identify(userId: String?) = Unit
    override suspend fun products() = Resource.Error<List<com.neilb.nonocraft.domain.model.StoreProduct>>(ErrorCode.STORE_UNAVAILABLE)
    override suspend fun purchase(productId: String) = Resource.Error<com.neilb.nonocraft.domain.model.PurchaseResult>(ErrorCode.STORE_UNAVAILABLE)
    override suspend fun restore() = Resource.Error<com.neilb.nonocraft.domain.model.PurchaseResult>(ErrorCode.STORE_UNAVAILABLE)
}
