package com.miz.alitheiasread.ui.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.computeLongestStreak
import com.miz.alitheiasread.data.computeStreak
import com.miz.alitheiasread.data.epochDay
import com.miz.alitheiasread.ui.components.formatDateTime
import com.miz.alitheiasread.ui.components.formatDuration
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(repository: BookRepository) {
    val sessions by repository.allSessions.collectAsStateWithLifecycle(emptyList())
    val books by repository.allBooks.collectAsStateWithLifecycle(emptyList())

    val titles = remember(books) { books.associate { it.id to it.title } }
    val days = remember(sessions) { sessions.map { epochDay(it.startedAtMs) }.toSet() }
    val streak = remember(days) { computeStreak(days) }
    val longest = remember(days) { computeLongestStreak(days) }

    Scaffold(topBar = { TopAppBar(title = { Text("Timeline") }) }) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                StreakCard(streak, longest, days)
            }
            item {
                CalendarCard(days)
            }
            item {
                Text("Reading log", style = MaterialTheme.typography.titleMedium)
            }
            if (sessions.isEmpty()) {
                item {
                    Text(
                        "No reading sessions yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(sessions, key = { it.id }) { session ->
                SessionRow(session, titles[session.bookId] ?: "Unknown")
            }
        }
    }
}

@Composable
private fun StreakCard(streak: Int, longest: Int, days: Set<Long>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(12.dp)
                        .background(Color(0xFFE53935), CircleShape)
                )
                Spacer(Modifier.size(8.dp))
                Text("Streak", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                "$streak days",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Longest: $longest days",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(12.dp))
            val today = LocalDate.now()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (6 downTo 0).forEach { offset ->
                    val date = today.minusDays(offset.toLong())
                    val read = date.toEpochDay() in days
                    Box(
                        Modifier
                            .size(26.dp)
                            .background(
                                if (read) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                CircleShape
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarCard(days: Set<Long>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            val month = YearMonth.now()
            val locale = LocalConfiguration.current.locales[0]
            Text(
                month.month.getDisplayName(java.time.format.TextStyle.FULL, locale) +
                    " ${month.year}",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.size(8.dp))
            val leading = month.atDay(1).dayOfWeek.value - 1
            val total = month.lengthOfMonth()
            val cells = leading + total
            val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")
            Row(Modifier.fillMaxWidth()) {
                weekdays.forEach { d ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(d, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            var i = 0
            while (i < cells) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    repeat(7) { col ->
                        val idx = i + col
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (idx >= leading && idx < leading + total) {
                                val day = idx - leading + 1
                                val read = month.atDay(day).toEpochDay() in days
                                Box(
                                    Modifier
                                        .size(28.dp)
                                        .background(
                                            if (read) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        day.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (read) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
                i += 7
            }
        }
    }
}

@Composable
private fun SessionRow(session: com.miz.alitheiasread.data.ReadingSession, title: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                "${formatDateTime(session.startedAtMs)} · ${formatDuration(session.durationMs)}" +
                    if (session.pagesRead > 0) " · ${session.pagesRead} pages" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
