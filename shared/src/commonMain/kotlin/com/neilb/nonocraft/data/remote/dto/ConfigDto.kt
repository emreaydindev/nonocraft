package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /config`, read at app start and when the app comes back to the foreground. */
@Serializable
data class RemoteConfigDto(
    val minVersion: PlatformValuesDto = PlatformValuesDto(),
    val latestVersion: PlatformValuesDto = PlatformValuesDto(),
    val features: FeatureFlagsDto = FeatureFlagsDto(),
    val maintenance: MaintenanceDto = MaintenanceDto(),
    val storeUrl: StoreUrlsDto = StoreUrlsDto(),
    val legal: LegalLinksDto? = null,
    val analyticsConsent: Boolean? = null,
)

@Serializable
data class PlatformValuesDto(val android: String = "0.0.0", val ios: String = "0.0.0")

@Serializable
data class StoreUrlsDto(val android: String? = null, val ios: String? = null)

@Serializable
data class FeatureFlagsDto(val ai: Boolean = true, val ads: Boolean = true, val social: Boolean = true)

@Serializable
data class MaintenanceDto(val enabled: Boolean = false, val message: LocalizedTextDto = LocalizedTextDto())

@Serializable
data class LocalizedTextDto(val en: String = "", val tr: String = "")

@Serializable
data class LegalLinksDto(val privacy: String? = null, val terms: String? = null)
