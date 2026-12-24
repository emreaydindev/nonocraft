package com.neilb.nonocraft.presentation.intro

import com.neilb.nonocraft.presentation.screens.intro.SplashPictures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SplashPicturesTest {
    private fun filled(millis: Long) = (0 until 25).count { SplashPictures.fill(it / 5, it % 5, millis) == 1f }
    private fun partial(millis: Long) = (0 until 25).count { SplashPictures.fill(it / 5, it % 5, millis).let { f -> f > 0f && f < 1f } }

    @Test
    fun aFastStartStillShowsEveryPictureOnce() {
        val leavesAt = (0L..10_000L).first { SplashPictures.canLeave(it) }
        assertTrue(leavesAt in 2_000..3_000)
    }

    @Test
    fun theAppOpensOnlyOnACompletePicture() {
        for (millis in 0L..12_000L) if (SplashPictures.canLeave(millis)) {
            assertTrue(filled(millis) >= 9 && partial(millis) == 0, "leaves mid-drawing at $millis")
        }
    }

    @Test
    fun aHitchPausesTheDrawingAndNeverSkipsTheMomentToLeave() {
        assertEquals(150, SplashPictures.advance(100, 2_000))
        for (frame in listOf(8L, 16L, 33L, 700L)) {
            var millis = 0L
            var frames = 0
            while (!SplashPictures.canLeave(millis)) {
                millis = SplashPictures.advance(millis, frame)
                assertTrue(++frames < 1_000)
            }
            assertTrue(millis < 3_000, "frames of $frame ms leave at $millis")
        }
    }
}
