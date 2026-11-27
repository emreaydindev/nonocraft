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
)

/** `PUT /notifications/preferences`: only booleans are read; left-out switches keep their value. */
@Serializable
data class UpdateNotificationPreferencesRequest(
    val likeNotifications: Boolean,
    val commentNotifications: Boolean,
    val followNotifications: Boolean,
    val dailyReminder: Boolean,
    val announcements: Boolean,
)
