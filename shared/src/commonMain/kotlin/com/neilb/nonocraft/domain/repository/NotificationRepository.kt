package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.NotificationPreferences

interface NotificationRepository {
    suspend fun getPreferences(): Resource<NotificationPreferences>

    /** Saves every switch and returns what the server stored. */
    suspend fun updatePreferences(preferences: NotificationPreferences): Resource<NotificationPreferences>

    /** Ties this device's push token to the signed-in account; keeps the reminder hour the server has. */
    suspend fun registerPushToken(token: String, platform: String, tzOffsetMinutes: Int): Resource<Unit>

    suspend fun unregisterPushToken(token: String): Resource<Unit>
}
