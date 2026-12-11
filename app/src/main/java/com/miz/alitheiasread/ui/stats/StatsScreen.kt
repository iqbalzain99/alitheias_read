package com.miz.alitheiasread.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.BookStatus
import com.miz.alitheiasread.data.ReadingSession
import com.miz.alitheiasread.data.aggregatePagesPerMinute
import com.miz.alitheiasread.data.averageSessionMs
import com.miz.alitheiasread.data.computeLongestStreak
import com.miz.alitheiasread.data.computeStreak
import com.miz.alitheiasread.data.epochDay
import com.miz.alitheiasread.data.readingWindows
import com.miz.alitheiasread.ui.components.formatDuration
import com.miz.alitheiasread.ui.settings.ReadingGoalStore
import com.miz.alitheiasread.ui.theme.AppCard
import com.miz.alitheiasread.ui.theme.EmptyState
import com.miz.alitheiasread.ui.theme.SectionHeader
import com.miz.alitheiasread.ui.theme.Spacing
import java.time.Instant
import java.time.Year
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class BookStats(
    val finishedCount: Int = 0,
    val readingCount: Int = 0,
    val wantCount: Int = 0,
    val totalPages: Int = 0,
    val totalTimeMs: Long = 0,
    val averageRating: Float = 0f,
    val perMonth: List<Pair<String, Int>> = emptyList(),
    val topRated: List<Book> = emptyList()
)

// ponytail: aggregates computed in-memory over the full list; move to SQL
// SUM/COUNT in BookDao if a library grows large enough to matter.
fun computeStats(books: List<Book>, sessions: List<ReadingSession> = emptyList()): BookStats {
    val finished = books.filter { it.status == BookStatus.FINISHED }
    val rated = books.filter { it.rating > 0 }
    // Finished books count whole; in-progress ones count the pages actually logged,
    // so "Pages read" never sits at 0 while the reading log shows real pages.
    val unfinishedIds = books.filter { it.status != BookStatus.FINISHED }.map { it.id }.toSet()
    return BookStats(
        finishedCount = finished.size,
        readingCount = books.count { it.status == BookStatus.READING },
        wantCount = books.count { it.status == BookStatus.WANT },
        totalPages = finished.sumOf { it.pageCount } +
            sessions.filter { it.bookId in unfinishedIds }.sumOf { it.pagesRead },
        totalTimeMs = books.sumOf { it.totalReadingTimeMs },
        averageRating = if (rated.isEmpty()) 0f else rated.map { it.rating }.average().toFloat(),
        perMonth = buildPerMonth(finished),
        topRated = rated.sortedByDescending { it.rating }.take(5)
    )
}

fun buildPerMonth(finished: List<Book>, now: YearMonth = YearMonth.now()): List<Pair<String, Int>> {
    val months = (11 downTo 0).map { now.minusMonths(it.toLong()) }
    val counts = finished.groupingBy { book ->
        YearMonth.from(Instant.ofEpochMilli(book.finishedAt ?: 0L).atZone(ZoneId.systemDefault()))
    }.eachCount()
    return months.map { ym ->
        ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) to (counts[ym] ?: 0)
    }
}

fun finishedInYear(books: List<Book>, year: Int = Year.now().value): Int =
    books.count { book ->
        book.status == BookStatus.FINISHED && book.finishedAt?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).year == year
        } == true
    }

fun goalCaption(done: Int, goal: Int): String =
    if (done >= goal) "Goal reached" else "${goal - done} to go"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(repository: BookRepository, onOpenWrap: () -> Unit) {
    val books by repository.allBooks.collectAsStateWithLifecycle(emptyList())
    val sessions by repository.allSessions.collectAsStateWithLifecycle(emptyList())
    val goal by ReadingGoalStore.goal.collectAsStateWithLifecycle()
    val stats = remember(books, sessions) { computeStats(books, sessions) }
    val days = remember(sessions) { sessions.map { epochDay(it.startedAtMs) }.toSet() }
    val streak = remember(days) { computeStreak(days) }
    val longest = remember(days) { computeLongestStreak(days) }
    val pacePerMinute = remember(sessions) { aggregatePagesPerMinute(sessions) }
    val avgSessionMs = remember(sessions) { averageSessionMs(sessions) }
    val windows = remember(sessions) { readingWindows(sessions) }

    Scaffold(topBar = { TopAppBar(title = { Text("Stats") }) }) { padding ->
        if (books.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Filled.Star,
                    title = "No books yet",
                    detail = "Add a book and finish it to see your reading numbers."
                )
            }
            return@Scaffold
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.screen)
        ) {
            val year = Year.now().value
            AppCard(modifier = Modifier.clickable(onClick = onOpenWrap)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Yearly Wrap", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Your $year in review",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (goal > 0) {
                val done = remember(books, year) { finishedInYear(books, year) }
                Spacer(Modifier.height(Spacing.item))
                AppCard {
                    Text(
                        "$year reading goal",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "$done of $goal books",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        goalCaption(done, goal),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(
                        progress = { (done.toFloat() / goal).coerceIn(0f, 1f) },
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.item)
                    )
                }
            }

            SectionHeader(
                "At a glance",
                modifier = Modifier.padding(top = Spacing.section, bottom = Spacing.item)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.item)) {
                StatCard("Books read", stats.finishedCount.toString(), Modifier.weight(1f))
                StatCard("Currently reading", stats.readingCount.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(Spacing.item))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.item)) {
                StatCard("Pages read", stats.totalPages.toString(), Modifier.weight(1f))
                StatCard("Time reading", formatDuration(stats.totalTimeMs), Modifier.weight(1f))
            }
            Spacer(Modifier.height(Spacing.item))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.item)) {
                StatCard(
                    "Pages per hour",
                    pacePerMinute?.let { String.format(Locale.US, "%.1f", it * 60) } ?: "—",
                    Modifier.weight(1f)
                )
                StatCard(
                    "Average session",
                    avgSessionMs?.let { formatDuration(it) } ?: "—",
                    Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(Spacing.item))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.item)) {
                StatCard("Current streak", "${streak}d", Modifier.weight(1f))
                StatCard("Longest streak", "${longest}d", Modifier.weight(1f))
            }
            Spacer(Modifier.height(Spacing.item))
            StatCard(
                "Average rating",
                if (stats.averageRating == 0f) "—" else "%.1f".format(stats.averageRating),
                Modifier.fillMaxWidth()
            )

            if (windows.isNotEmpty()) {
                SectionHeader(
                    "When you read",
                    modifier = Modifier.padding(top = Spacing.section, bottom = Spacing.item)
                )
                AppCard {
                    Text(
                        "Most often in the ${windows.first().first.label.lowercase()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(Spacing.item))
                    val peak = windows.maxOf { it.second }.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        windows.forEach { (part, count) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    part.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.width(76.dp)
                                )
                                LinearProgressIndicator(
                                    progress = { count.toFloat() / peak },
                                    color = MaterialTheme.colorScheme.secondary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = Spacing.small)
                                )
                            }
                        }
                    }
                }
            }

            SectionHeader(
                "Library status",
                modifier = Modifier.padding(top = Spacing.section, bottom = Spacing.item)
            )
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDonut(stats.finishedCount, stats.readingCount, stats.wantCount)
                    Spacer(Modifier.width(Spacing.section))
                    Column {
                        LegendRow(MaterialTheme.colorScheme.primary, "Read (${stats.finishedCount})")
                        LegendRow(MaterialTheme.colorScheme.secondary, "Reading (${stats.readingCount})")
                        LegendRow(MaterialTheme.colorScheme.surfaceContainerHighest, "Want (${stats.wantCount})")
                    }
                }
            }

            SectionHeader(
                "Books finished per month",
                modifier = Modifier.padding(top = Spacing.section, bottom = Spacing.item)
            )
            AppCard {
                MonthChart(stats.perMonth)
            }

            if (stats.topRated.isNotEmpty()) {
                SectionHeader(
                    "Top rated",
                    modifier = Modifier.padding(top = Spacing.section, bottom = Spacing.item)
                )
                AppCard {
                    stats.topRated.forEachIndexed { index, book ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (index == 0) 0.dp else Spacing.small),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                book.title,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${book.rating}/5",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    AppCard(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatusDonut(finished: Int, reading: Int, want: Int) {
    val total = (finished + reading + want).coerceAtLeast(1)
    val teal = MaterialTheme.colorScheme.primary
    val orange = MaterialTheme.colorScheme.secondary
    val gray = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(Modifier.size(120.dp)) {
        val stroke = 22.dp.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        var start = -90f
        listOf(finished to teal, reading to orange, want to gray)
            .filter { it.first > 0 }
            .forEach { (count, color) ->
                val sweep = count * 360f / total
                drawArc(
                    color = color,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Butt)
                )
                start += sweep
            }
    }
}

@Composable
private fun LegendRow(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 3.dp)
    ) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(Spacing.small))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MonthChart(data: List<Pair<String, Int>>) {
    val maxCount = (data.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(120.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        data.forEach { (label, count) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .width(12.dp)
                        .height((count.toFloat() / maxCount * 80).dp)
                        .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
                )
                Text(label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
