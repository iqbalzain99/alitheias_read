package com.miz.alitheiasread.data

import java.time.Instant
import java.time.ZoneId

fun epochDay(millis: Long): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

fun computeStreak(days: Set<Long>, today: Long = epochDay(System.currentTimeMillis())): Int {
    var streak = 0
    var d = if (today in days) today else today - 1
    while (d in days) {
        streak++
        d--
    }
    return streak
}

fun computeLongestStreak(days: Set<Long>): Int {
    var longest = 0
    var run = 0
    var prev = Long.MIN_VALUE
    for (d in days.sorted()) {
        run = if (d == prev + 1) run + 1 else 1
        longest = maxOf(longest, run)
        prev = d
    }
    return longest
}
