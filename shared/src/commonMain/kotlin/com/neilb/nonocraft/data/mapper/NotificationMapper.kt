package com.neilb.nonocraft.data.mapper

import com.neilb.nonocraft.data.remote.dto.NotificationPreferencesDto
import com.neilb.nonocraft.data.remote.dto.UpdateNotificationPreferencesRequest
import com.neilb.nonocraft.domain.model.NotificationPreferences

/** The app has one "Likes and comments" switch; it is on while either server switch is on. */
fun NotificationPreferencesDto.toNotificationPreferences() = NotificationPreferences(
    dailyReminder = dailyReminder,
    newFollowers = followNotifications,
    likesAndComments = likeNotifications || commentNotifications,
    announcements = announcements,
)

fun NotificationPreferences.toRequest() = UpdateNotificationPreferencesRequest(
    likeNotifications = likesAndComments,
    commentNotifications = likesAndComments,
    followNotifications = newFollowers,
    dailyReminder = dailyReminder,
    announcements = announcements,
)
