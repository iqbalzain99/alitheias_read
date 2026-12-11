package com.miz.alitheiasread.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class YearlyStatsTest {

    private val utc = ZoneId.of("UTC")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        LocalDate.of(year, month, day).atTime(hour, 0).atZone(utc).toInstant().toEpochMilli()

    private fun book(
        title: String,
        author: String = "Author",
        rating: Int = 0,
        pages: Int = 0,
        finish: Long? = null,
        start: Long? = null
    ) = Book(
        title = title,
        author = author,
        source = BookSource.MANUAL,
        format = BookFormat.NONE,
        rating = rating,
        pageCount = pages,
        status = BookStatus.FINISHED,
        finishedAt = finish,
        startedAt = start
    )

    private fun session(day: Long, minutes: Long, pages: Int = 0) = ReadingSession(
        bookId = 1,
        startedAtMs = day,
        durationMs = minutes * 60_000,
        pagesRead = pages
    )

    @Test
    fun emptyYearIsEmpty() {
        val summary = computeYearlySummary(emptyList(), emptyList(), 2024, utc)
        assertTrue(summary.isEmpty)
        assertEquals(0, summary.booksFinished)
        assertEquals(0, summary.readingTimeMs)
        assertEquals(5, summary.ratingCounts.size)
        assertEquals(12, summary.monthlyFinished.size)
    }

    @Test
    fun onlyCountsBooksFinishedInTheYear() {
        val books = listOf(
            book("Old", finish = at(2023, 12, 31)),
            book("New", finish = at(2024, 1, 1)),
            book("Next", finish = at(2025, 1, 1)),
            book("Unfinished")
        )
        val summary = computeYearlySummary(books, emptyList(), 2024, utc)
        assertEquals(1, summary.booksFinished)
        assertEquals(1, summary.monthlyFinished[0])
        assertEquals(0, summary.monthlyFinished[11])
    }

    @Test
    fun pagesFallBackToFinishedPageCountsWhenNoSessions() {
        val books = listOf(
            book("A", pages = 200, finish = at(2024, 5, 1)),
            book("B", pages = 100, finish = at(2024, 6, 1))
        )
        val summary = computeYearlySummary(books, emptyList(), 2024, utc)
        assertEquals(300, summary.pagesRead)
        assertEquals(0, summary.sessionCount)
        assertEquals(0, summary.readingTimeMs)
    }

    @Test
    fun sessionsDriveTimeAndDaysAndPagesFollowFinishedBooks() {
        val books = listOf(book("A", pages = 999, finish = at(2024, 5, 1)))
        val sessions = listOf(
            session(at(2024, 5, 1), 30, 10),
            session(at(2024, 5, 2), 20, 5),
            session(at(2023, 5, 2), 60, 40)
        )
        val summary = computeYearlySummary(books, sessions, 2024, utc)
        assertEquals(2, summary.sessionCount)
        assertEquals(999, summary.pagesRead)
        assertEquals(50 * 60_000L, summary.readingTimeMs)
        assertEquals(2, summary.readingDays)
    }

    @Test
    fun pagesFallBackToLoggedSessionsWhenNoPageCounts() {
        val books = listOf(book("A", pages = 0, finish = at(2024, 5, 1)))
        val sessions = listOf(session(at(2024, 5, 1), 30, 10))
        val summary = computeYearlySummary(books, sessions, 2024, utc)
        assertEquals(10, summary.pagesRead)
    }

    @Test
    fun finishedBookWithoutDateCountsInItsAddedYear() {
        val undated = book("Undated", finish = null).copy(
            status = BookStatus.FINISHED,
            addedAt = at(2024, 7, 1)
        )
        val summary = computeYearlySummary(listOf(undated), emptyList(), 2024, utc)
        assertEquals(1, summary.booksFinished)
        assertEquals(1, summary.monthlyFinished[6])
        assertEquals(0, computeYearlySummary(listOf(undated), emptyList(), 2023, utc).booksFinished)
    }

    @Test
    fun streakRunsAcrossMonthBoundary() {
        val sessions = listOf(
            session(at(2024, 1, 30), 10),
            session(at(2024, 1, 31), 10),
            session(at(2024, 2, 1), 10),
            session(at(2024, 3, 10), 10)
        )
        val summary = computeYearlySummary(emptyList(), sessions, 2024, utc)
        assertEquals(3, summary.longestStreak)
    }

    @Test
    fun bestRatedAndTopAuthor() {
        val books = listOf(
            book("One", author = "Herbert", rating = 5, finish = at(2024, 1, 5)),
            book("Two", author = "Herbert", rating = 3, finish = at(2024, 2, 5)),
            book("Three", author = "Le Guin", rating = 4, finish = at(2024, 3, 5)),
            book("Four", author = "Le Guin", rating = 0, finish = at(2024, 4, 5)),
            book("Five", author = "Herbert", rating = 4, finish = at(2024, 5, 5))
        )
        val summary = computeYearlySummary(books, emptyList(), 2024, utc)
        assertEquals("One", summary.bestRated.first().title)
        assertEquals("Herbert", summary.topAuthor)
        assertEquals(listOf(0, 0, 1, 2, 1), summary.ratingCounts)
        assertEquals(3, summary.bestRated.size)
    }

    @Test
    fun fastestReadCountsStartedToFinishedDays() {
        val books = listOf(
            book("Slow", start = at(2024, 1, 1), finish = at(2024, 1, 21)),
            book("Fast", start = at(2024, 2, 1), finish = at(2024, 2, 4)),
            book("UnknownStart", finish = at(2024, 3, 1))
        )
        val summary = computeYearlySummary(books, emptyList(), 2024, utc)
        assertEquals(3, summary.fastestReadDays)
    }

    @Test
    fun leapDayLandsInFebruary() {
        val books = listOf(book("Leap", finish = at(2024, 2, 29)))
        val summary = computeYearlySummary(books, emptyList(), 2024, utc)
        assertEquals(1, summary.monthlyFinished[1])
        assertEquals(0, summary.monthlyFinished[0])
    }

    @Test
    fun noFinishedBooksMeansNoAuthorOrFastest() {
        val summary = computeYearlySummary(
            listOf(book("A", author = "  ", finish = at(2024, 4, 1))),
            emptyList(),
            2024,
            utc
        )
        assertNull(summary.topAuthor)
        assertNull(summary.fastestReadDays)
    }
}
