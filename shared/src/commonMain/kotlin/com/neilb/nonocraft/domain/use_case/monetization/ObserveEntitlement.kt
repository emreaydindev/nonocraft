package com.neilb.nonocraft.domain.use_case.monetization

import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import kotlinx.coroutines.flow.StateFlow

/** The store entitlement (manage link, renewal) and whether the player is Pro. */
class ObserveEntitlement(private val repository: MonetizationRepository) {
    operator fun invoke(): StateFlow<Entitlement> = repository.entitlement
    val isPro: StateFlow<Boolean> get() = repository.isPro
}
