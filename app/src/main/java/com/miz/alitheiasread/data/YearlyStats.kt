package com.miz.alitheiasread.data

import java.time.Instant
import java.time.ZoneId

data class YearlySummary(
    val year: Int,
    val booksFinished: Int = 0,
    val pagesRead: Int = 0,
    val readingTimeMs: Long = 0,
    val sessionCount: Int = 0,
    val readingDays: Int = 0,
    val longestStreak: Int = 0,
    val bestRated: List<Book> = emptyList(),
    val topAuthor: String? = null,
    val fastestReadDays: Int? = null,
    val ratingCounts: List<Int> = List(5) { 0 },
    val monthlyFinished: List<Int> = List(12) { 0 }
) {
    val isEmpty: Boolean get() = booksFinished == 0 && sessionCount == 0
}

/**
 * Year-scoped reading summary. Pure so it can be unit tested.
 * "Pages read" is the page count of books finished that year (same rule as Stats),
 * falling back to pages logged in sessions when no page counts are known.
 */
fun computeYearlySummary(
    books: List<Book>,
    sessions: List<ReadingSession>,
    year: Int,
    zone: ZoneId = ZoneId.systemDefault()
): YearlySummary {
    fun inYear(ms: Long?): Boolean =
        ms != null && ms > 0 && Instant.ofEpochMilli(ms).atZone(zone).year == year

    // A book marked FINISHED without a date still belongs to a year: use when it was added.
    fun finishMillis(book: Book): Long? =
        book.finishedAt?.takeIf { it > 0 }
            ?: book.addedAt.takeIf { it > 0 && book.status == BookStatus.FINISHED }

    val finishedInYear = books
        .mapNotNull { book -> finishMillis(book)?.let { book to it } }
        .filter { (_, ms) -> inYear(ms) }
    val finished = finishedInYear.map { it.first }
    val yearSessions = sessions.filter { inYear(it.startedAtMs) }

    val loggedPages = yearSessions.sumOf { it.pagesRead }
    val pages = finished.sumOf { it.pageCount }.takeIf { it > 0 } ?: loggedPages

    val days = yearSessions
        .map { Instant.ofEpochMilli(it.startedAtMs).atZone(zone).toLocalDate().toEpochDay() }
        .toSet()

    val ratingCounts = IntArray(5)
    finished.forEach { if (it.rating in 1..5) ratingCounts[it.rating - 1]++ }

    val monthly = IntArray(12)
    finishedInYear.forEach { (_, ms) ->
        monthly[Instant.ofEpochMilli(ms).atZone(zone).monthValue - 1]++
    }

    val fastest = finished
        .filter { it.startedAt != null && it.finishedAt != null && it.finishedAt > it.startedAt }
        .minOfOrNull { ((it.finishedAt!! - it.startedAt!!) / 86_400_000L).toInt().coerceAtLeast(1) }

    return YearlySummary(
        year = year,
        booksFinished = finished.size,
        pagesRead = pages,
        readingTimeMs = yearSessions.sumOf { it.durationMs },
        sessionCount = yearSessions.size,
        readingDays = days.size,
        longestStreak = computeLongestStreak(days),
        bestRated = finished.filter { it.rating > 0 }.sortedByDescending { it.rating }.take(3),
        topAuthor = finished
            .groupBy { it.author.trim() }
            .filterKeys { it.isNotBlank() }
            .maxByOrNull { it.value.size }
            ?.key,
        fastestReadDays = fastest,
        ratingCounts = ratingCounts.toList(),
        monthlyFinished = monthly.toList()
    )
}
