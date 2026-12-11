package com.miz.alitheiasread.ui.timeline

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.computeLongestStreak
import com.miz.alitheiasread.data.computeStreak
import com.miz.alitheiasread.data.epochDay
import com.miz.alitheiasread.ui.components.formatDateTime
import com.miz.alitheiasread.ui.components.formatDuration
import com.miz.alitheiasread.ui.theme.AccentRed
import com.miz.alitheiasread.ui.theme.SectionHeader
import com.miz.alitheiasread.ui.theme.Spacing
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Timeline", style = MaterialTheme.typography.headlineMedium)
                }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(Spacing.screen),
            verticalArrangement = Arrangement.spacedBy(Spacing.item)
        ) {
            item { StreakCard(streak, longest, days) }
            item { CalendarCard(days) }
            item {
                SectionHeader(
                    "Reading log",
                    modifier = Modifier.padding(top = Spacing.section)
                )
            }
            if (sessions.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = Spacing.section),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.small)
                    ) {
                        Text(
                            "No reading sessions yet",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Start a reading session to build your streak.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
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
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(Spacing.card)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(AccentRed, CircleShape)
                )
                Spacer(Modifier.size(Spacing.small))
                Text(
                    "Streak",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                "$streak days",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "Longest: $longest days",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(Spacing.card))
            val today = LocalDate.now()
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                (6 downTo 0).forEach { offset ->
                    val date = today.minusDays(offset.toLong())
                    val read = date.toEpochDay() in days
                    Box(
                        Modifier
                            .size(26.dp)
                            .background(
                                if (read) AccentRed else MaterialTheme.colorScheme.surfaceVariant,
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
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(Spacing.card)) {
            val month = YearMonth.now()
            val todayEpoch = LocalDate.now().toEpochDay()
            val locale = LocalConfiguration.current.locales[0]
            Text(
                month.month.getDisplayName(java.time.format.TextStyle.FULL, locale) +
                    " ${month.year}",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.size(Spacing.item))
            val leading = month.atDay(1).dayOfWeek.value - 1
            val total = month.lengthOfMonth()
            val cells = leading + total
            val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")
            Row(Modifier.fillMaxWidth()) {
                weekdays.forEach { d ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            d,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            var i = 0
            while (i < cells) {
                Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    repeat(7) { col ->
                        val idx = i + col
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (idx >= leading && idx < leading + total) {
                                val day = idx - leading + 1
                                val epoch = month.atDay(day).toEpochDay()
                                val read = epoch in days
                                val isToday = epoch == todayEpoch
                                Box(
                                    Modifier
                                        .size(28.dp)
                                        .then(
                                            if (read) {
                                                Modifier.background(
                                                    MaterialTheme.colorScheme.secondaryContainer,
                                                    CircleShape
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .then(
                                            if (isToday) {
                                                Modifier.border(
                                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                                    CircleShape
                                                )
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        day.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (read) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                    i += 7
                }
            }
        }
    }
}

@Composable
private fun SessionRow(session: com.miz.alitheiasread.data.ReadingSession, title: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val minutes = (session.durationMs / 60_000L).toInt()
            Text(
                if (minutes > 0) minutes.toString() else "·",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.size(Spacing.item))
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${formatDateTime(session.startedAtMs)} · ${formatDuration(session.durationMs)}" +
                    if (session.pagesRead > 0) " · ${session.pagesRead} pages" else "",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
