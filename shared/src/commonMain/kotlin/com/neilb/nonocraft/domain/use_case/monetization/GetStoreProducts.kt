package com.neilb.nonocraft.domain.use_case.monetization

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.StoreProduct
import com.neilb.nonocraft.domain.repository.MonetizationRepository

/** Pro plans and hint packs with store prices and trial eligibility (D§3). */
class GetStoreProducts(private val repository: MonetizationRepository) {
    suspend operator fun invoke(): Resource<List<StoreProduct>> = repository.products()
}
