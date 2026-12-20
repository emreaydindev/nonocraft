package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.RemoteConfigDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get

class ConfigApiService(private val client: HttpClient) {
    suspend fun getConfig(): ApiResponse<RemoteConfigDto> = client.get("config").body()
}
