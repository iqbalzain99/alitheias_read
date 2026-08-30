package com.miz.alitheiasread.ui.stats

import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookSource
import com.miz.alitheiasread.data.BookStatus
import com.miz.alitheiasread.ui.components.formatDuration
import com.miz.alitheiasread.ui.components.truncateTitle
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth
import java.time.ZoneId

class StatsTest {

    @Test
    fun computeStats_countsTotalsAndAverage() {
        val books = listOf(
            Book(id = 1, title = "A", author = "x", source = BookSource.MANUAL, format = BookFormat.NONE, status = BookStatus.FINISHED, pageCount = 300, rating = 5, totalReadingTimeMs = 120_000),
            Book(id = 2, title = "B", author = "x", source = BookSource.MANUAL, format = BookFormat.NONE, status = BookStatus.FINISHED, pageCount = 200, rating = 3, totalReadingTimeMs = 60_000),
            Book(id = 3, title = "C", author = "x", source = BookSource.MANUAL, format = BookFormat.NONE, status = BookStatus.READING)
        )
        val s = computeStats(books)
        assertEquals(2, s.finishedCount)
        assertEquals(1, s.readingCount)
        assertEquals(500, s.totalPages)
        assertEquals(180_000, s.totalTimeMs)
        assertEquals(4f, s.averageRating)
    }

    @Test
    fun buildPerMonth_countsByMonth() {
        val now = YearMonth.of(2026, 8)
        val finishedAt = now.minusMonths(1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val finished = listOf(
            Book(id = 1, title = "A", author = "x", source = BookSource.MANUAL, format = BookFormat.NONE, status = BookStatus.FINISHED, finishedAt = finishedAt)
        )
        val months = buildPerMonth(finished, now)
        assertEquals(12, months.size)
        assertEquals(1, months[10].second)
        assertEquals(0, months[11].second)
    }

    @Test
    fun formatDuration_hoursAndMinutes() {
        assertEquals("1h 30m", formatDuration(90 * 60_000L))
        assertEquals("45m", formatDuration(45 * 60_000L))
    }

    @Test
    fun truncateTitle_capsAtFifteen() {
        assertEquals(15, truncateTitle("Dune").length)
        assertEquals("Dune", truncateTitle("Dune").trimEnd())
        assertEquals("123456789012345", truncateTitle("123456789012345"))
        assertEquals("123456789012345...", truncateTitle("12345678901234567890"))
        assertEquals(15, truncateTitle("").length)
    }
}
