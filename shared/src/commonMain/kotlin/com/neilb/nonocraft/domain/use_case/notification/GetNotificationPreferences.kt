package com.neilb.nonocraft.domain.use_case.notification

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.NotificationPreferences
import com.neilb.nonocraft.domain.repository.NotificationRepository

class GetNotificationPreferences(private val repository: NotificationRepository) {
    suspend operator fun invoke(): Resource<NotificationPreferences> = repository.getPreferences()
}
