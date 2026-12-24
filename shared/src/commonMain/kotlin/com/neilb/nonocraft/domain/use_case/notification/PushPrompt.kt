package com.neilb.nonocraft.domain.use_case.notification

import com.neilb.nonocraft.data.local.PushStateStore
import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.use_case.analytics.TrackEvent
import com.neilb.nonocraft.domain.platform.NoPushMessaging
import com.neilb.nonocraft.domain.platform.PushMessaging
import kotlinx.coroutines.flow.StateFlow

/** True once the first daily is solved and the permission hasn't been asked yet (D§7). */
class ObservePushPrompt(private val store: PushStateStore) {
    operator fun invoke(): StateFlow<Boolean> = store.promptDue
}

/** The native side asked (whatever the answer); never ask again from the app. */
class CompletePushPrompt(
    private val store: PushStateStore,
    private val push: PushMessaging = NoPushMessaging,
    private val track: TrackEvent = TrackEvent(),
) {
    operator fun invoke() {
        store.completePrompt()
        if (push.notificationsAllowed()) track(AnalyticsEvent.ReminderAllowed)
    }
}
