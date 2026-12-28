package com.neilb.nonocraft.monetization

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import android.app.Activity
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.neilb.nonocraft.domain.platform.AdService
import com.neilb.nonocraft.domain.platform.InterstitialOutcome
import com.neilb.nonocraft.domain.platform.RewardedAdOutcome
import java.util.concurrent.atomic.AtomicBoolean

/**
 * [AdService] on Google Mobile Ads with UMP consent (GDPR/KVKK). The shared layer decides when an
 * ad may show (never for Pro, D§11 frequency); this class only loads, shows and preloads.
 * The shared layer may call from a background coroutine (the interstitial after a win runs on the
 * app scope), so every entry point that touches an ad hops to the main thread first.
 */
class GoogleAdService(
    private val app: Application,
    private val currentActivity: CurrentActivity,
    private val rewardedUnitId: String,
    private val interstitialUnitId: String,
    private val isDebugBuild: Boolean,
) : AdService {

    private val consent: ConsentInformation = UserMessagingPlatform.getConsentInformation(app)
    private val sdkStarted = AtomicBoolean(false)
    private var rewarded: RewardedAd? = null
    private var interstitial: InterstitialAd? = null
    private var loadingRewarded = false
    private var loadingInterstitial = false
    private val main = Handler(Looper.getMainLooper())
    /** Failed loads in a row; the next try waits longer each time. */
    private var failedRewarded = 0
    private var failedInterstitial = 0

    private fun retryLater(failures: Int, load: () -> Unit) {
        if (failures <= RETRY_SECONDS.size) main.postDelayed(load, RETRY_SECONDS[failures - 1] * 1000L)
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    override fun start(onReady: () -> Unit) {
        // Ads may already be allowed from an earlier session's consent.
        if (consent.canRequestAds()) startSdk()
        currentActivity.withActivity { activity ->
            consent.requestConsentInfoUpdate(
                activity,
                consentParameters(activity),
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                        formError?.let { Log.w(TAG, "consent form: ${it.message}") }
                        if (consent.canRequestAds()) startSdk()
                        onReady()
                    }
                },
                { error ->
                    Log.w(TAG, "consent update: ${error.message}")
                    if (consent.canRequestAds()) startSdk()
                    onReady()
                },
            )
        }
    }

    /**
     * Debug builds only, to test the consent form outside the EEA:
     * `adb shell am start -n com.neilb.nonogram/com.neilb.nonocraft.MainActivity --es ump_test_device <hash from logcat> --ez ump_eea true [--ez ump_reset true]`.
     */
    private fun consentParameters(activity: Activity): ConsentRequestParameters {
        val builder = ConsentRequestParameters.Builder()
        val extras = activity.intent?.extras
        if (isDebugBuild && extras != null) {
            if (extras.getBoolean("ump_reset")) consent.reset()
            val testDevice = extras.getString("ump_test_device")
            if (testDevice != null) {
                builder.setConsentDebugSettings(
                    ConsentDebugSettings.Builder(activity)
                        .addTestDeviceHashedId(testDevice)
                        .apply { if (extras.getBoolean("ump_eea")) setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA) }
                        .build()
                )
            }
        }
        return builder.build()
    }

    private fun startSdk() {
        if (!sdkStarted.compareAndSet(false, true)) return
        MobileAds.initialize(app) {
            loadRewarded()
            loadInterstitial()
        }
    }

    override fun canRequestAds(): Boolean = consent.canRequestAds()

    override fun isPrivacyOptionsRequired(): Boolean =
        consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    override fun showPrivacyOptions(onDone: () -> Unit) {
        currentActivity.withActivity { activity ->
            UserMessagingPlatform.showPrivacyOptionsForm(activity) {
                if (consent.canRequestAds()) startSdk()
                onDone()
            }
        }
    }

    private fun loadRewarded() {
        if (!sdkStarted.get() || rewarded != null || loadingRewarded) return
        loadingRewarded = true
        RewardedAd.load(app, rewardedUnitId, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                loadingRewarded = false
                failedRewarded = 0
                rewarded = ad
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                loadingRewarded = false
                Log.w(TAG, "rewarded load: ${error.message}")
                retryLater(++failedRewarded, ::loadRewarded)
            }
        })
    }

    private fun loadInterstitial() {
        if (!sdkStarted.get() || interstitial != null || loadingInterstitial) return
        loadingInterstitial = true
        InterstitialAd.load(app, interstitialUnitId, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                loadingInterstitial = false
                failedInterstitial = 0
                interstitial = ad
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                loadingInterstitial = false
                Log.w(TAG, "interstitial load: ${error.message}")
                retryLater(++failedInterstitial, ::loadInterstitial)
            }
        })
    }

    override fun showRewarded(userId: String, customData: String, onResult: (RewardedAdOutcome) -> Unit) =
        onMain { showRewardedOnMain(userId, customData, onResult) }

    private fun showRewardedOnMain(userId: String, customData: String, onResult: (RewardedAdOutcome) -> Unit) {
        val ad = rewarded
        val activity = currentActivity.activity
        if (ad == null || activity == null) {
            loadRewarded()
            return onResult(RewardedAdOutcome.NOT_READY)
        }
        rewarded = null
        var earned = false
        var reported = false
        fun report(outcome: RewardedAdOutcome) {
            if (reported) return
            reported = true
            loadRewarded()
            onResult(outcome)
        }
        // SSV: the callback to our backend carries our user id and "<kind>:<ref>".
        ad.setServerSideVerificationOptions(
            ServerSideVerificationOptions.Builder().setUserId(userId).setCustomData(customData).build()
        )
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = report(if (earned) RewardedAdOutcome.EARNED else RewardedAdOutcome.DISMISSED)
            override fun onAdFailedToShowFullScreenContent(error: AdError) = report(RewardedAdOutcome.FAILED)
        }
        ad.show(activity) { earned = true }
    }

    override fun showInterstitial(onClosed: (InterstitialOutcome) -> Unit) = onMain { showInterstitialOnMain(onClosed) }

    private fun showInterstitialOnMain(onClosed: (InterstitialOutcome) -> Unit) {
        val ad = interstitial
        val activity = currentActivity.activity
        if (ad == null || activity == null) {
            loadInterstitial()
            return onClosed(InterstitialOutcome.NOT_READY)
        }
        interstitial = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadInterstitial()
                onClosed(InterstitialOutcome.SHOWN)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                loadInterstitial()
                onClosed(InterstitialOutcome.NOT_READY)
            }
        }
        ad.show(activity)
    }

    private companion object {
        const val TAG = "GoogleAdService"
        val RETRY_SECONDS = listOf(15, 60, 240)
    }
}
