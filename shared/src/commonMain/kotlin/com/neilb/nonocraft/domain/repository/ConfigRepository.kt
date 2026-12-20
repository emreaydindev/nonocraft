package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.RemoteConfig
import kotlinx.coroutines.flow.StateFlow

interface ConfigRepository {
    /** Last known config for this platform: the cached one at launch, then each fresh answer. */
    val config: StateFlow<RemoteConfig>

    /** The latest version the player chose "Later" for; that prompt doesn't come back. */
    var dismissedLatestVersion: String?

    suspend fun refresh(): Resource<RemoteConfig>
}
