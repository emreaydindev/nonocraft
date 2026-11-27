package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.NotificationPreferencesDto
import com.neilb.nonocraft.data.remote.dto.UpdateNotificationPreferencesRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody

/** The signed-in account's push switches. */
class NotificationApiService(private val client: HttpClient) {

    suspend fun getPreferences(): ApiResponse<NotificationPreferencesDto> = client.get("notifications/preferences").body()

    suspend fun updatePreferences(body: UpdateNotificationPreferencesRequest): ApiResponse<NotificationPreferencesDto> =
        client.put("notifications/preferences") { setBody(body) }.body()
}
