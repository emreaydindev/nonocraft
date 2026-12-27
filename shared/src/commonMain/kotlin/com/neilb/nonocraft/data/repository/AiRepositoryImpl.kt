package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.mapData
import com.neilb.nonocraft.data.remote.dto.AiBoardDto
import com.neilb.nonocraft.data.remote.dto.AiColorizeRequest
import com.neilb.nonocraft.data.remote.dto.AiGenerateRequest
import com.neilb.nonocraft.data.remote.dto.AiHintRequest
import com.neilb.nonocraft.data.remote.dto.AiPhotoRequest
import com.neilb.nonocraft.data.remote.dto.AiQuotaDto
import com.neilb.nonocraft.data.remote.dto.AiStreamAttemptDto
import com.neilb.nonocraft.data.remote.dto.AiStreamErrorDto
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.safeApiCallRaw
import com.neilb.nonocraft.data.remote.service.AiApiService
import com.neilb.nonocraft.domain.model.AiBoard
import com.neilb.nonocraft.domain.model.AiFeature
import com.neilb.nonocraft.domain.model.AiFeatureQuota
import com.neilb.nonocraft.domain.model.AiGenerateProgress
import com.neilb.nonocraft.domain.model.AiHint
import com.neilb.nonocraft.domain.model.AiQuota
import com.neilb.nonocraft.domain.model.CellChange
import com.neilb.nonocraft.domain.repository.AiRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import kotlin.time.Instant

class AiRepositoryImpl(
    private val api: AiApiService,
    private val json: Json,
) : AiRepository {

    override suspend fun quota(): Resource<AiQuota> = safeApiCall { api.quota() }.mapData { it.toDomain() }

    override fun generate(prompt: String, size: Int, colors: Int): Flow<AiGenerateProgress> = channelFlow {
        var finished = false
        val result = safeApiCallRaw {
            api.generateStream(AiGenerateRequest(prompt.trim(), size, colors)) { e ->
                when (e.event) {
                    "attempt" -> decode<AiStreamAttemptDto>(e.data)?.let { send(AiGenerateProgress.Attempt(it.attempt, it.maxAttempts)) }
                    "retry" -> decode<AiStreamAttemptDto>(e.data)?.let { send(AiGenerateProgress.Retry(it.attempt, it.reason)) }
                    "validating" -> send(AiGenerateProgress.Validating)
                    "done" -> {
                        finished = true
                        val board = decode<AiBoardDto>(e.data)?.toDomain()
                        send(board?.let { AiGenerateProgress.Done(it) } ?: AiGenerateProgress.Failed(AppError(ErrorCode.AI_FAILED)))
                    }
                    "error" -> {
                        finished = true
                        val err = decode<AiStreamErrorDto>(e.data)
                        val code = ErrorCode.fromBackendCode(err?.code) ?: err?.status?.let(ErrorCode::fromHttpStatus) ?: ErrorCode.SERVER
                        send(AiGenerateProgress.Failed(AppError(code, httpStatus = err?.status, detail = err?.error)))
                    }
                }
            }
        }
        when {
            result is Resource.Error -> send(AiGenerateProgress.Failed(result.error))
            !finished -> send(AiGenerateProgress.Failed(AppError(ErrorCode.NETWORK)))
        }
    }.flowOn(Dispatchers.Default) // reading and decoding the stream stays off the main thread

    override suspend fun photo(pixelsBase64: String, width: Int, height: Int, size: Int, colors: Int): Resource<AiBoard> =
        safeApiCall { api.photo(AiPhotoRequest(pixelsBase64, width, height, size, colors)) }.mapData { it.toDomain() }

    override suspend fun colorize(cells: List<List<Int>>, colors: Int, title: String?): Resource<AiBoard> =
        safeApiCall { api.colorize(AiColorizeRequest(cells, colors, title)) }.mapData { it.toDomain() }

    override suspend fun hint(cells: List<List<Int>>): Resource<AiHint> =
        safeApiCall { api.hint(AiHintRequest(cells)) }.mapData { dto ->
            AiHint(dto.alreadySolvable, dto.changes.map { CellChange(it.row, it.col, it.from, it.to) })
        }

    private inline fun <reified T> decode(data: String): T? = runCatching { json.decodeFromString<T>(data) }.getOrNull()
}

internal fun AiBoardDto.toDomain() = AiBoard(
    title = title,
    palette = grid.palette.ifEmpty { listOf("#FFFFFF", "#000000") },
    cells = grid.cells,
    isFallback = fallback,
)

internal fun AiQuotaDto.toDomain() = AiQuota(
    enabled = enabled,
    isPro = isPremium,
    features = AiFeature.entries.associateWith { f ->
        features[f.key]?.let { AiFeatureQuota(it.used, it.limit, it.remaining) } ?: AiFeatureQuota(0, 0, 0)
    },
    resetsAtMillis = resetsAt?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() },
    adDrawingsLeft = adDrawingsLeft,
)
