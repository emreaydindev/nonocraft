package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.DownloadedPuzzle
import com.neilb.nonocraft.domain.repository.OfflineRepository

/** The device's copy of a puzzle, if it was downloaded. */
class GetDownloadedPuzzle(private val repository: OfflineRepository) {
    operator fun invoke(puzzleId: String): Resource<DownloadedPuzzle> =
        repository.get(puzzleId)?.let { Resource.Success(it) } ?: Resource.Error(ErrorCode.NOT_FOUND)

    /** The copy of the daily of [date] (`yyyy-MM-dd`). */
    fun daily(date: String): Resource<DownloadedPuzzle> =
        repository.getDaily(date)?.let { Resource.Success(it) } ?: Resource.Error(ErrorCode.NOT_FOUND)
}
