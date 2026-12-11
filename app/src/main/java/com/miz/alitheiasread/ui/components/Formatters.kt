package com.miz.alitheiasread.ui.components

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0m"
    if (ms < 60_000L) return "<1m"
    val totalMinutes = ms / 60_000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}

fun formatDateTime(ms: Long): String =
    DateTimeFormatter.ofPattern("MMM d, HH:mm")
        .format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

fun formatDate(ms: Long): String =
    DateTimeFormatter.ofPattern("MMM d, yyyy")
        .format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

fun truncateTitle(title: String, min: Int = 15): String {
    val t = title.trim()
    return if (t.length > min) t.take(min) + "..." else t.padEnd(min)
}
