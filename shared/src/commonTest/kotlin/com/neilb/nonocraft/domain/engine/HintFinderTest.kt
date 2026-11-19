package com.neilb.nonocraft.domain.engine

import com.neilb.nonocraft.domain.model.EconomyRules
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.Wallet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class HintFinderTest {
    private val solution = listOf(
        listOf(1, 1, 1, 1, 1),
        listOf(0, 1, 0, 0, 0),
        listOf(0, 0, 1, 0, 0),
        listOf(0, 0, 0, 1, 0),
        listOf(0, 0, 0, 0, 1),
    )
    private val empty = List(5) { List(5) { 0 } }

    @Test
    fun firstHintIsTheFullRow() {
        val h = HintFinder.next(solution, empty)!!
        assertEquals(0, h.row)
        assertEquals(1, h.value)
    }

    @Test
    fun wrongMarksDoNotMisleadIt() {
        // Row 0 crossed (wrong): the hint is still a correct cell.
        val board = empty.mapIndexed { r, row -> if (r == 0) row.map { -1 } else row }
        val h = HintFinder.next(solution, board)!!
        assertEquals(solution[h.row][h.col], h.value)
        val known = solution.mapIndexed { r, row -> if (r == 0) row else List(5) { 0 } }
        assertNotEquals(0, HintFinder.next(solution, known)!!.row)
    }

    @Test
    fun nothingToHintWhenEveryFilledCellIsRight() {
        assertNull(HintFinder.next(solution, solution))
    }

    @Test
    fun ratingAndHearts() {
        assertEquals(3, EconomyRules.rating(GameMode.CLASSIC, 0, 0))
        assertEquals(2, EconomyRules.rating(GameMode.CLASSIC, 0, 1))
        assertEquals(2, EconomyRules.rating(GameMode.COLORED, 1, 0))
        assertEquals(1, EconomyRules.rating(GameMode.CLASSIC, 2, 0))
        assertEquals(3, EconomyRules.rating(GameMode.HARDCORE, 0, 0))
        assertEquals(3, EconomyRules.heartsFor(GameMode.CLASSIC, false))
        assertEquals(5, EconomyRules.heartsFor(GameMode.CLASSIC, true))
        assertEquals(0, EconomyRules.heartsFor(GameMode.HARDCORE, true))
        assertEquals(true, EconomyRules.isOutOfHearts(GameMode.HARDCORE, 0, 1))
        assertEquals(false, EconomyRules.isOutOfHearts(GameMode.CLASSIC, 3, 2))
        assertEquals(true, EconomyRules.isOutOfHearts(GameMode.CLASSIC, 3, 3))
    }

    @Test
    fun walletSettlesLikeTheServer() {
        val w = Wallet(crystals = 3, nextCrystalAtMillis = 1_000L, hints = 0)
        assertEquals(3, w.settled(999).crystals)
        assertEquals(4, w.settled(1_000).crystals)
        assertEquals(5, w.settled(1_000 + 1_800_000).crystals)
        assertNull(w.settled(1_000 + 1_800_000).nextCrystalAtMillis)
        assertEquals(1L, w.secondsUntilNextCrystal(0))
        assertNull(Wallet(crystals = 0, unlimitedCrystals = true, hints = 0).secondsUntilNextCrystal(0))
    }
}
