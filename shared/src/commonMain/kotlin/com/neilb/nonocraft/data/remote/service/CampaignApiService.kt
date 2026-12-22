package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.dto.SolvedLevelsDto
import io.ktor.client.request.parameter
import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.LevelProgressDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get

class CampaignApiService(private val client: HttpClient) {
    /** Needs an account (401 for guests). */
    suspend fun getProgress(): ApiResponse<LevelProgressDto> = client.get("puzzles/levels/progress").body()

    /** The solved levels of one chapter, whole. */
    suspend fun getSolvedLevels(chapter: Int): ApiResponse<SolvedLevelsDto> =
        client.get("puzzles/levels/solved") { parameter("chapter", chapter) }.body()
}
