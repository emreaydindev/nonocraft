package com.neilb.nonocraft.domain.use_case.config

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.RemoteConfig
import com.neilb.nonocraft.domain.repository.ConfigRepository

/** Fetches `/config`; on failure the last known config stays in place. */
class RefreshRemoteConfig(private val repository: ConfigRepository) {
    suspend operator fun invoke(): Resource<RemoteConfig> = repository.refresh()
}
