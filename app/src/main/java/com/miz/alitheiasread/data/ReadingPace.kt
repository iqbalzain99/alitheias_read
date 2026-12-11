package com.miz.alitheiasread.data

import java.util.Locale

/** Below this a session is too short for its pages-per-minute to mean anything. */
private const val MinPaceDurationMs: Long = 60_000L

/** Pages per minute for one session; null when there is nothing to measure. */
fun pagesPerMinute(pages: Int, durationMs: Long): Float? =
    if (pages <= 0 || durationMs < MinPaceDurationMs) null else pages / (durationMs / 60_000f)

fun formatPace(pages: Int, durationMs: Long): String? =
    pagesPerMinute(pages, durationMs)?.let { String.format(Locale.US, "%.1f", it) }

/** Total pages over total minutes, ignoring sessions missing either half. */
fun aggregatePagesPerMinute(sessions: List<ReadingSession>): Float? {
    val usable = sessions.filter { it.pagesRead > 0 && it.durationMs >= MinPaceDurationMs }
    if (usable.isEmpty()) return null
    return usable.sumOf { it.pagesRead } / (usable.sumOf { it.durationMs } / 60_000f)
}

fun formatAggregatePace(sessions: List<ReadingSession>): String? =
    aggregatePagesPerMinute(sessions)?.let { String.format(Locale.US, "%.1f", it) }

/** Mean session length; null when there are no sessions to average. */
fun averageSessionMs(sessions: List<ReadingSession>): Long? =
    if (sessions.isEmpty()) null else sessions.sumOf { it.durationMs } / sessions.size
