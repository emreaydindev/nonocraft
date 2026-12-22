package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.LocalDates
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.common.mapData
import com.neilb.nonocraft.data.mapper.toDailyDay
import com.neilb.nonocraft.data.mapper.toPuzzle
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.service.DailyApiService
import com.neilb.nonocraft.domain.repository.DailyRepository

class DailyRepositoryImpl(
    private val api: DailyApiService,
    private val time: TimeProvider,
) : DailyRepository {
    override suspend fun getToday() =
        safeApiCall { api.getToday(time.localDate()) }.mapData { it.toPuzzle() }

    override suspend fun getByDate(date: String) =
        safeApiCall { api.getByDate(date, time.localDate()) }.mapData { it.toPuzzle() }

    override suspend fun getRecentDays(count: Int) = time.localDate().let { today ->
        getDays(LocalDates.plusDays(today, -(count - 1)), today)
    }

    override suspend fun getDays(from: String, to: String) =
        safeApiCall { api.getDays(from, to, time.localDate()) }.mapData { days -> days.map { it.toDailyDay() } }

    override suspend fun getFirstDate(): Resource<String?> = when (val result = safeApiCall { api.getArchive() }) {
        is Resource.Success -> Resource.Success(result.data?.firstDate)
        is Resource.Error -> Resource.Error(result.error)
        is Resource.Loading -> Resource.Loading()
    }
}
