package com.miz.alitheiasread.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingPaceTest {

    private fun session(pages: Int, minutes: Int) = ReadingSession(
        bookId = 1,
        startedAtMs = 0L,
        durationMs = minutes * 60_000L,
        pagesRead = pages
    )

    @Test
    fun paceIsPagesOverMinutes() {
        assertEquals(8.3333f, pagesPerMinute(100, 720_000L)!!, 0.0001f)
        assertEquals(30f, pagesPerMinute(30, 60_000L)!!, 0.0001f)
    }

    @Test
    fun zeroNegativeOrTooShortInputsHaveNoPace() {
        assertNull(pagesPerMinute(0, 600_000L))
        assertNull(pagesPerMinute(10, 0L))
        assertNull(pagesPerMinute(10, -5_000L))
        assertNull(pagesPerMinute(-3, 600_000L))
        assertNull(pagesPerMinute(4, 5_000L))
        assertNull(formatPace(0, 600_000L))
        assertNull(formatPace(4, 59_999L))
    }

    @Test
    fun paceFormatsToOneDecimal() {
        assertEquals("8.3", formatPace(100, 720_000L))
        assertEquals("1.0", formatPace(1, 60_000L))
        assertEquals("0.7", formatPace(2, 180_000L))
        assertEquals("10.0", formatPace(10, 60_000L))
    }

    @Test
    fun aggregateUsesTotalPagesOverTotalMinutes() {
        val sessions = listOf(session(100, 10), session(50, 5))
        assertEquals(10f, aggregatePagesPerMinute(sessions)!!, 0.0001f)
        assertEquals("10.0", formatAggregatePace(sessions))
    }

    @Test
    fun aggregateSkipsSessionsMissingPagesOrTooShort() {
        val mixed = listOf(session(100, 10), session(0, 20), session(5, 0))
        assertEquals(10f, aggregatePagesPerMinute(mixed)!!, 0.0001f)
        val withShort = mixed + ReadingSession(bookId = 1, startedAtMs = 0L, durationMs = 5_000L, pagesRead = 50)
        assertEquals(10f, aggregatePagesPerMinute(withShort)!!, 0.0001f)
        assertNull(aggregatePagesPerMinute(emptyList()))
        assertNull(aggregatePagesPerMinute(listOf(session(0, 10), session(4, 0))))
        assertNull(aggregatePagesPerMinute(listOf(ReadingSession(bookId = 1, startedAtMs = 0L, durationMs = 5_000L, pagesRead = 50))))
        assertNull(formatAggregatePace(emptyList()))
    }

    @Test
    fun averageSessionIsMeanDurationOrNull() {
        assertNull(averageSessionMs(emptyList()))
        assertEquals(450_000L, averageSessionMs(listOf(session(10, 10), session(20, 5))))
    }
}
