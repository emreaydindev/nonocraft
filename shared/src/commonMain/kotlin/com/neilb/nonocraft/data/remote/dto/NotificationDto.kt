package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET` / `PUT /notifications/preferences` response. */
@Serializable
data class NotificationPreferencesDto(
    val likeNotifications: Boolean = true,
    val commentNotifications: Boolean = true,
    val followNotifications: Boolean = true,
    val dailyReminder: Boolean = true,
    val announcements: Boolean = false,
    /** Local hour of the daily reminder; only kept on registered devices. */
    val reminderHour: Int? = null,
)

/** `POST /notifications/register`: the device token for the signed-in account. */
@Serializable
data class RegisterPushTokenRequest(
    val token: String,
    val platform: String,
    val tzOffsetMinutes: Int,
    val reminderHour: Int,
)

/** `POST /notifications/unregister`. */
@Serializable
data class UnregisterPushTokenRequest(val token: String)

/** `PUT /notifications/preferences`: only booleans are read; left-out switches keep their value. */
@Serializable
data class UpdateNotificationPreferencesRequest(
    val likeNotifications: Boolean,
    val commentNotifications: Boolean,
    val followNotifications: Boolean,
    val dailyReminder: Boolean,
    val announcements: Boolean,
)
