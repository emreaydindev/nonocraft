package com.neilb.nonocraft.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * App-lifetime scope for short calls that must outlive a screen, e.g. closing a play session
 * after the game screen's ViewModel is cleared.
 */
class AppScope(val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default))
