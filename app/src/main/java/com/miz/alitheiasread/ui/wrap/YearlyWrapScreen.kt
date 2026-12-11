package com.miz.alitheiasread.ui.wrap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.YearlySummary
import com.miz.alitheiasread.data.computeYearlySummary
import com.miz.alitheiasread.ui.components.formatDuration
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YearlyWrapScreen(repository: BookRepository, onBack: () -> Unit) {
    val books by repository.allBooks.collectAsStateWithLifecycle(emptyList())
    val sessions by repository.allSessions.collectAsStateWithLifecycle(emptyList())
    val thisYear = remember { LocalDate.now().year }
    var year by rememberSaveable { mutableIntStateOf(thisYear) }
    val summary = remember(books, sessions, year) {
        computeYearlySummary(books, sessions, year)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Yearly Wrap") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            YearHeader(summary, canGoForward = year < thisYear, onPrev = { year-- }, onNext = { year++ })

            if (summary.isEmpty) {
                EmptyYear(year)
                return@Column
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigStat("Pages", summary.pagesRead.toString(), Modifier.weight(1f))
                BigStat("Time", formatDuration(summary.readingTimeMs), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigStat("Sessions", summary.sessionCount.toString(), Modifier.weight(1f))
                BigStat("Reading days", summary.readingDays.toString(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigStat("Longest streak", "${summary.longestStreak}d", Modifier.weight(1f))
                BigStat(
                    "Fastest read",
                    summary.fastestReadDays?.let { "${it}d" } ?: "—",
                    Modifier.weight(1f)
                )
            }

            SectionTitle("Books finished per month")
            MonthBars(summary.monthlyFinished)

            summary.topAuthor?.let {
                SectionTitle("Top author")
                Card(Modifier.fillMaxWidth()) {
                    Text(
                        it,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            if (summary.bestRated.isNotEmpty()) {
                SectionTitle("Best rated")
                summary.bestRated.forEach { book ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    book.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    book.author,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text("${book.rating}/5", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }

            SectionTitle("Ratings")
            RatingRow(summary.ratingCounts)

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun YearHeader(
    summary: YearlySummary,
    canGoForward: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(colors))
            .padding(vertical = 24.dp, horizontal = 16.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrev) {
                    Icon(
                        Icons.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous year",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Text(
                    summary.year.toString(),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                IconButton(onClick = onNext, enabled = canGoForward) {
                    Icon(
                        Icons.Filled.KeyboardArrowRight,
                        contentDescription = "Next year",
                        tint = MaterialTheme.colorScheme.onPrimary.copy(
                            alpha = if (canGoForward) 1f else 0.35f
                        )
                    )
                }
            }
            Text(
                text = if (summary.isEmpty) "A quiet year" else "${summary.booksFinished} books finished",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EmptyYear(year: Int) {
    Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(
            Modifier.padding(24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Nothing here yet", style = MaterialTheme.typography.titleMedium)
            Text(
                "Finish a book in $year and it will show up in your wrap.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun BigStat(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 12.dp)
    )
}

@Composable
private fun MonthBars(counts: List<Int>) {
    val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(120.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        counts.forEachIndexed { index, count ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .width(14.dp)
                        .height((count.toFloat() / max * 82).dp)
                        .background(
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
                        )
                )
                Text(
                    "JFMAMJJASOND"[index].toString(),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun RatingRow(counts: List<Int>) {
    val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        counts.forEachIndexed { index, count ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}★", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(count.toFloat() / max)
                            .height(10.dp)
                            .background(MaterialTheme.colorScheme.secondary)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(count.toString(), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
