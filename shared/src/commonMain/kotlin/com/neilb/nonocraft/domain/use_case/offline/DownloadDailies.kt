package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.DailyRepository
import com.neilb.nonocraft.domain.repository.OfflineRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Keeps the dailies of these dates for offline play (D§6, Pro), a few at a time. Returns how many were
 * saved; the first problem stops it, with everything saved until then kept.
 */
class DownloadDailies(
    private val offline: OfflineRepository,
    private val dailies: DailyRepository,
    private val allowance: OfflineAllowance,
) {
    suspend operator fun invoke(dates: List<String>): Resource<Int> = coroutineScope {
        if (!allowance.isPro) return@coroutineScope Resource.Error(ErrorCode.PREMIUM_REQUIRED)
        var saved = 0
        for (batch in dates.filter { offline.getDaily(it)?.isAuto != false }.chunked(PARALLEL)) {
            if (offline.downloads.value.count { !it.isAuto } + batch.size > allowance.limit) return@coroutineScope Resource.Error(ErrorCode.DOWNLOAD_LIMIT)
            val answers = batch.map { date -> async { dailies.getByDate(date) } }.awaitAll()
            answers.forEach { answer -> answer.data?.let { offline.saveManual(it); saved++ } }
            answers.firstNotNullOfOrNull { (it as? Resource.Error)?.error }?.let { return@coroutineScope Resource.Error(it) }
        }
        Resource.Success(saved)
    }

    private companion object {
        const val PARALLEL = 5
    }
}
