package com.neilb.nonocraft.presentation.premium

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.model.AdFrequency
import com.neilb.nonocraft.domain.model.ProductKind
import com.neilb.nonocraft.domain.model.StoreProduct
import com.neilb.nonocraft.presentation.model.PostItem
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedEntry
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedUiState
import com.neilb.nonocraft.presentation.screens.premium.PremiumUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MonetizationTest {
    private val min = 60_000L

    @Test
    fun interstitialThreeWinsAndThreeMinutesApartNeverFirstSessionDailyOrPro() {
        fun due(win: Int, launches: Int = 2, last: Long? = null, now: Long = 100 * min, daily: Boolean = false, pro: Boolean = false) =
            AdFrequency.interstitialDue(win, launches, last, now, daily, pro)
        assertFalse(due(1)); assertFalse(due(2)); assertTrue(due(3))
        assertTrue(due(4), "a missed chance stays due")
        assertFalse(due(3, launches = 1))
        assertFalse(due(3, daily = true))
        assertFalse(due(3, pro = true))
        assertFalse(due(3, last = 98 * min))
        assertTrue(due(3, last = 97 * min))
    }

    @Test
    fun nativeAdAfterEverySixthPostForFreePlayersOnly() {
        val posts = (1..13).map { post("p$it") }
        val free = FeedUiState(posts = posts, showsNativeAds = true).entries
        assertEquals(15, free.size)
        assertEquals(FeedEntry.NativeAd(1), free[6])
        assertEquals(FeedEntry.NativeAd(2), free[13])
        assertEquals(free.map { it.key }.toSet().size, free.size)
        assertTrue(FeedUiState(posts = posts, showsNativeAds = false).entries.none { it is FeedEntry.NativeAd })
        assertEquals(listOf(6, 12), AdFrequency.nativeAdSlots(13))
    }

    @Test
    fun productKindsMatchTheStoreIdsIncludingPlayBasePlans() {
        assertEquals(ProductKind.PRO_YEARLY, ProductKind.fromProductId("nonocraft_pro_yearly:yearly"))
        assertEquals(15, ProductKind.fromProductId("hints_15")!!.hints)
        assertNull(ProductKind.fromProductId("crystals_100"))
    }

    @Test
    fun paywallSavingsComeFromStorePrices() {
        val state = PremiumUiState(
            plans = listOf(
                StoreProduct("nonocraft_pro_monthly", "$3.99", 3_990_000),
                StoreProduct("nonocraft_pro_yearly", "$24.99", 24_990_000, pricePerMonthText = "$2.08", trialDays = 7, isTrialEligible = true),
            ),
        )
        assertEquals(48, state.yearlySavingsPercent)
        assertTrue(state.yearly!!.showsTrial)
        assertFalse(StoreProduct("nonocraft_pro_yearly", "₺799,99", 799_990_000, trialDays = 7, isTrialEligible = false).showsTrial)
        assertNull(PremiumUiState().yearlySavingsPercent)
    }

    @Test
    fun storeErrorCodesAreAppSideOnly() {
        listOf(ErrorCode.AD_NOT_READY, ErrorCode.AD_NOT_COMPLETED, ErrorCode.AD_NOT_VERIFIED, ErrorCode.AD_DAILY_CAP,
            ErrorCode.PURCHASE_NOT_ALLOWED, ErrorCode.STORE_UNAVAILABLE, ErrorCode.PRODUCT_UNAVAILABLE, ErrorCode.PURCHASE_FAILED)
            .forEach { assertNull(ErrorCode.fromBackendCode(it.name)?.takeIf { c -> c != it }) }
    }

    private fun post(id: String) = PostItem(
        id = id, title = id, author = null, createdAtEpochMillis = null, likes = 0, comments = 0, isLiked = false,
        difficulty = null, size = 5, accentColor = 0xFFFFFFFF, pattern = emptyList(),
    )
}
