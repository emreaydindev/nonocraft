package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.OfflineLevelsDto
import com.neilb.nonocraft.data.remote.dto.OfflineSyncDto
import com.neilb.nonocraft.data.remote.dto.OfflineSyncRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody

/** Offline play (DECISIONS.md §6): Pro's level bundle and the queued-results sync. */
class OfflineApiService(private val client: HttpClient) {

    suspend fun getOfflineLevels(count: Int): ApiResponse<OfflineLevelsDto> =
        client.get("puzzles/levels/offline") { parameter("count", count) }.body()

    suspend fun sync(request: OfflineSyncRequest): ApiResponse<OfflineSyncDto> =
        client.post("sessions/offline") { setBody(request) }.body()
}
