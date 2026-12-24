package com.neilb.nonocraft.domain.use_case.ai

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AiBoard
import com.neilb.nonocraft.domain.repository.AiRepository

/**
 * A solvable board from a photo (D§5: free 1/day, Pro 10/day). The platform decodes, crops to a
 * square and downsamples the photo ([sampleSide]); only RGB pixels go to the server.
 */
class PhotoToPuzzle(private val ai: AiRepository) {
    suspend operator fun invoke(pixelsBase64: String, side: Int, size: Int, colors: Int): Resource<AiBoard> {
        if (side < size || side > MAX_SIDE || pixelsBase64.isEmpty()) return Resource.Error(ErrorCode.VALIDATION)
        return ai.photo(pixelsBase64, side, side, size, colors)
    }

    companion object {
        const val MAX_SIDE = 256

        /** Pixels per side to send. The server needs a clear picture to tell the subject from its background, whatever the board size. */
        fun sampleSide(size: Int): Int = SAMPLE_SIDE.coerceAtLeast(size)

        private const val SAMPLE_SIDE = 192
    }
}
