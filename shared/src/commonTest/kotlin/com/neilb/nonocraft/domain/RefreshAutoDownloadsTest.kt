package com.neilb.nonocraft.domain

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.FakeOfflineRepository
import com.neilb.nonocraft.data.FixedProMonetization
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.model.DownloadedPuzzle
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.platform.NetworkMonitor
import com.neilb.nonocraft.domain.repository.DailyRepository
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import com.neilb.nonocraft.domain.use_case.offline.OfflineAllowance
import com.neilb.nonocraft.domain.use_case.offline.RefreshAutoDownloads
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RefreshAutoDownloadsTest {
    private val known = MutableStateFlow(false)
    private val monetization = object : MonetizationRepository by FixedProMonetization(pro = false) {
        override val isProKnown = known
    }
    private val network = object : NetworkMonitor {
        override val isOnline = MutableStateFlow(true)
        override val isUnmetered = MutableStateFlow(true)
    }
    private val dailies = object : DailyRepository {
        override suspend fun getToday(): Resource<Puzzle> = Resource.Error(ErrorCode.NETWORK)
        override suspend fun getByDate(date: String): Resource<Puzzle> = error("unused")
        override suspend fun getDays(from: String, to: String): Resource<List<DailyDay>> = error("unused")
        override suspend fun getFirstDate(): Resource<String?> = error("unused")
        override suspend fun getRecentDays(count: Int): Resource<List<DailyDay>> = error("unused")
    }

    @Test
    fun savedLevelsStayUntilItIsKnownThatProEnded() = runTest {
        val offline = FakeOfflineRepository()
        val level = Puzzle(
            id = "level-001", title = "", description = null, userId = "system", username = null, size = 1, paletteHex = emptyList(),
            grid = listOf(listOf(1)), type = "level", difficulty = null, isPublic = true, likeCount = 0, commentCount = 0, playCount = 0,
            isLiked = false, isCompleted = false, createdAt = null, dailyDate = null,
        )
        offline.downloads.value = listOf(DownloadedPuzzle(level, true, 0L))
        val refresh = RefreshAutoDownloads(
            offline, network, OfflineAllowance(monetization), TokenManager(MapSettings()).apply { accessToken = "t" }, dailies, TimeProvider { 0L },
        )
        refresh()
        assertEquals(1, offline.downloads.value.size, "a launch, before the store answered")
        known.value = true
        refresh()
        assertEquals(0, offline.downloads.value.size)
    }
}
