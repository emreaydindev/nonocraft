package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.OfflineResult
import com.neilb.nonocraft.domain.repository.OfflineRepository

class QueueOfflineResult(private val repository: OfflineRepository) {
    operator fun invoke(result: OfflineResult): Resource<Unit> {
        repository.enqueue(result)
        return Resource.Success(Unit)
    }
}
