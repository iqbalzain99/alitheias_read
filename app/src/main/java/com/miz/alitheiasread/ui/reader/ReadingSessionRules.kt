package com.miz.alitheiasread.ui.reader

/** Pages actually advanced; reading backwards or staying put counts zero. */
fun pagesTurned(startPage: Int, lastPage: Int): Int = (lastPage - startPage).coerceAtLeast(0)

/** Under half a minute, or with no page turned, there is nothing worth recording. */
fun shouldLogSession(durationMs: Long, pages: Int): Boolean = durationMs >= 30_000L && pages > 0

/**
 * Reading time that only counts foreground spans, so a book left open with the
 * screen off does not record an hour of "reading".
 */
fun foregroundDurationMs(accumulatedMs: Long, runningSinceMs: Long, nowMs: Long): Long =
    accumulatedMs + if (runningSinceMs != 0L) (nowMs - runningSinceMs).coerceAtLeast(0L) else 0L
