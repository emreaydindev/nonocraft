package com.neilb.nonocraft.monetization

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.model.ProductKind
import com.neilb.nonocraft.domain.model.StoreProduct
import com.neilb.nonocraft.domain.platform.StoreBilling
import com.neilb.nonocraft.domain.platform.StoreFailure
import com.neilb.nonocraft.domain.platform.StoreOfferingsResult
import com.neilb.nonocraft.domain.platform.StorePurchaseResult
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.PeriodType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.getOfferingsWith
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.getProductsWith
import com.revenuecat.purchases.logInWith
import com.revenuecat.purchases.logOutWith
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.StoreProduct as RcProduct
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith

/**
 * [StoreBilling] on RevenueCat (`purchases-android`). Entitlement `pro` (D§3); app user id = our
 * user id. With no API key (e.g. a CI build) every call reports [StoreFailure.UNAVAILABLE].
 */
class RevenueCatStoreBilling(
    app: Application,
    apiKey: String,
    private val currentActivity: CurrentActivity,
    debugLogs: Boolean,
) : StoreBilling {

    private val configured = apiKey.isNotBlank()
    private val main = Handler(Looper.getMainLooper())
    private var listener: ((Entitlement) -> Unit)? = null
    private val products = mutableMapOf<String, RcProduct>()

    init {
        if (configured) {
            if (debugLogs) Purchases.logLevel = LogLevel.INFO
            Purchases.configure(PurchasesConfiguration.Builder(app, apiKey).build())
            Purchases.sharedInstance.updatedCustomerInfoListener =
                com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener { info -> publish(info) }
        } else {
            Log.w(TAG, "No RevenueCat key: purchases are unavailable")
        }
    }

    private fun publish(info: CustomerInfo): Entitlement {
        val e = info.toEntitlement()
        main.post { listener?.invoke(e) }
        return e
    }

    override fun identify(appUserId: String?) {
        if (!configured) return
        val purchases = Purchases.sharedInstance
        if (appUserId == null) {
            if (!purchases.isAnonymous) purchases.logOutWith(onError = { Log.w(TAG, "logOut: ${it.message}") }) { publish(it) }
        } else if (purchases.appUserID != appUserId) {
            purchases.logInWith(appUserId, onError = { Log.w(TAG, "logIn: ${it.message}") }) { info, _ -> publish(info) }
        } else {
            // Already this user: answer from the cached customer info, so shared code knows Pro is settled.
            purchases.getCustomerInfoWith(onError = { Log.w(TAG, "customerInfo: ${it.message}") }) { publish(it) }
        }
    }

    override fun setEntitlementListener(listener: (Entitlement) -> Unit) {
        this.listener = listener
    }

    override fun fetchProducts(callback: (StoreOfferingsResult) -> Unit) {
        if (!configured) return callback(StoreOfferingsResult(failure = StoreFailure.UNAVAILABLE))
        val purchases = Purchases.sharedInstance
        purchases.getOfferingsWith(onError = { error ->
            // No offerings set up: fall back to the product ids from D§3.
            fetchByIds(callback, error)
        }) { offerings ->
            offerings.all.values.flatMap { it.availablePackages }.forEach { products[it.product.id.substringBefore(':')] = it.product }
            if (ProductKind.entries.all { products.containsKey(it.productId) }) callback(StoreOfferingsResult(map()))
            else fetchByIds(callback, null)
        }
    }

    private fun fetchByIds(callback: (StoreOfferingsResult) -> Unit, offeringsError: PurchasesError?) {
        val missing = ProductKind.entries.map { it.productId }.filterNot { products.containsKey(it) }
        Purchases.sharedInstance.getProductsWith(missing, onError = { error ->
            callback(if (products.isEmpty()) StoreOfferingsResult(failure = error.toFailure()) else StoreOfferingsResult(map()))
        }) { found ->
            found.forEach { p -> products.putIfAbsent(p.id.substringBefore(':'), p) }
            callback(
                if (products.isEmpty()) StoreOfferingsResult(failure = offeringsError?.toFailure() ?: StoreFailure.PRODUCT_UNAVAILABLE)
                else StoreOfferingsResult(map())
            )
        }
    }

    private fun map(): List<StoreProduct> = products.values.map { p ->
        val trial = p.defaultOption?.freePhase?.billingPeriod
        StoreProduct(
            id = p.id.substringBefore(':'),
            priceText = p.price.formatted,
            priceMicros = p.price.amountMicros,
            pricePerMonthText = if (ProductKind.fromProductId(p.id) == ProductKind.PRO_YEARLY) p.pricePerMonth()?.formatted else null,
            trialDays = trial?.days() ?: 0,
            // Google Play only offers a free phase the account is still eligible for.
            isTrialEligible = trial != null,
        )
    }

    override fun purchase(productId: String, callback: (StorePurchaseResult) -> Unit) {
        if (!configured) return callback(StorePurchaseResult(failure = StoreFailure.UNAVAILABLE))
        val product = products[productId] ?: return callback(StorePurchaseResult(failure = StoreFailure.PRODUCT_UNAVAILABLE))
        currentActivity.withActivity { activity ->
            Purchases.sharedInstance.purchaseWith(
                PurchaseParams.Builder(activity, product).build(),
                onError = { error, userCancelled ->
                    callback(
                        when {
                            userCancelled -> StorePurchaseResult(cancelled = true)
                            error.code == PurchasesErrorCode.PaymentPendingError -> StorePurchaseResult(pending = true)
                            else -> StorePurchaseResult(failure = error.toFailure())
                        }
                    )
                },
            ) { _, info -> callback(StorePurchaseResult(entitlement = publish(info))) }
        }
    }

    override fun restore(callback: (StorePurchaseResult) -> Unit) {
        if (!configured) return callback(StorePurchaseResult(failure = StoreFailure.UNAVAILABLE))
        Purchases.sharedInstance.restorePurchasesWith(onError = { callback(StorePurchaseResult(failure = it.toFailure())) }) { info ->
            callback(StorePurchaseResult(entitlement = publish(info)))
        }
    }

    private fun CustomerInfo.toEntitlement(): Entitlement {
        val pro = entitlements[ENTITLEMENT]
        return Entitlement(
            isPro = pro?.isActive == true,
            productId = pro?.productIdentifier?.substringBefore(':'),
            expiresAtMillis = pro?.expirationDate?.time,
            willRenew = pro?.willRenew == true,
            isTrial = pro?.periodType == PeriodType.TRIAL,
            managementUrl = managementURL?.toString(),
        )
    }

    private fun Period.days(): Int = when (unit) {
        Period.Unit.DAY -> value
        Period.Unit.WEEK -> value * 7
        Period.Unit.MONTH -> value * 30
        Period.Unit.YEAR -> value * 365
        else -> 0
    }

    private fun PurchasesError.toFailure(): StoreFailure = when (code) {
        PurchasesErrorCode.NetworkError -> StoreFailure.NETWORK
        PurchasesErrorCode.PurchaseNotAllowedError, PurchasesErrorCode.InsufficientPermissionsError -> StoreFailure.NOT_ALLOWED
        PurchasesErrorCode.ProductNotAvailableForPurchaseError -> StoreFailure.PRODUCT_UNAVAILABLE
        PurchasesErrorCode.ProductAlreadyPurchasedError -> StoreFailure.ALREADY_OWNED
        PurchasesErrorCode.ConfigurationError, PurchasesErrorCode.InvalidCredentialsError, PurchasesErrorCode.StoreProblemError ->
            StoreFailure.UNAVAILABLE
        else -> StoreFailure.UNKNOWN
    }

    private companion object {
        const val TAG = "RevenueCatBilling"
        const val ENTITLEMENT = "pro"
    }
}
