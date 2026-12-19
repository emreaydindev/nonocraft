package com.neilb.nonocraft.domain.use_case.ai

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.model.AiGenerateProgress
import com.neilb.nonocraft.domain.repository.AiRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** A board from a text prompt (D§5: free 3/day, Pro 50/day), streamed with progress. */
class GenerateAiPuzzle(private val ai: AiRepository) {
    operator fun invoke(prompt: String, size: Int, colors: Int): Flow<AiGenerateProgress> {
        val text = prompt.trim()
        if (text.length !in PROMPT_MIN..PROMPT_MAX) return flowOf(AiGenerateProgress.Failed(AppError(ErrorCode.VALIDATION)))
        return ai.generate(text, size, colors)
    }

    companion object {
        const val PROMPT_MIN = 2
        const val PROMPT_MAX = 120
    }
}
