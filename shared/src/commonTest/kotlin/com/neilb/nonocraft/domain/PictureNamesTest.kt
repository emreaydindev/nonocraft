package com.neilb.nonocraft.domain

import com.neilb.nonocraft.domain.model.PictureNames
import kotlin.test.Test
import kotlin.test.assertEquals

class PictureNamesTest {
    @Test
    fun namesReadNaturallyInBothLanguages() {
        assertEquals("a tree", PictureNames.phrase("Tree", "en"))
        assertEquals("an owl", PictureNames.phrase("Owl", "en"))
        assertEquals("an hourglass", PictureNames.phrase("Hourglass", "en"))
        assertEquals("a unicorn", PictureNames.phrase("Unicorn", "en"))
        assertEquals("a pair of scissors", PictureNames.phrase("Scissors", "en"))
        assertEquals("ağaç", PictureNames.phrase("Tree", "tr"))
        assertEquals("a star", PictureNames.phrase("Yıldız", "en"))
        assertEquals("Ice Cream", PictureNames.label("Ice Cream", "en"))
        assertEquals("Çilek", PictureNames.label("Strawberry", "tr"))
    }

    @Test
    fun numbersAndDatesNameNothing() {
        assertEquals(null, PictureNames.secretName("Level 12"))
        assertEquals(null, PictureNames.secretName("Daily 2026-12-22"))
        assertEquals(null, PictureNames.secretName(" "))
        assertEquals("Tree", PictureNames.secretName("Tree")?.text)
    }

    @Test
    fun handMadeNamesBringTheirOwnTurkish() {
        val dawn = PictureNames.secretName("Rooster at Dawn", "Şafakta Horoz")!!
        assertEquals("Şafakta Horoz", dawn.label("tr"))
        assertEquals("Rooster at Dawn", dawn.label("en"))
        assertEquals(null, dawn.phrase("en"), "a title stands alone, without \"It's a\"")
        assertEquals("a tree", PictureNames.secretName("Tree")!!.phrase("en"))
    }
}
