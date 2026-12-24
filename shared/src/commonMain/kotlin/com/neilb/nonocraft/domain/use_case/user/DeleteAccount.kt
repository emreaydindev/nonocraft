package com.neilb.nonocraft.domain.use_case.user

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.AnalyticsRepository
import com.neilb.nonocraft.domain.repository.UserRepository

class DeleteAccount(
    private val repository: UserRepository,
    private val analytics: AnalyticsRepository? = null,
) {
    suspend operator fun invoke(): Resource<Unit> {
        val result = repository.deleteAccount()
        // Usage statistics never knew the account; whatever comes next still starts under a new random id.
        if (result is Resource.Success) analytics?.reset()
        return result
    }
}
