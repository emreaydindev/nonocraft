package com.neilb.nonocraft.domain.use_case.config

import com.neilb.nonocraft.domain.model.RemoteConfig
import com.neilb.nonocraft.domain.repository.ConfigRepository
import kotlinx.coroutines.flow.StateFlow

/** The server switches (AI kill switch, flags) every screen that hides something reads. */
class ObserveRemoteConfig(private val repository: ConfigRepository) {
    operator fun invoke(): StateFlow<RemoteConfig> = repository.config
}
