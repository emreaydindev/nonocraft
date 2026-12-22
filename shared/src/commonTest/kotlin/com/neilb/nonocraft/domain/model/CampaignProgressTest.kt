package com.neilb.nonocraft.domain.model

import com.neilb.nonocraft.data.mapper.toCampaignProgress
import com.neilb.nonocraft.data.remote.dto.ChapterDto
import com.neilb.nonocraft.data.remote.dto.CompletedLevelDto
import com.neilb.nonocraft.data.remote.dto.LevelProgressDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CampaignProgressTest {
    private fun solved(vararg levels: Pair<Int, Int>) = levels.map { CompletedLevel(it.first, it.second) }

    @Test
    fun derivedChaptersFollowTheServerRule() {
        val done = solved(*(1..15).map { it to 3 }.toTypedArray(), 16 to 2)
        val chapters = CampaignProgress.deriveChapters(150, done, setOf(1))
        assertEquals(10, chapters.size)
        assertEquals(1..15, chapters[0].levels)
        assertTrue(chapters[0].isCompleted)
        assertTrue(chapters[0].isBonusClaimed)
        assertEquals(45, chapters[0].stars)
        assertTrue(chapters[1].isUnlocked)
        assertEquals(1, chapters[1].completedCount)
        assertFalse(chapters[2].isUnlocked)
    }

    @Test
    fun nodesShowSolvedCurrentAndLocked() {
        val p = CampaignProgress(totalLevels = 30, currentLevel = 3, currentSize = 5, completed = solved(1 to 3, 2 to 1))
        val nodes = p.nodes(p.chapter(1)!!)
        assertEquals(15, nodes.size)
        assertEquals(LevelNode(1, LevelNodeState.SOLVED, 3), nodes[0])
        assertEquals(LevelNodeState.CURRENT, nodes[2].state)
        assertEquals(LevelNodeState.LOCKED, nodes[3].state)
        assertEquals(1, p.currentChapter)
        assertFalse(p.chapter(2)!!.isUnlocked)
    }

    @Test
    fun serverChaptersWinOverDerivedOnes() {
        val dto = LevelProgressDto(
            completed = listOf(CompletedLevelDto(level = 1, bestRating = 2)),
            totalLevels = 15,
            currentLevel = 2,
            chapters = listOf(ChapterDto(chapter = 1, firstLevel = 1, lastLevel = 15, completedCount = 1, stars = 2, maxStars = 45, unlocked = true, bonusClaimed = false)),
        )
        val p = dto.toCampaignProgress()
        assertEquals(1, p.chapters.size)
        assertEquals(2, p.chapters[0].stars)
        assertEquals(2, p.bestRating(1))
    }

    @Test
    fun aGuestStartsOnChapterOne() {
        val p = CampaignProgress.fresh()
        assertEquals(1, p.currentLevel)
        assertEquals(1, p.currentChapter)
        assertEquals(100, p.chapters.size)
        assertTrue(p.chapters[0].isUnlocked)
        assertFalse(p.chapters[1].isUnlocked)
    }

    @Test
    fun theLastChapterIsCurrentOnceEverythingIsSolved() {
        val p = CampaignProgress(totalLevels = 30, currentLevel = null, currentSize = null, completed = solved(*(1..30).map { it to 1 }.toTypedArray()))
        assertEquals(2, p.currentChapter)
        assertTrue(p.isFinished)
    }
}
