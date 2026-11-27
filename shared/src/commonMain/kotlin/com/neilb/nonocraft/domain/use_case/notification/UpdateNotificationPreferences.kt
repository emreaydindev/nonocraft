package com.neilb.nonocraft.domain.use_case.notification

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.NotificationPreferences
import com.neilb.nonocraft.domain.repository.NotificationRepository

class UpdateNotificationPreferences(private val repository: NotificationRepository) {
    suspend operator fun invoke(preferences: NotificationPreferences): Resource<NotificationPreferences> =
        repository.updatePreferences(preferences)
}
