package com.miz.alitheiasread.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

class ReadingHabitsTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    private fun at(day: Int, hour: Int = 9): Long =
        LocalDate.of(2026, 6, day).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private val now = at(15, 12)

    private fun book(progress: Float, pageCount: Int, id: Long = 1L) = Book(
        id = id,
        title = "T",
        author = "A",
        source = BookSource.MANUAL,
        format = BookFormat.NONE,
        progress = progress,
        pageCount = pageCount
    )

    private fun session(day: Int, pages: Int, bookId: Long = 1L, hour: Int = 9) =
        ReadingSession(
            bookId = bookId,
            startedAtMs = at(day, hour),
            durationMs = 600_000L,
            pagesRead = pages
        )

    @Test
    fun dayPartCoversTheWholeDayExactlyOnce() {
        val expected = mapOf(
            0 to DayPart.NIGHT, 4 to DayPart.NIGHT, 5 to DayPart.MORNING,
            11 to DayPart.MORNING, 12 to DayPart.AFTERNOON, 16 to DayPart.AFTERNOON,
            17 to DayPart.EVENING, 21 to DayPart.EVENING, 22 to DayPart.NIGHT, 23 to DayPart.NIGHT
        )
        for ((hour, part) in expected) {
            assertEquals("hour $hour", part, dayPart(at(15, hour), zone))
        }
    }

    @Test
    fun readingWindowsStaysQuietUntilTheSampleIsReal() {
        val four = (1..4).map { session(day = 15, pages = 10) }
        assertTrue(readingWindows(four, zone).isEmpty())
    }

    @Test
    fun readingWindowsCountsSessionsBusiestFirst() {
        val sessions = listOf(
            session(15, 10, hour = 8),
            session(14, 10, hour = 9),
            session(13, 10, hour = 20),
            session(12, 10, hour = 21),
            session(11, 10, hour = 23),
            session(10, 10, hour = 8)
        )
        val windows = readingWindows(sessions, zone)
        assertEquals(4, windows.size)
        assertEquals(DayPart.MORNING to 3, windows[0])
        assertEquals(DayPart.EVENING to 2, windows[1])
        assertEquals(DayPart.NIGHT to 1, windows[2])
        assertEquals(DayPart.AFTERNOON to 0, windows[3])
        assertEquals(6, windows.sumOf { it.second })
    }

    @Test
    fun projectionNeedsAStartedUnfinishedMeasuredBook() {
        val pace = listOf(session(13, 20), session(14, 20), session(15, 20))
        assertNull(projectedFinishDate(book(0f, 200), pace, now, zone))
        assertNull(projectedFinishDate(book(1f, 200), pace, now, zone))
        assertNull(projectedFinishDate(book(0.5f, 0), pace, now, zone))
    }

    @Test
    fun projectionNeedsMoreThanOneReadingDay() {
        val oneDay = listOf(session(15, 40), session(15, 40, hour = 18))
        assertNull(projectedFinishDate(book(0.5f, 200), oneDay, now, zone))
    }

    @Test
    fun projectionExtrapolatesFromTheBooksOwnRecentPace() {
        // 30 pages over 3 calendar days = 10/day; 100 pages left = 10 days.
        val sessions = listOf(session(13, 10), session(14, 10), session(15, 10))
        assertEquals(
            LocalDate.of(2026, 6, 25),
            projectedFinishDate(book(0.5f, 200), sessions, now, zone)
        )
    }

    private fun sessionOn(date: LocalDate, pages: Int) = ReadingSession(
        bookId = 1L,
        startedAtMs = date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
        durationMs = 600_000L,
        pagesRead = pages
    )

    @Test
    fun projectionIgnoresStaleSessionsAndOtherBooks() {
        val sessions = listOf(
            session(15, 10),
            sessionOn(LocalDate.of(2026, 5, 1), 10), // older than the 21-day window
            session(14, 10, bookId = 2)              // a different book's pace
        )
        assertNull(recentPagesPerDay(sessions, bookId = 1L, nowMs = now, zone = zone))
        assertNull(projectedFinishDate(book(0.5f, 200), sessions, now, zone))
    }

    @Test
    fun projectionRoundsUpToAWholeDayAndNeverZero() {
        val sessions = listOf(session(14, 10), session(15, 10))
        // 10 pages/day, 2 pages left -> 1 more day, not 0.
        assertEquals(
            LocalDate.of(2026, 6, 16),
            projectedFinishDate(book(0.995f, 400), sessions, now, zone)
        )
        // 5 pages left at 10/day still costs a full day.
        assertEquals(
            LocalDate.of(2026, 6, 16),
            projectedFinishDate(book(0.975f, 200), sessions, now, zone)
        )
    }

    @Test
    fun paceIgnoresSessionsWithNoPages() {
        val sessions = listOf(session(14, 0), session(15, 0))
        assertNull(recentPagesPerDay(sessions, bookId = 1L, nowMs = now, zone = zone))
    }

    @Test
    fun paceCountsPerCalendarDayNotPerSession() {
        // 90 pages spread over 2 calendar days = 45/day.
        val sessions = listOf(
            session(14, 30),
            session(15, 30),
            session(15, 30, hour = 20)
        )
        assertEquals(45f, recentPagesPerDay(sessions, bookId = 1L, nowMs = now, zone = zone)!!, 0.01f)
    }
}
