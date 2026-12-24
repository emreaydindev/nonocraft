package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.DownloadedPuzzle
import com.neilb.nonocraft.domain.repository.OfflineRepository
import com.neilb.nonocraft.domain.repository.PuzzleRepository

/**
 * Keeps a puzzle for offline play (D§6): Pro only ([ErrorCode.PREMIUM_REQUIRED]), up to 200 (the auto
 * bundle doesn't count). Downloading one again refreshes it; past the limit it answers [ErrorCode.DOWNLOAD_LIMIT].
 */
class DownloadPuzzle(
    private val offline: OfflineRepository,
    private val puzzles: PuzzleRepository,
    private val allowance: OfflineAllowance,
) {
    suspend operator fun invoke(puzzleId: String): Resource<DownloadedPuzzle> {
        if (!allowance.isPro) return Resource.Error(ErrorCode.PREMIUM_REQUIRED)
        val already = offline.get(puzzleId)
        val manual = offline.downloads.value.count { !it.isAuto }
        if (already?.isAuto != false && manual >= allowance.limit) return Resource.Error(ErrorCode.DOWNLOAD_LIMIT)
        return when (val r = puzzles.getPuzzleById(puzzleId)) {
            is Resource.Success -> {
                offline.saveManual(r.data!!)
                offline.get(puzzleId)?.let { Resource.Success(it) } ?: Resource.Error(ErrorCode.UNKNOWN)
            }
            is Resource.Error -> Resource.Error(r.error)
            is Resource.Loading -> Resource.Loading()
        }
    }
}
