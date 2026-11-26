package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.model.Puzzle

interface DailyRepository {
    /** Today's daily for the device's local date. */
    suspend fun getToday(): Resource<Puzzle>
    /** The daily of [date] (`yyyy-MM-dd`); past dates need Pro (`ErrorCode.PREMIUM_REQUIRED`). */
    suspend fun getByDate(date: String): Resource<Puzzle>
    /** The last [count] days up to today, newest first, with the player's solved state. */
    suspend fun getRecentDays(count: Int): Resource<List<DailyDay>>
}
