package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AiBoard
import com.neilb.nonocraft.domain.model.AiGenerateProgress
import com.neilb.nonocraft.domain.model.AiHint
import com.neilb.nonocraft.domain.model.AiQuota
import kotlinx.coroutines.flow.Flow

/** The AI endpoints (DECISIONS.md §5). Quotas are counted by the server, only on success. */
interface AiRepository {
    suspend fun quota(): Resource<AiQuota>

    /** Streams progress and ends with [AiGenerateProgress.Done] or [AiGenerateProgress.Failed]. */
    fun generate(prompt: String, size: Int, colors: Int): Flow<AiGenerateProgress>

    /** [pixelsBase64]: RGB, 3 bytes per pixel, row-major, already cropped to a square. */
    suspend fun photo(pixelsBase64: String, width: Int, height: Int, size: Int, colors: Int): Resource<AiBoard>

    suspend fun colorize(cells: List<List<Int>>, colors: Int, title: String?): Resource<AiBoard>

    suspend fun hint(cells: List<List<Int>>): Resource<AiHint>
}
