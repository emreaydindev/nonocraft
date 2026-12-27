package com.neilb.nonocraft.domain.model

import com.neilb.nonocraft.common.AppError

/** The AI features with their own daily quota (DECISIONS.md §5). */
enum class AiFeature(val key: String) {
    Generate("generate"),
    Photo("photo"),
    Colorize("colorize"),
    Hint("hint"),
}

data class AiFeatureQuota(val used: Int, val limit: Int, val remaining: Int) {
    /** The plan doesn't include it (colorize for free players). */
    val isProOnly: Boolean get() = limit <= 0
}

data class AiQuota(
    /** False when the server's AI kill switch is on: hide every AI entry point. */
    val enabled: Boolean,
    val isPro: Boolean,
    val features: Map<AiFeature, AiFeatureQuota>,
    /** Epoch ms of the next reset (00:00 UTC), when known. */
    val resetsAtMillis: Long?,
    /** Rewarded ads that can each add one drawing now; 0 while the player still has drawings. */
    val adDrawingsLeft: Int = 0,
) {
    operator fun get(feature: AiFeature): AiFeatureQuota = features[feature] ?: AiFeatureQuota(0, 0, 0)
}

/** A board an AI feature made: square, cells are 0 or a 1-based index into [palette]. */
data class AiBoard(
    val title: String?,
    val palette: List<String>,
    val cells: List<List<Int>>,
    /** Generate only: a built-in template stood in for the model. */
    val isFallback: Boolean = false,
)

data class CellChange(val row: Int, val col: Int, val from: Int, val to: Int)

/** The cells to change so line logic alone solves the drawing; empty when it already does. */
data class AiHint(val alreadySolvable: Boolean, val changes: List<CellChange>)

/** Progress of a streamed generation. */
sealed interface AiGenerateProgress {
    /** A model attempt started (1-based). */
    data class Attempt(val attempt: Int, val maxAttempts: Int?) : AiGenerateProgress
    /** The last answer was thrown away ([reason] e.g. `unsolvable_grid`); another attempt follows. */
    data class Retry(val attempt: Int, val reason: String?) : AiGenerateProgress
    data object Validating : AiGenerateProgress
    data class Done(val board: AiBoard) : AiGenerateProgress
    data class Failed(val error: AppError) : AiGenerateProgress
}
