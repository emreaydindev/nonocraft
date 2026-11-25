package com.neilb.nonocraft.domain.platform

import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.model.StoreProduct

/** Why a store call failed; the shared layer maps it to an `ErrorCode`. */
enum class StoreFailure {
    NETWORK,

    /** Purchases are turned off on this device (parental controls, MDM). */
    NOT_ALLOWED,

    /** The store or RevenueCat isn't set up or reachable. */
    UNAVAILABLE,
    PRODUCT_UNAVAILABLE,
    ALREADY_OWNED,
    UNKNOWN,
}

data class StoreOfferingsResult(
    val products: List<StoreProduct> = emptyList(),
    val failure: StoreFailure? = null,
)

data class StorePurchaseResult(
    val entitlement: Entitlement? = null,
    val cancelled: Boolean = false,
    val pending: Boolean = false,
    val failure: StoreFailure? = null,
)

/**
 * The store, through RevenueCat. Implemented natively (Android `purchases-android`, iOS
 * `purchases-ios`) and handed to Koin at startup. Callback style so Swift can implement it;
 * the shared repository turns the callbacks into suspend calls. Callbacks run on the main thread.
 */
interface StoreBilling {
    /** Our user id as the RevenueCat app user id (null: logged out, RevenueCat uses an anonymous id). */
    fun identify(appUserId: String?)

    /** Called on every entitlement change (purchase, renewal, expiry, restore, another device). */
    fun setEntitlementListener(listener: (Entitlement) -> Unit)

    /** Pro plans and hint packs of the current offering, with store prices and trial eligibility. */
    fun fetchProducts(callback: (StoreOfferingsResult) -> Unit)

    fun purchase(productId: String, callback: (StorePurchaseResult) -> Unit)

    fun restore(callback: (StorePurchaseResult) -> Unit)
}

/** Used in tests and before a platform registers the real one: nothing to buy. */
object UnavailableStoreBilling : StoreBilling {
    override fun identify(appUserId: String?) = Unit
    override fun setEntitlementListener(listener: (Entitlement) -> Unit) = Unit
    override fun fetchProducts(callback: (StoreOfferingsResult) -> Unit) =
        callback(StoreOfferingsResult(failure = StoreFailure.UNAVAILABLE))
    override fun purchase(productId: String, callback: (StorePurchaseResult) -> Unit) =
        callback(StorePurchaseResult(failure = StoreFailure.UNAVAILABLE))
    override fun restore(callback: (StorePurchaseResult) -> Unit) =
        callback(StorePurchaseResult(failure = StoreFailure.UNAVAILABLE))
}
