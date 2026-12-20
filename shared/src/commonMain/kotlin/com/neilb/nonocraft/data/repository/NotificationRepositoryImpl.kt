package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.mapper.toNotificationPreferences
import com.neilb.nonocraft.data.mapper.toRequest
import com.neilb.nonocraft.data.remote.dto.NotificationPreferencesDto
import com.neilb.nonocraft.data.remote.dto.RegisterPushTokenRequest
import com.neilb.nonocraft.data.remote.dto.UnregisterPushTokenRequest
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.service.NotificationApiService
import com.neilb.nonocraft.domain.model.NotificationPreferences
import com.neilb.nonocraft.domain.repository.NotificationRepository

class NotificationRepositoryImpl(private val api: NotificationApiService) : NotificationRepository {

    override suspend fun getPreferences(): Resource<NotificationPreferences> =
        safeApiCall { api.getPreferences() }.toPreferences()

    override suspend fun updatePreferences(preferences: NotificationPreferences): Resource<NotificationPreferences> =
        safeApiCall { api.updatePreferences(preferences.toRequest()) }.toPreferences()

    override suspend fun registerPushToken(token: String, platform: String, tzOffsetMinutes: Int): Resource<Unit> {
        // Registering always sends an hour; reuse the stored one so a re-register doesn't reset it.
        val hour = (safeApiCall { api.getPreferences() } as? Resource.Success)?.data?.reminderHour ?: DEFAULT_REMINDER_HOUR
        return safeApiCall { api.register(RegisterPushTokenRequest(token, platform, tzOffsetMinutes, hour)) }
    }

    override suspend fun unregisterPushToken(token: String): Resource<Unit> =
        safeApiCall { api.unregister(UnregisterPushTokenRequest(token)) }

    private fun Resource<NotificationPreferencesDto>.toPreferences(): Resource<NotificationPreferences> = when (this) {
        is Resource.Success -> data?.let { Resource.Success(it.toNotificationPreferences()) } ?: Resource.Error(ErrorCode.UNKNOWN)
        is Resource.Error -> Resource.Error(error)
        is Resource.Loading -> Resource.Loading()
    }

    private companion object {
        const val DEFAULT_REMINDER_HOUR = 19
    }
}
