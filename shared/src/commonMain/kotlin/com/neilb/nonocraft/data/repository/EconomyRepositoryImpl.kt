package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.remote.dto.AdClaimRequest
import com.neilb.nonocraft.domain.model.AdReward
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.model.AdRewardStatus
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.mapper.toDomain
import com.neilb.nonocraft.data.mapper.toHintBoard
import com.neilb.nonocraft.data.remote.dto.CompleteSessionRequest
import com.neilb.nonocraft.data.remote.dto.FailSessionRequest
import com.neilb.nonocraft.data.remote.dto.HintRequest
import com.neilb.nonocraft.data.remote.dto.ReviveRequest
import com.neilb.nonocraft.data.remote.dto.StartSessionRequest
import com.neilb.nonocraft.data.remote.dto.WalletDto
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.service.EconomyApiService
import com.neilb.nonocraft.domain.model.FailResult
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.HintResult
import com.neilb.nonocraft.domain.model.PlaySession
import com.neilb.nonocraft.domain.model.SessionResult
import com.neilb.nonocraft.domain.model.Wallet
import com.neilb.nonocraft.domain.repository.EconomyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class EconomyRepositoryImpl(
    private val api: EconomyApiService,
    private val time: TimeProvider,
) : EconomyRepository {

    private val _wallet = MutableStateFlow<Wallet?>(null)
    override val wallet: StateFlow<Wallet?> = _wallet.asStateFlow()

    private fun publish(dto: WalletDto?): Wallet? = dto?.toDomain(time.nowMillis())?.also { _wallet.value = it }

    private inline fun <T, R> Resource<T>.mapData(transform: (T) -> R): Resource<R> = when (this) {
        is Resource.Success -> Resource.Success(transform(data!!))
        is Resource.Error -> Resource.Error(error)
        is Resource.Loading -> Resource.Loading()
    }

    override suspend fun refreshWallet(): Resource<Wallet> =
        safeApiCall { api.getWallet(time.localDate()) }.mapData { publish(it)!! }

    override suspend fun startSession(puzzleId: String, mode: GameMode): Resource<PlaySession> =
        safeApiCall { api.startSession(puzzleId, StartSessionRequest(mode.apiName, time.localDate())) }
            .mapData { dto -> publish(dto.wallet); dto.toDomain() }

    override suspend fun complete(sessionId: String, timeSeconds: Long, mistakes: Int): Resource<SessionResult> =
        safeApiCall { api.complete(sessionId, CompleteSessionRequest(timeSeconds, mistakes)) }.mapData { it.toDomain() }

    override suspend fun fail(sessionId: String, timeSeconds: Long, mistakes: Int): Resource<FailResult> =
        safeApiCall { api.fail(sessionId, FailSessionRequest(timeSeconds, mistakes)) }
            .mapData { dto -> publish(dto.wallet); dto.toDomain(time.nowMillis()) }

    override suspend fun abandon(sessionId: String): Resource<Unit> = safeApiCall { api.abandon(sessionId) }

    override suspend fun revive(sessionId: String, adRef: String?): Resource<PlaySession> =
        safeApiCall { api.revive(sessionId, ReviveRequest(adRef)) }.mapData { it.toDomain() }

    override suspend fun claimAd(ref: String, kind: AdRewardKind): Resource<AdReward?> =
        when (val result = safeApiCall { api.claimAd(AdClaimRequest(ref, kind.apiName)) }) {
            is Resource.Success -> {
                val dto = result.data!!
                val wallet = publish(dto.wallet)
                when (dto.status) {
                    "granted" -> Resource.Success(AdReward(kind, ref, AdRewardStatus.GRANTED, wallet))
                    "at_cap" -> Resource.Success(AdReward(kind, ref, AdRewardStatus.AT_CAP, wallet))
                    "daily_cap" -> Resource.Error(ErrorCode.AD_DAILY_CAP)
                    else -> Resource.Success(null)
                }
            }
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun hint(sessionId: String, board: List<List<Int>>): Resource<HintResult> =
        safeApiCall { api.hint(sessionId, HintRequest(board.toHintBoard())) }.mapData { dto ->
            dto.toDomain().also { h ->
                if (!h.unlimited) _wallet.update { it?.copy(hints = h.hintsLeft) }
            }
        }

    override fun clear() {
        _wallet.value = null
    }
}
