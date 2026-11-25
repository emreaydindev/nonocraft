package com.neilb.nonocraft.domain.use_case.monetization

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.PurchaseResult
import com.neilb.nonocraft.domain.repository.MonetizationRepository

class RestorePurchases(private val repository: MonetizationRepository) {
    suspend operator fun invoke(): Resource<PurchaseResult> = repository.restore()
}
