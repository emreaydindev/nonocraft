package com.neilb.nonocraft.domain.use_case.monetization

import com.neilb.nonocraft.domain.repository.AdsRepository

/** App launch: counts the session and runs UMP consent, then starts the ads SDK. */
class StartAds(private val ads: AdsRepository) {
    operator fun invoke() = ads.start()
    val isPrivacyOptionsRequired: Boolean get() = ads.isPrivacyOptionsRequired
    suspend fun showPrivacyOptions() = ads.showPrivacyOptions()
}
