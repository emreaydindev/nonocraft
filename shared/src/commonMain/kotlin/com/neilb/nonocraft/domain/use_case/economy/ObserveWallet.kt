package com.neilb.nonocraft.domain.use_case.economy

import com.neilb.nonocraft.domain.model.Wallet
import com.neilb.nonocraft.domain.repository.EconomyRepository
import kotlinx.coroutines.flow.StateFlow

/** The last wallet the server sent, shared by every screen. */
class ObserveWallet(private val repository: EconomyRepository) {
    operator fun invoke(): StateFlow<Wallet?> = repository.wallet
}
