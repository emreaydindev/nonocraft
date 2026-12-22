package com.neilb.nonocraft.presentation.mapper

import com.neilb.nonocraft.data.mapper.inkColours
import com.neilb.nonocraft.data.mapper.toPuzzle
import com.neilb.nonocraft.data.remote.dto.PuzzleDto
import com.neilb.nonocraft.domain.model.ThemePalettes
import com.neilb.nonocraft.presentation.model.Difficulty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PuzzleUiMapperTest {

    @Test
    fun parsesApiTimestamps() {
        val expected = 1_794_909_600_000L // 2026-11-17T10:00:00Z
        assertEquals(expected, "2026-11-17T10:00:00.000Z".toEpochMillisOrNull())
        assertEquals(expected, "2026-11-17T10:00:00Z".toEpochMillisOrNull())
        assertEquals(expected, "2026-11-17 10:00:00".toEpochMillisOrNull())
        assertEquals(expected, "2026-11-17T13:00:00+03:00".toEpochMillisOrNull())
        assertNull("yesterday".toEpochMillisOrNull())
    }

    @Test
    fun coloursStartWithTheFirstInkNotTheBackground() {
        val red = listOf(listOf(1, 0), listOf(1, 1))
        assertEquals(listOf("#E24B4A"), inkColours(listOf("#FFFFFF", "#E24B4A"), red))
        val three = listOf(listOf(1, 2), listOf(3, 0))
        assertEquals(listOf("#E24B4A", "#22C55E", "#111827"), inkColours(listOf("#FFFFFF", "#E24B4A", "#22C55E", "#111827"), three))
        // Unused colours get no button; old puzzles without a background keep their colours.
        assertEquals(listOf("#E24B4A"), inkColours(listOf("#FFFFFF", "#E24B4A", "#22C55E"), red))
        assertEquals(listOf("#E24B4A"), inkColours(listOf("#E24B4A"), red))
        // One-colour black boards are white on dark, and applying the rule twice changes nothing.
        assertEquals(listOf("#FFFFFF"), inkColours(listOf("#FFFFFF", "#000000"), red))
        for (palette in listOf(listOf("#FFFFFF", "#000000"), listOf("#FFFFFF", "#E24B4A", "#22C55E")))
            inkColours(palette, red).let { assertEquals(it, inkColours(it, red)) }
        assertEquals(emptyList(), inkColours(emptyList(), red))
    }

    @Test
    fun aCardDrawsEveryColour() {
        val item = PuzzleDto(id = "p", title = "t", size = 2, paletteHex = listOf("#FFFFFF", "#E24B4A", "#22C55E"), grid = listOf(listOf(1, 2), listOf(0, 1))).toPuzzle().toPostItem()
        assertEquals(0xFFE24B4A, item.accentColor)
        assertEquals(listOf(0xFFE24B4A, 0xFF22C55E, null), listOf(1, 2, 0).map { item.inkOf(it, item.shownInks(ThemePalettes.dark)) })
    }

    @Test
    fun parsesDifficulty() {
        assertEquals(Difficulty.EASY, Difficulty.fromApi("easy"))
        assertEquals(Difficulty.HARD, Difficulty.fromApi("HARD"))
        assertNull(Difficulty.fromApi("Orta"))
        assertNull(Difficulty.fromApi(null))
    }
}
