package com.neilb.nonocraft.domain.use_case.notification

import com.neilb.nonocraft.data.local.PushStateStore
import kotlinx.coroutines.flow.StateFlow

/** True once the first daily is solved and the permission hasn't been asked yet (D§7). */
class ObservePushPrompt(private val store: PushStateStore) {
    operator fun invoke(): StateFlow<Boolean> = store.promptDue
}

/** The native side asked (whatever the answer); never ask again from the app. */
class CompletePushPrompt(private val store: PushStateStore) {
    operator fun invoke() = store.completePrompt()
}
