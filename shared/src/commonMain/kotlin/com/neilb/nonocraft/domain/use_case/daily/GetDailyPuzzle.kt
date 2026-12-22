package com.neilb.nonocraft.domain.use_case.daily

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.DailyRepository

/** Today's daily (no date) or a past day's; one over five days back needs Pro (`ErrorCode.PREMIUM_REQUIRED`, D§7). */
class GetDailyPuzzle(private val repository: DailyRepository) {
    suspend operator fun invoke(date: String? = null): Resource<Puzzle> =
        if (date == null) repository.getToday() else repository.getByDate(date)
}
