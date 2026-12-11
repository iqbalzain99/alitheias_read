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
 * "Pages read" prefers pages actually logged in sessions and falls back to the
 * page count of books finished that year when no sessions were tracked.
 */
fun computeYearlySummary(
    books: List<Book>,
    sessions: List<ReadingSession>,
    year: Int,
    zone: ZoneId = ZoneId.systemDefault()
): YearlySummary {
    fun inYear(ms: Long?): Boolean =
        ms != null && ms > 0 && Instant.ofEpochMilli(ms).atZone(zone).year == year

    val finished = books.filter { inYear(it.finishedAt) }
    val yearSessions = sessions.filter { inYear(it.startedAtMs) }

    val loggedPages = yearSessions.sumOf { it.pagesRead }
    val pages = if (loggedPages > 0) loggedPages else finished.sumOf { it.pageCount }

    val days = yearSessions
        .map { Instant.ofEpochMilli(it.startedAtMs).atZone(zone).toLocalDate().toEpochDay() }
        .toSet()

    val ratingCounts = IntArray(5)
    finished.forEach { if (it.rating in 1..5) ratingCounts[it.rating - 1]++ }

    val monthly = IntArray(12)
    finished.forEach { monthly[Instant.ofEpochMilli(it.finishedAt!!).atZone(zone).monthValue - 1]++ }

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
