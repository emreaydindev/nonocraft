package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.OfflineRepository

class RemoveDownload(private val repository: OfflineRepository) {
    operator fun invoke(puzzleId: String): Resource<Unit> {
        repository.remove(puzzleId)
        return Resource.Success(Unit)
    }
}
