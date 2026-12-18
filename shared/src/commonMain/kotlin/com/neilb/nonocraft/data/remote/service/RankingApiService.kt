package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.RankingBoardDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

class RankingApiService(private val client: HttpClient) {

    suspend fun getRanking(period: String, scope: String, limit: Int, offset: Int): ApiResponse<RankingBoardDto> =
        client.get("ranking") {
            parameter("period", period)
            parameter("scope", scope)
            parameter("limit", limit)
            parameter("offset", offset)
        }.body()

}
