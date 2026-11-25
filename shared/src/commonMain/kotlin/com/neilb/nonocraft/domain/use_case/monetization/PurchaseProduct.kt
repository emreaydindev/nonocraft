package com.neilb.nonocraft.domain.use_case.monetization

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.PurchaseResult
import com.neilb.nonocraft.domain.repository.MonetizationRepository

class PurchaseProduct(private val repository: MonetizationRepository) {
    suspend operator fun invoke(productId: String): Resource<PurchaseResult> = repository.purchase(productId)
}
