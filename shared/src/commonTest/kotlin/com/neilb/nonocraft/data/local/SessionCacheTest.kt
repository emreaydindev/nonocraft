package com.neilb.nonocraft.data.local

import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.CompletedLevel
import com.neilb.nonocraft.domain.model.LibraryCounts
import com.neilb.nonocraft.domain.model.Playlist
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionCacheTest {
    @Test
    fun theLastKnownDataSurvivesARestartAndASignOutClearsIt() {
        val settings = MapSettings()
        val progress = CampaignProgress(1_500, currentLevel = 3, currentSize = 5, completed = listOf(CompletedLevel(1, 3), CompletedLevel(2, 2)))
        val playlists = listOf(Playlist("p1", "Cats", "", 4))
        SessionCache(settings).apply {
            campaign = progress
            this.playlists = playlists
            libraryCounts = LibraryCounts(1, 2, 3, 4)
        }
        val again = SessionCache(settings)
        assertEquals(progress, again.campaign)
        assertEquals(3, again.campaign?.bestRating(1))
        assertEquals(playlists, again.playlists)
        assertEquals(4, again.libraryCounts?.dailies)
        again.clear()
        assertNull(SessionCache(settings).campaign)
        assertNull(SessionCache(settings).playlists)
        assertNull(SessionCache(settings).libraryCounts)
    }
}
