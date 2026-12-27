package com.neilb.nonocraft.domain.use_case.monetization

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.use_case.analytics.TrackEvent
import com.neilb.nonocraft.domain.model.AdReward
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.platform.RewardedAdOutcome
import com.neilb.nonocraft.domain.repository.AdsRepository
import com.neilb.nonocraft.domain.repository.EconomyRepository
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * A rewarded ad for a revive, +1 crystal, +1 hint or +1 AI drawing (D§11). The ad's SSV callback carries our user
 * id and "<kind>:<ref>"; after the reward we ask the server for that ref until it has verified it.
 * A granted revive is then used with `RevivePlaySession(sessionId, reward.ref)`.
 */
class WatchRewardedAd(
    private val ads: AdsRepository,
    private val economy: EconomyRepository,
    private val sessionManager: SessionManager,
    private val claimAttempts: Int = 12,
    private val claimInterval: Duration = 1.seconds,
    private val track: TrackEvent = TrackEvent(),
) {
    /** A rewarded ad can be offered now (not Pro, consent and SDK ready). */
    val isAvailable: Boolean get() = ads.rewardedAvailable

    @OptIn(ExperimentalUuidApi::class)
    suspend operator fun invoke(kind: AdRewardKind): Resource<AdReward> {
        if (!ads.rewardedAvailable) return Resource.Error(ErrorCode.AD_NOT_READY)
        val userId = sessionManager.userProfile.value?.id
            ?: run { sessionManager.refreshSession(); sessionManager.userProfile.value?.id }
            ?: return Resource.Error(ErrorCode.UNAUTHORIZED)
        if (economy.wallet.value?.rewardedAdsLeft == 0) return Resource.Error(ErrorCode.AD_DAILY_CAP)

        val ref = Uuid.random().toString()
        val outcome = ads.showRewarded(userId, "${kind.apiName}:$ref")
        if (outcome == RewardedAdOutcome.EARNED || outcome == RewardedAdOutcome.DISMISSED) track(AnalyticsEvent.AdShown(kind.apiName))
        if (outcome == RewardedAdOutcome.DISMISSED) track(AnalyticsEvent.AdRefused(kind.apiName))
        when (outcome) {
            RewardedAdOutcome.EARNED -> Unit
            RewardedAdOutcome.DISMISSED -> return Resource.Error(ErrorCode.AD_NOT_COMPLETED)
            RewardedAdOutcome.NOT_READY, RewardedAdOutcome.FAILED -> return Resource.Error(ErrorCode.AD_NOT_READY)
        }
        repeat(claimAttempts) { attempt ->
            when (val claim = economy.claimAd(ref, kind)) {
                is Resource.Success -> claim.data?.let { return Resource.Success(it) }
                is Resource.Error -> if (claim.error.code != ErrorCode.NETWORK) return Resource.Error(claim.error)
                is Resource.Loading -> Unit
            }
            if (attempt < claimAttempts - 1) delay(claimInterval)
        }
        return Resource.Error(ErrorCode.AD_NOT_VERIFIED)
    }
}
