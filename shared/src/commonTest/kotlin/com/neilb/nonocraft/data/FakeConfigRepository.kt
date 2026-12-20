package com.neilb.nonocraft.data

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.RemoteConfig
import com.neilb.nonocraft.domain.repository.ConfigRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** `/config` stand-in: [next] is what the next refresh answers (null = offline). */
class FakeConfigRepository(initial: RemoteConfig = RemoteConfig.DEFAULT) : ConfigRepository {
    override val config = MutableStateFlow(initial)
    override var dismissedLatestVersion: String? = null
    var next: RemoteConfig? = initial
    var refreshes = 0

    override suspend fun refresh(): Resource<RemoteConfig> {
        refreshes++
        val answer = next ?: return Resource.Error(AppError(ErrorCode.NETWORK))
        config.value = answer
        return Resource.Success(answer)
    }
}
