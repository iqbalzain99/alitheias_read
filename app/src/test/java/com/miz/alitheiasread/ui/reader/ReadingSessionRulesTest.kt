package com.miz.alitheiasread.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingSessionRulesTest {

    @Test
    fun backwardsReadingCountsZero() {
        assertEquals(0, pagesTurned(10, 4))
    }

    @Test
    fun stayingOnTheSamePageCountsZero() {
        assertEquals(0, pagesTurned(7, 7))
    }

    @Test
    fun forwardReadingCountsTheDelta() {
        assertEquals(5, pagesTurned(3, 8))
    }

    @Test
    fun shortSessionIsNotLogged() {
        assertFalse(shouldLogSession(29_000L, 3))
    }

    @Test
    fun sessionWithoutPagesIsNotLogged() {
        assertFalse(shouldLogSession(30_000L, 0))
    }

    @Test
    fun realSessionIsLogged() {
        assertTrue(shouldLogSession(30_000L, 3))
    }

    @Test
    fun backgroundTimeIsNotCounted() {
        // 2 minutes foreground already banked, 5 s into the current span, and the
        // hour spent paused with the screen off is simply absent.
        assertEquals(125_000L, foregroundDurationMs(120_000L, 10_000L, 15_000L))
    }

    @Test
    fun pausedClockAddsNothing() {
        assertEquals(120_000L, foregroundDurationMs(120_000L, 0L, 9_999_999L))
    }
}
