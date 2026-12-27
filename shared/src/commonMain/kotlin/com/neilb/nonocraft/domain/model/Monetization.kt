package com.neilb.nonocraft.domain.model

/** Store products from DECISIONS.md §3. The ids match the stores and RevenueCat. */
enum class ProductKind(val productId: String, val hints: Int = 0) {
    PRO_MONTHLY("nonocraft_pro_monthly"),
    PRO_YEARLY("nonocraft_pro_yearly"),
    PRO_LIFETIME("nonocraft_pro_lifetime"),
    HINTS_15("hints_15", hints = 15),
    HINTS_60("hints_60", hints = 60);

    val isPro: Boolean get() = hints == 0

    companion object {
        /** Google Play subscription ids can arrive as "productId:basePlanId". */
        fun fromProductId(id: String): ProductKind? {
            val base = id.substringBefore(':')
            return entries.firstOrNull { it.productId == base }
        }
    }
}

/**
 * A product as the store sells it. Every price text is formatted by the store in the player's
 * currency; the app never shows a hardcoded price (D§3).
 */
data class StoreProduct(
    val id: String,
    val priceText: String,
    /** The price in millionths of the currency unit, for comparing plans (savings badge). */
    val priceMicros: Long,
    /** Yearly only: the store's price per month, formatted. */
    val pricePerMonthText: String? = null,
    /** Free trial length in days, 0 when there is none. */
    val trialDays: Int = 0,
    /** Whether this store account can still start the trial. */
    val isTrialEligible: Boolean = false,
) {
    val kind: ProductKind? get() = ProductKind.fromProductId(id)
    val showsTrial: Boolean get() = trialDays > 0 && isTrialEligible
}

/** What the store says about Pro right now (RevenueCat entitlement `pro`). */
data class Entitlement(
    val isPro: Boolean = false,
    val productId: String? = null,
    /** Null for lifetime or when not Pro. */
    val expiresAtMillis: Long? = null,
    val willRenew: Boolean = false,
    val isTrial: Boolean = false,
    /** The store's subscription management page, when there is one. */
    val managementUrl: String? = null,
) {
    val isLifetime: Boolean get() = isPro && ProductKind.fromProductId(productId ?: "") == ProductKind.PRO_LIFETIME
}

enum class PurchaseOutcome {
    PURCHASED,

    /** The player closed the store sheet. Not an error. */
    CANCELLED,

    /** Waiting for approval (Ask to Buy, pending payment); it completes later. */
    PENDING,
}

/** What a purchase or restore gave, after the server caught up (or gave up waiting). */
data class PurchaseResult(
    val outcome: PurchaseOutcome,
    val kind: ProductKind? = null,
    val entitlement: Entitlement = Entitlement(),
    /** False when the server hadn't seen the purchase yet when we stopped waiting (webhook delay). */
    val serverConfirmed: Boolean = false,
)

/** What a rewarded ad is for (D§11); same names as the backend's custom_data kinds. */
enum class AdRewardKind {
    REVIVE, CRYSTAL, HINT,
    /** One more AI drawing today. */
    DRAWING;

    val apiName: String get() = name.lowercase()
}

enum class AdRewardStatus {
    /** Server verified (SSV) and applied it; a revive grant waits for the revive call. */
    GRANTED,

    /** Verified, but there was nothing to add (crystals full, hints at the free cap). */
    AT_CAP,
}

data class AdReward(
    val kind: AdRewardKind,
    val ref: String,
    val status: AdRewardStatus,
    val wallet: Wallet? = null,
)
