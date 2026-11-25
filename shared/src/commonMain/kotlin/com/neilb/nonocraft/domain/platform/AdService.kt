package com.neilb.nonocraft.domain.platform

enum class RewardedAdOutcome {
    /** The player watched to the reward; the server still has to verify it (SSV). */
    EARNED,

    /** Closed before the reward. */
    DISMISSED,

    /** No ad loaded yet (or no fill); try again in a moment. */
    NOT_READY,
    FAILED,
}

enum class InterstitialOutcome { SHOWN, NOT_READY }

/**
 * Google Mobile Ads + UMP consent, implemented natively and handed to Koin at startup.
 * Callback style so Swift can implement it; callbacks run on the main thread.
 * The shared layer decides when ads may show (never for Pro, D§11 frequency rules).
 */
interface AdService {
    /**
     * First launch: gathers UMP consent (GDPR/KVKK) when it's needed, then starts the SDK and
     * preloads one rewarded and one interstitial ad. Safe to call on every launch.
     */
    fun start(onReady: () -> Unit)

    /** UMP says ads may be requested (consent given, or not required here). */
    fun canRequestAds(): Boolean

    /** UMP requires a "Privacy options" entry in Settings for this player. */
    fun isPrivacyOptionsRequired(): Boolean

    fun showPrivacyOptions(onDone: () -> Unit)

    /**
     * Shows a rewarded ad whose SSV callback carries [userId] and [customData] ("<kind>:<ref>"),
     * then preloads the next one.
     */
    fun showRewarded(userId: String, customData: String, onResult: (RewardedAdOutcome) -> Unit)

    fun showInterstitial(onClosed: (InterstitialOutcome) -> Unit)
}

/** Used in tests and before a platform registers the real one: never any ad. */
object NoAdService : AdService {
    override fun start(onReady: () -> Unit) = onReady()
    override fun canRequestAds() = false
    override fun isPrivacyOptionsRequired() = false
    override fun showPrivacyOptions(onDone: () -> Unit) = onDone()
    override fun showRewarded(userId: String, customData: String, onResult: (RewardedAdOutcome) -> Unit) =
        onResult(RewardedAdOutcome.NOT_READY)
    override fun showInterstitial(onClosed: (InterstitialOutcome) -> Unit) = onClosed(InterstitialOutcome.NOT_READY)
}
