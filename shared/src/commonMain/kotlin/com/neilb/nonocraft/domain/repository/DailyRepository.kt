package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.model.Puzzle

interface DailyRepository {
    /** Today's daily for the device's local date. */
    suspend fun getToday(): Resource<Puzzle>
    /** The daily of [date] (`yyyy-MM-dd`); dates over five days back need Pro (`ErrorCode.PREMIUM_REQUIRED`). */
    suspend fun getByDate(date: String): Resource<Puzzle>
    /** The last [count] days up to today, newest first, with the player's solved state. */
    suspend fun getRecentDays(count: Int): Resource<List<DailyDay>>
    /** The days from [from] to [to] (inclusive, at most 92) that have a daily; none after today. */
    suspend fun getDays(from: String, to: String): Resource<List<DailyDay>>
    /** The first day that has a daily, or null when there is none yet. */
    suspend fun getFirstDate(): Resource<String?>
}
