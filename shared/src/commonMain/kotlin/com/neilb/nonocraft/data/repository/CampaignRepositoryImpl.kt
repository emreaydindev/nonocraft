package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.mapData
import com.neilb.nonocraft.data.mapper.toCampaignProgress
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.service.CampaignApiService
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.repository.CampaignRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CampaignRepositoryImpl(private val api: CampaignApiService) : CampaignRepository {
    private val _progress = MutableStateFlow<CampaignProgress?>(null)
    override val progress: StateFlow<CampaignProgress?> = _progress.asStateFlow()

    override suspend fun refresh(): Resource<CampaignProgress> =
        safeApiCall { api.getProgress() }.mapData { it.toCampaignProgress() }.also { result ->
            if (result is Resource.Success) _progress.value = result.data
        }

    override fun clear() {
        _progress.value = null
    }
}
