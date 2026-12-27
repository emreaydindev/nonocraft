package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.domain.repository.ConfigRepository
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.use_case.analytics.TrackEvent
import com.neilb.nonocraft.domain.model.AdFrequency
import com.neilb.nonocraft.domain.platform.AdService
import com.neilb.nonocraft.domain.platform.InterstitialOutcome
import com.neilb.nonocraft.domain.platform.RewardedAdOutcome
import com.neilb.nonocraft.domain.repository.AdsRepository
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class AdsRepositoryImpl(
    private val ads: AdService,
    private val monetization: MonetizationRepository,
    private val settings: Settings,
    private val time: TimeProvider,
    private val config: ConfigRepository? = null,
    private val track: TrackEvent = TrackEvent(),
) : AdsRepository {

    private var started = false
    /** The remote switch that turns every ad off. */
    private val isSwitchedOn: Boolean get() = config?.config?.value?.adsEnabled != false

    override fun start() {
        if (started) return
        started = true
        settings[KEY_LAUNCHES] = settings.getInt(KEY_LAUNCHES, 0) + 1
        ads.start {}
    }

    override val rewardedAvailable: Boolean get() = isSwitchedOn && !monetization.isPro.value && ads.canRequestAds()

    override val isPrivacyOptionsRequired: Boolean get() = ads.isPrivacyOptionsRequired()

    override suspend fun showPrivacyOptions() =
        suspendCancellableCoroutine { cont -> ads.showPrivacyOptions { if (cont.isActive) cont.resume(Unit) } }

    override suspend fun showRewarded(userId: String, customData: String): RewardedAdOutcome {
        if (monetization.isPro.value) return RewardedAdOutcome.NOT_READY
        return suspendCancellableCoroutine { cont ->
            ads.showRewarded(userId, customData) { if (cont.isActive) cont.resume(it) }
        }
    }

    override suspend fun afterWinDismissed(isDaily: Boolean): Int {
        val wins = settings.getInt(KEY_WINS, 0) + 1
        settings[KEY_WINS] = wins
        val winsSinceLast = settings.getInt(KEY_WINS_SINCE_INTERSTITIAL, 0) + 1
        settings[KEY_WINS_SINCE_INTERSTITIAL] = winsSinceLast
        val now = time.nowMillis()
        val last = settings.getLongOrNull(KEY_LAST_INTERSTITIAL)
        val due = AdFrequency.interstitialDue(
            winsSinceLast = winsSinceLast,
            launchCount = settings.getInt(KEY_LAUNCHES, 0),
            lastShownMillis = last,
            nowMillis = now,
            isDaily = isDaily,
            isPro = monetization.isPro.value,
        )
        if (due && isSwitchedOn && ads.canRequestAds()) {
            val outcome = suspendCancellableCoroutine { cont -> ads.showInterstitial { if (cont.isActive) cont.resume(it) } }
            if (outcome == InterstitialOutcome.SHOWN) {
                settings[KEY_LAST_INTERSTITIAL] = time.nowMillis()
                settings[KEY_WINS_SINCE_INTERSTITIAL] = 0
                track(AnalyticsEvent.AdShown(AnalyticsEvent.AD_BETWEEN))
            }
        }
        return wins
    }

    private companion object {
        const val KEY_LAUNCHES = "ads_launch_count"
        const val KEY_WINS = "ads_win_count"
        const val KEY_WINS_SINCE_INTERSTITIAL = "ads_wins_since_interstitial"
        const val KEY_LAST_INTERSTITIAL = "ads_last_interstitial_at"
    }
}
