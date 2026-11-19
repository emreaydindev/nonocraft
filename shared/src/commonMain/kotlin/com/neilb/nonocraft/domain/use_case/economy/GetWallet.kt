package com.neilb.nonocraft.domain.use_case.economy

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Wallet
import com.neilb.nonocraft.domain.repository.EconomyRepository

/** Fetches the wallet from the server (refills and the daily login hint are applied there). */
class GetWallet(private val repository: EconomyRepository) {
    suspend operator fun invoke(): Resource<Wallet> = repository.refreshWallet()
}
