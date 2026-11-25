package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.model.PurchaseResult
import com.neilb.nonocraft.domain.model.StoreProduct
import kotlinx.coroutines.flow.StateFlow

/** Pro and hint packs through the store (DECISIONS.md §3). The server stays authoritative for perks. */
interface MonetizationRepository {
    /** The store's entitlement; updates on purchase, renewal, expiry and restore. */
    val entitlement: StateFlow<Entitlement>

    /** Pro per the store or the server wallet, whichever knows first; drives ads and Pro UI. */
    val isPro: StateFlow<Boolean>

    /** RevenueCat app user id = our user id; null on logout. Follows the signed-in profile on its own. */
    fun identify(userId: String?)

    suspend fun products(): Resource<List<StoreProduct>>

    /** Buys, then waits a few seconds for the server (RevenueCat webhook) to show the result. */
    suspend fun purchase(productId: String): Resource<PurchaseResult>

    suspend fun restore(): Resource<PurchaseResult>
}
