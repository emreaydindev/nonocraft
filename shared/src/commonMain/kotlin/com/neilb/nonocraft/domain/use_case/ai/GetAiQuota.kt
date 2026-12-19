package com.neilb.nonocraft.domain.use_case.ai

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AiQuota
import com.neilb.nonocraft.domain.repository.AiRepository

/** Today's AI quotas and the kill switch (D§5). */
class GetAiQuota(private val ai: AiRepository) {
    suspend operator fun invoke(): Resource<AiQuota> = ai.quota()
}
