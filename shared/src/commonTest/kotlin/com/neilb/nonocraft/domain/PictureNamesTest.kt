package com.neilb.nonocraft.domain

import com.neilb.nonocraft.domain.model.PictureNames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PictureNamesTest {
    @Test
    fun aGuessCountsInEitherLanguageWithSmallSlips() {
        for (guess in listOf("tree", " A Tree ", "Trees", "ağaç", "agac", "bir ağaç", "AĞAÇ")) assertTrue(PictureNames.matches(guess, "Tree"), guess)
        assertTrue(PictureNames.matches("star", "Yıldız"), "older dailies are named in Turkish")
        assertTrue(PictureNames.matches("YILDIZ", "Star"))
        assertTrue(PictureNames.matches("pengiun", "Penguin"))
        assertTrue(PictureNames.matches("boat", "Sailboat"))
        assertTrue(PictureNames.matches("ladybird", "Ladybug"))
        assertTrue(PictureNames.matches("dinosour", "Dinosaur"))
        assertTrue(PictureNames.matches("zebra", "Zebra"), "a name that isn't in the list")
    }

    @Test
    fun anotherPictureIsNotATypo() {
        for ((guess, name) in listOf("dog" to "Cat", "pear" to "Bear", "" to "Cat", "  " to "Cat", "a" to "Cat", "mouse" to "Tree", "clock" to "Camel", "lion" to "Dragon")) {
            assertFalse(PictureNames.matches(guess, name), "$guess / $name")
        }
    }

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
        assertEquals("Tree", PictureNames.secretName("Tree"))
    }
}
