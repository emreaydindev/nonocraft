package com.neilb.nonocraft.domain.use_case.social

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.domain.model.ReportTarget
import com.neilb.nonocraft.domain.repository.SocialRepository

/**
 * Reports a puzzle, comment or user to the admin queue (DECISIONS.md §12). Reporting the same thing
 * twice counts as done: the first report is already in the queue.
 */
class ReportContent(private val repository: SocialRepository) {
    suspend operator fun invoke(target: ReportTarget, targetId: String, reason: ReportReason): Resource<Unit> {
        val result = repository.report(target, targetId, reason)
        if (result is Resource.Error && result.error.code == ErrorCode.CONFLICT) return Resource.Success(Unit)
        return result
    }
}
