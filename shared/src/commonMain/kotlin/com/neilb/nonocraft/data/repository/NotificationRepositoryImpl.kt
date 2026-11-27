package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.mapper.toNotificationPreferences
import com.neilb.nonocraft.data.mapper.toRequest
import com.neilb.nonocraft.data.remote.dto.NotificationPreferencesDto
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.service.NotificationApiService
import com.neilb.nonocraft.domain.model.NotificationPreferences
import com.neilb.nonocraft.domain.repository.NotificationRepository

class NotificationRepositoryImpl(private val api: NotificationApiService) : NotificationRepository {

    override suspend fun getPreferences(): Resource<NotificationPreferences> =
        safeApiCall { api.getPreferences() }.toPreferences()

    override suspend fun updatePreferences(preferences: NotificationPreferences): Resource<NotificationPreferences> =
        safeApiCall { api.updatePreferences(preferences.toRequest()) }.toPreferences()

    private fun Resource<NotificationPreferencesDto>.toPreferences(): Resource<NotificationPreferences> = when (this) {
        is Resource.Success -> data?.let { Resource.Success(it.toNotificationPreferences()) } ?: Resource.Error(ErrorCode.UNKNOWN)
        is Resource.Error -> Resource.Error(error)
        is Resource.Loading -> Resource.Loading()
    }
}
