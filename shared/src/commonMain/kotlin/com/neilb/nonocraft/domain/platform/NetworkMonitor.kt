package com.neilb.nonocraft.domain.platform

import kotlinx.coroutines.flow.StateFlow

/** The device's connection, from ConnectivityManager (Android) or NWPathMonitor (iOS). */
interface NetworkMonitor {
    /** A network with internet is up (not a guarantee the API answers). */
    val isOnline: StateFlow<Boolean>

    /** On Wi-Fi or another unmetered network: Pro's campaign levels download only then (D§6). */
    val isUnmetered: StateFlow<Boolean>
}

/** Tests and previews: always online on Wi-Fi. */
object AlwaysOnlineNetworkMonitor : NetworkMonitor {
    override val isOnline: StateFlow<Boolean> = kotlinx.coroutines.flow.MutableStateFlow(true)
    override val isUnmetered: StateFlow<Boolean> = kotlinx.coroutines.flow.MutableStateFlow(true)
}
