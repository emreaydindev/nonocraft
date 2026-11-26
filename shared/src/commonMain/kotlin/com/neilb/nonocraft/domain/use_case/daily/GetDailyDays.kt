package com.neilb.nonocraft.domain.use_case.daily

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.repository.DailyRepository

/** The daily calendar: the last [count] days up to today, newest first, solved or not. */
class GetDailyDays(private val repository: DailyRepository) {
    suspend operator fun invoke(count: Int): Resource<List<DailyDay>> =
        repository.getRecentDays(count.coerceIn(1, MAX_DAYS))

    companion object {
        /** The backend lists at most 92 days per call. */
        const val MAX_DAYS = 92
    }
}
