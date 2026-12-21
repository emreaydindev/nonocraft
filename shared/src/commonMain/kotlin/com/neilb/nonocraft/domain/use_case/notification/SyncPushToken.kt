package com.neilb.nonocraft.domain.use_case.notification

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.common.utcOffsetMinutes
import com.neilb.nonocraft.data.local.PushStateStore
import com.neilb.nonocraft.domain.platform.PushMessaging
import com.neilb.nonocraft.domain.repository.NotificationRepository

/**
 * Registers this device's push token for [userId] when notifications are allowed and it isn't
 * registered for that account yet (a new token or another account re-registers). Guests count:
 * the daily reminder is for everyone. A changed UTC offset (DST, travel) re-registers too, so the
 * reminder keeps the player's local hour.
 */
class SyncPushToken(
    private val push: PushMessaging,
    private val notifications: NotificationRepository,
    private val store: PushStateStore,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(userId: String?): Boolean {
        if (userId == null || !push.notificationsAllowed()) return false
        val token = push.token() ?: return false
        val offset = utcOffsetMinutes(time.nowMillis())
        if (store.registeredToken == token && store.registeredFor == userId && store.registeredOffset == offset) return true
        val result = notifications.registerPushToken(token, push.platform, offset)
        if (result !is Resource.Success) return false
        store.saveRegistration(token, userId, offset)
        return true
    }
}
