package com.neilb.nonocraft.data.session

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * "The data on screen may be old": the connection came back, or the app was away for a while. The
 * profile is already fresh when it fires (AppViewModel); every open screen reloads its own part.
 */
class ReloadSignal {
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun fire() {
        _events.tryEmit(Unit)
    }
}
