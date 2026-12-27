package com.neilb.nonocraft.domain.model

/** Interstitial frequency rules from DECISIONS.md §11. */
object AdFrequency {
    const val INTERSTITIAL_EVERY_N_WINS = 3
    const val INTERSTITIAL_MIN_GAP_MILLIS = 3 * 60_000L
    const val NATIVE_AD_EVERY_N_POSTS = 6

    /**
     * Only after dismissing a win, once there were 3 wins and 3 minutes since the last one; never in
     * the first session, on daily puzzles or for Pro. [winsSinceLast] includes the win just dismissed.
     * An ad that couldn't be shown (too soon, a daily, none loaded) stays due for the next win.
     */
    fun interstitialDue(
        winsSinceLast: Int,
        launchCount: Int,
        lastShownMillis: Long?,
        nowMillis: Long,
        isDaily: Boolean,
        isPro: Boolean,
    ): Boolean {
        if (isPro || isDaily || launchCount <= 1) return false
        if (winsSinceLast < INTERSTITIAL_EVERY_N_WINS) return false
        return lastShownMillis == null || nowMillis - lastShownMillis >= INTERSTITIAL_MIN_GAP_MILLIS
    }

    /** Feed positions (after how many posts) where a native ad goes: after the 6th, 12th, … post. */
    fun nativeAdSlots(postCount: Int): List<Int> =
        (NATIVE_AD_EVERY_N_POSTS..postCount step NATIVE_AD_EVERY_N_POSTS).toList()
}
