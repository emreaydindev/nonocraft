package com.neilb.nonocraft.domain.use_case.config

import com.neilb.nonocraft.domain.model.AppGate
import com.neilb.nonocraft.domain.model.AppVersion
import com.neilb.nonocraft.domain.model.RemoteConfig
import com.neilb.nonocraft.domain.platform.AppInfo
import com.neilb.nonocraft.domain.repository.ConfigRepository

/** Maintenance, forced update, optional update or nothing, for the installed build. */
class GetAppGate(private val repository: ConfigRepository, private val appInfo: AppInfo) {
    operator fun invoke(config: RemoteConfig = repository.config.value): AppGate =
        AppVersion.gate(config, appInfo.version, appInfo.languageCode, repository.dismissedLatestVersion)
}
