package com.miz.alitheiasread.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.ceil

/** One session says nothing about a habit; require this many before drawing one. */
private const val MinSessionsForWindow = 5

/** How far back a finish projection may look. */
private const val PaceWindowDays = 21L

/** One reading day is a fluke, not a pace. */
private const val MinReadingDaysForPace = 2

enum class DayPart(val label: String) {
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    EVENING("Evening"),
    NIGHT("Night")
}

fun dayPart(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): DayPart =
    when (Instant.ofEpochMilli(epochMs).atZone(zone).hour) {
        in 5..11 -> DayPart.MORNING
        in 12..16 -> DayPart.AFTERNOON
        in 17..21 -> DayPart.EVENING
        else -> DayPart.NIGHT
    }

/** Sessions per day-part, busiest first; empty while the sample is too small to mean anything. */
fun readingWindows(
    sessions: List<ReadingSession>,
    zone: ZoneId = ZoneId.systemDefault()
): List<Pair<DayPart, Int>> {
    if (sessions.size < MinSessionsForWindow) return emptyList()
    return DayPart.entries
        .map { part -> part to sessions.count { dayPart(it.startedAtMs, zone) == part } }
        .sortedByDescending { it.second }
}

/** Pages per calendar day for one book over the recent window; null when there is too little history. */
fun recentPagesPerDay(
    sessions: List<ReadingSession>,
    bookId: Long,
    nowMs: Long,
    zone: ZoneId = ZoneId.systemDefault()
): Float? {
    val today = localDate(nowMs, zone).toEpochDay()
    val mine = sessions.filter {
        it.bookId == bookId && it.pagesRead > 0 &&
            localDate(it.startedAtMs, zone).toEpochDay() > today - PaceWindowDays
    }
    val readingDays = mine.map { localDate(it.startedAtMs, zone).toEpochDay() }.toSortedSet()
    if (readingDays.size < MinReadingDaysForPace) return null
    val spanDays = (today - readingDays.first() + 1).coerceAtLeast(1)
    return mine.sumOf { it.pagesRead }.toFloat() / spanDays
}

/**
 * When this book is likely to be finished at its own recent pace. Null when the book
 * is unread, already finished, unmeasured, or has too little history to extrapolate.
 */
fun projectedFinishDate(
    book: Book,
    sessions: List<ReadingSession>,
    nowMs: Long,
    zone: ZoneId = ZoneId.systemDefault()
): LocalDate? {
    if (book.pageCount <= 0 || book.progress <= 0f || book.progress >= 1f) return null
    val perDay = recentPagesPerDay(sessions, book.id, nowMs, zone) ?: return null
    if (perDay <= 0f) return null
    val remainingPages = ceil((1f - book.progress) * book.pageCount).toInt().coerceAtLeast(1)
    return localDate(nowMs, zone).plusDays(ceil(remainingPages / perDay).toLong())
}

private fun localDate(millis: Long, zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
