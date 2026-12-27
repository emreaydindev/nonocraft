package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /ai/quota` (D§5). */
@Serializable
data class AiQuotaDto(
    val enabled: Boolean = true,
    val isPremium: Boolean = false,
    val resetsAt: String? = null,
    val features: Map<String, AiFeatureQuotaDto> = emptyMap(),
    val adDrawingsLeft: Int = 0,
)

@Serializable
data class AiFeatureQuotaDto(val used: Int = 0, val limit: Int = 0, val remaining: Int = 0)

@Serializable
data class AiGenerateRequest(val description: String, val size: Int, val colors: Int)

@Serializable
data class AiPhotoRequest(val pixels: String, val width: Int, val height: Int, val size: Int, val colors: Int)

@Serializable
data class AiColorizeRequest(val grid: List<List<Int>>, val colors: Int, val title: String? = null)

@Serializable
data class AiHintRequest(val grid: List<List<Int>>)

@Serializable
data class AiGridDto(
    val width: Int? = null,
    val height: Int? = null,
    val palette: List<String> = emptyList(),
    val cells: List<List<Int>> = emptyList(),
)

/** Generate (also the stream's `done` event), photo and colorize answers. */
@Serializable
data class AiBoardDto(
    val title: String? = null,
    val grid: AiGridDto,
    val solvable: Boolean = false,
    /** Generate only: the providers failed and a built-in template was used (not counted). */
    val fallback: Boolean = false,
)

@Serializable
data class AiCellChangeDto(val row: Int, val col: Int, val from: Int, val to: Int)

@Serializable
data class AiHintDto(
    val alreadySolvable: Boolean = false,
    val changes: List<AiCellChangeDto> = emptyList(),
    val solvable: Boolean = false,
)

/** Stream `attempt` / `retry` events. */
@Serializable
data class AiStreamAttemptDto(val attempt: Int = 0, val maxAttempts: Int? = null, val reason: String? = null)

/** Stream `error` event: same `code` as an HTTP error body. */
@Serializable
data class AiStreamErrorDto(val code: String? = null, val error: String? = null, val status: Int? = null)
