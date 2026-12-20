package com.neilb.nonocraft.domain.use_case.notification

import com.neilb.nonocraft.data.local.PushStateStore
import com.neilb.nonocraft.domain.repository.NotificationRepository

/** Before signing out: the server stops sending this account's pushes to this device. */
class UnregisterPushToken(
    private val notifications: NotificationRepository,
    private val store: PushStateStore,
) {
    suspend operator fun invoke() {
        val token = store.registeredToken ?: return
        notifications.unregisterPushToken(token)
        store.clearRegistration()
    }
}
