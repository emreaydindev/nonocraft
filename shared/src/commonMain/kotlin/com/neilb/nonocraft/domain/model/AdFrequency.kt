package com.neilb.nonocraft.domain.model

/** Interstitial frequency rules from DECISIONS.md §11. */
object AdFrequency {
    const val INTERSTITIAL_EVERY_NTH_WIN = 3
    const val INTERSTITIAL_MIN_GAP_MILLIS = 4 * 60_000L
    const val NATIVE_AD_EVERY_N_POSTS = 8

    /**
     * Only after dismissing a win, at most every 3rd win and ≥ 4 minutes apart; never in the first
     * session, on daily puzzles or for Pro. [winCount] includes the win just dismissed.
     */
    fun interstitialDue(
        winCount: Int,
        launchCount: Int,
        lastShownMillis: Long?,
        nowMillis: Long,
        isDaily: Boolean,
        isPro: Boolean,
    ): Boolean {
        if (isPro || isDaily || launchCount <= 1) return false
        if (winCount <= 0 || winCount % INTERSTITIAL_EVERY_NTH_WIN != 0) return false
        return lastShownMillis == null || nowMillis - lastShownMillis >= INTERSTITIAL_MIN_GAP_MILLIS
    }

    /** Feed positions (after how many posts) where a native ad goes: after the 8th, 16th, … post. */
    fun nativeAdSlots(postCount: Int): List<Int> =
        (NATIVE_AD_EVERY_N_POSTS..postCount step NATIVE_AD_EVERY_N_POSTS).toList()
}
