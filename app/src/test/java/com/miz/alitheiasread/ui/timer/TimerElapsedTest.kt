package com.miz.alitheiasread.ui.timer

import org.junit.Assert.assertEquals
import org.junit.Test

class TimerElapsedTest {

    @Test
    fun notRunning_returnsAccumulatedOnly() {
        assertEquals(
            1_500L,
            elapsedMs(accumulatedMs = 1_500L, runStartedAt = 9_000L, now = 12_345L, running = false)
        )
    }

    @Test
    fun justStarted_isZero() {
        assertEquals(0L, elapsedMs(accumulatedMs = 0L, runStartedAt = 5_000L, now = 5_000L, running = true))
    }

    @Test
    fun oneMillisecond_isCounted() {
        assertEquals(1L, elapsedMs(accumulatedMs = 0L, runStartedAt = 5_000L, now = 5_001L, running = true))
    }

    @Test
    fun pausedThenResumed_addsBothSegments() {
        val firstSegment = elapsedMs(accumulatedMs = 0L, runStartedAt = 1_000L, now = 1_700L, running = true)
        assertEquals(700L, firstSegment)

        val afterResume = elapsedMs(
            accumulatedMs = firstSegment, runStartedAt = 3_000L, now = 4_500L, running = true
        )
        assertEquals(2_200L, afterResume)
    }

    @Test
    fun accumulatedWithoutRunningSegment_isReturned() {
        assertEquals(
            42_000L,
            elapsedMs(accumulatedMs = 42_000L, runStartedAt = 0L, now = 100_000L, running = false)
        )
    }
}
