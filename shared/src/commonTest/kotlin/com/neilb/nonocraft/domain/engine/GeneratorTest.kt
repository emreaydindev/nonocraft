package com.neilb.nonocraft.domain.engine

import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class GeneratorTest {
    private fun encode(grid: List<List<Int>>) = grid.joinToString("/") { it.joinToString("") }

    @Test fun everyFamilyMakesALineSolvableNonEmptyBoardAtEverySize() {
        for (family in ShapeFamily.entries) for (size in listOf(5, 6, 8, 10, 12, 15, 20, 25, 30)) for (s in 0 until 3) {
            val grid = Generator.generateShape(size, Generator.seedFrom("$family:$size:$s"), family).grid
            assertEquals(size, grid.size)
            assertTrue(grid.all { it.size == size })
            val fill = grid.sumOf { it.sum() }.toDouble() / (size * size)
            assertTrue(fill in 0.25..0.75, "$family $size fill $fill")
            assertTrue(LineSolver.isLineSolvable(grid), "$family $size not line-solvable")
            assertTrue(grid.all { row -> row.any { it > 0 } } && grid.indices.all { c -> grid.any { it[c] > 0 } }, "$family $size has an empty line")
        }
    }

    @Test fun smallBoardsAreNeverEmpty() {
        for (seed in 0L until 200L) assertTrue(Generator.generate(5, seed).flatten().sum() >= 7)
    }

    @Test fun theSeedPicksTheFamilyAndTheBoard() {
        val seen = (0 until 40).map { Generator.generateShape(10, it).family }.toSet()
        assertEquals(ShapeFamily.entries.toSet(), seen)
        assertEquals(Generator.generateShape(15, 7), Generator.generateShape(15, 7))
        assertNotEquals(Generator.generateShape(15, 7).grid, Generator.generateShape(15, 8).grid)
    }

    @Test fun sinePolynomialMatchesSin() {
        var x = -20.0
        while (x <= 20) {
            assertTrue(abs(Generator.sine(x) - sin(x)) < 1e-6, "x=$x")
            x += 0.37
        }
    }

    /** Same strings as the backend's `test/procedural.test.ts`: both generators must stay identical. */
    @Test fun fixturesSharedWithTheBackend() {
        assertEquals(1229263154, Generator.seedFrom("fixture"))
        val rand = Generator.Mulberry32(Generator.seedFrom("fixture"))
        assertEquals(listOf(467781577L, 957641870L, 391208508L), List(3) { (rand.next() * 1e9).roundToLong() })
        val expected = mapOf(
            ShapeFamily.NOISE to "1111110000/1111100000/1111100000/1111100111/1111011111/1111111111/0111110001/0111110000/0111110000/1111111000",
            ShapeFamily.SYMMETRY to "0100000010/0110000110/0111111110/1111111111/1010110101/1010110101/1111111111/0111111110/0110000110/0100000010",
            ShapeFamily.WAVES to "1000001111/1100011111/1111111111/1110111111/1100011111/1000001111/0000000110/0000000110/1000001111/1100011111",
            ShapeFamily.GEOMETRY to "0000001000/0000001000/0000001000/0011000000/0111111110/0111111110/0111111110/1111111111/1111111111/1111111111",
        )
        for ((family, board) in expected) {
            val seed = Generator.seedFrom("fixture:${family.name.lowercase()}")
            assertEquals(board, encode(Generator.generateShape(10, seed, family).grid), family.name)
        }
        val daily = Generator.generateShape(15, Generator.seedFrom("2026-11-27:medium"))
        assertEquals(ShapeFamily.WAVES, daily.family)
        assertEquals(
            "110001100011000/111111111111111/111011110111101/110001100011000/100000000000000/110001100011000/111011110111101/111011110111101/111011110111101/100001100011000/100000000000000/110001100011000/111011110111101/110011110111101/100001000011000",
            encode(daily.grid),
        )
    }
}
