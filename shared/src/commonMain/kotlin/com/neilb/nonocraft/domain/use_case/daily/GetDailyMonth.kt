package com.neilb.nonocraft.domain.use_case.daily

import com.neilb.nonocraft.common.LocalDates
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.repository.DailyRepository

/** One month of the daily calendar; solved days carry their picture. */
class GetDailyMonth(private val repository: DailyRepository) {
    suspend operator fun invoke(year: Int, month: Int): Resource<List<DailyDay>> =
        repository.getDays(LocalDates.of(year, month, 1), LocalDates.of(year, month, LocalDates.daysInMonth(year, month)))
}

/** The first day of the daily calendar. */
class GetFirstDailyDate(private val repository: DailyRepository) {
    suspend operator fun invoke(): Resource<String?> = repository.getFirstDate()
}
