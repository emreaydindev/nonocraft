package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.dto.DailyArchiveDto
import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.DailyDayDto
import com.neilb.nonocraft.data.remote.dto.PuzzleDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

/** Daily puzzle (DECISIONS.md §7). Every call sends the device's local date; the streak lives in the wallet. */
class DailyApiService(private val client: HttpClient) {

    suspend fun getToday(localDate: String): ApiResponse<PuzzleDto> =
        client.get("daily/today") { parameter("localDate", localDate) }.body()

    /** A date more than five days back is the Pro archive: `PREMIUM_REQUIRED` for everyone else. */
    suspend fun getByDate(date: String, localDate: String): ApiResponse<PuzzleDto> =
        client.get("daily/$date") { parameter("localDate", localDate) }.body()

    /** Dailies from [from] to [to] (inclusive, at most 92 days), newest first. */
    suspend fun getDays(from: String, to: String, localDate: String): ApiResponse<List<DailyDayDto>> =
        client.get("daily/days") {
            parameter("from", from)
            parameter("to", to)
            parameter("localDate", localDate)
        }.body()

    /** How far back the calendar goes. */
    suspend fun getArchive(): ApiResponse<DailyArchiveDto> = client.get("daily/archive").body()
}
