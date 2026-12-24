package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.remote.dto.RemoteConfigDto
import com.neilb.nonocraft.data.remote.safeApiCallRaw
import com.neilb.nonocraft.data.remote.service.ConfigApiService
import com.neilb.nonocraft.domain.model.RemoteConfig
import com.neilb.nonocraft.domain.platform.AppInfo
import com.neilb.nonocraft.domain.platform.AppPlatform
import com.neilb.nonocraft.domain.repository.ConfigRepository
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/**
 * Keeps the last `/config` answer so an offline launch still knows the minimum version and the AI
 * switch. Maintenance is never restored from the cache: offline play must not be blocked by an
 * outage that may be over.
 */
class ConfigRepositoryImpl(
    private val api: ConfigApiService,
    private val settings: Settings,
    private val appInfo: AppInfo,
    private val json: Json,
) : ConfigRepository {

    private val _config = MutableStateFlow(readCache()?.toModel(appInfo.platform)?.copy(maintenance = false) ?: RemoteConfig.DEFAULT)
    override val config: StateFlow<RemoteConfig> = _config.asStateFlow()

    override var dismissedLatestVersion: String?
        get() = settings.getStringOrNull(KEY_DISMISSED)
        set(value) = if (value == null) settings.remove(KEY_DISMISSED) else settings.putString(KEY_DISMISSED, value)

    override suspend fun refresh(): Resource<RemoteConfig> =
        when (val result = safeApiCallRaw { api.getConfig() }) {
            is Resource.Success -> {
                val dto = result.data?.data
                if (result.data?.success != true || dto == null) {
                    Resource.Error(AppError(ErrorCode.UNKNOWN, detail = result.data?.error))
                } else {
                    settings.putString(KEY_CACHE, json.encodeToString(RemoteConfigDto.serializer(), dto))
                    val model = dto.toModel(appInfo.platform)
                    _config.value = model
                    Resource.Success(model)
                }
            }
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    private fun readCache(): RemoteConfigDto? = settings.getStringOrNull(KEY_CACHE)?.let {
        runCatching { json.decodeFromString(RemoteConfigDto.serializer(), it) }.getOrNull()
    }

    private companion object {
        const val KEY_CACHE = "remote_config_cache"
        const val KEY_DISMISSED = "remote_config_dismissed_latest"
    }
}

internal fun RemoteConfigDto.toModel(platform: AppPlatform): RemoteConfig {
    val ios = platform == AppPlatform.IOS
    return RemoteConfig(
        minVersion = if (ios) minVersion.ios else minVersion.android,
        latestVersion = if (ios) latestVersion.ios else latestVersion.android,
        aiEnabled = features.ai,
        adsEnabled = features.ads,
        socialEnabled = features.social,
        maintenance = maintenance.enabled,
        maintenanceMessageEn = maintenance.message.en,
        maintenanceMessageTr = maintenance.message.tr,
        storeUrl = if (ios) storeUrl.ios else storeUrl.android,
        analyticsConsentRequired = analyticsConsent,
    )
}
