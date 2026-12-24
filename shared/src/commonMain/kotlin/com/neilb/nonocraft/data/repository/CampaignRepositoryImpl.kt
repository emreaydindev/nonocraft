package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.data.local.SessionCache
import com.neilb.nonocraft.data.mapper.toAvatar
import com.neilb.nonocraft.data.mapper.toPuzzle
import com.neilb.nonocraft.domain.model.Avatar
import kotlinx.coroutines.flow.update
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

class CampaignRepositoryImpl(private val api: CampaignApiService, private val saved: SessionCache? = null) : CampaignRepository {
    private val _progress = MutableStateFlow<CampaignProgress?>(null)
    override val progress: StateFlow<CampaignProgress?> = _progress.asStateFlow()

    override suspend fun refresh(): Resource<CampaignProgress> =
        safeApiCall { api.getProgress() }.mapData { it.toCampaignProgress() }.also { result ->
            if (result is Resource.Success) {
                _progress.value = result.data
                saved?.campaign = result.data
            } else if (result is Resource.Error && result.error.code == ErrorCode.NETWORK && _progress.value == null) {
                // Offline launch: where the player was.
                _progress.value = saved?.campaign
            }
        }

    override fun recordWin(level: Int, rating: Int) {
        val progress = (_progress.value ?: saved?.campaign)?.withWin(level, rating) ?: return
        _progress.value = progress
        saved?.campaign = progress
    }

    private val _solvedArt = MutableStateFlow<Map<Int, Avatar>>(emptyMap())
    override val solvedArt: StateFlow<Map<Int, Avatar>> = _solvedArt.asStateFlow()

    override suspend fun loadSolvedArt(chapter: Int): Resource<Unit> =
        safeApiCall { api.getSolvedLevels(chapter) }.mapData { dto ->
            val art = dto.levels.mapNotNull { level ->
                val number = CampaignProgress.levelOf(level.id) ?: return@mapNotNull null
                level.toPuzzle().toAvatar()?.let { number to it }
            }
            _solvedArt.update { it + art }
        }

    override fun clear() {
        _progress.value = null
        saved?.campaign = null
        _solvedArt.value = emptyMap()
    }
}
