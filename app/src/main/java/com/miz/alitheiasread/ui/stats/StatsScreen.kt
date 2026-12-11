package com.miz.alitheiasread.ui.stats

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.miz.alitheiasread.data.computeLongestStreak
import com.miz.alitheiasread.data.computeStreak
import com.miz.alitheiasread.data.epochDay
import com.miz.alitheiasread.ui.components.formatDuration
import com.miz.alitheiasread.ui.settings.ReadingGoalStore
import java.time.Instant
import java.time.Year
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.min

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
fun computeStats(books: List<Book>): BookStats {
    val finished = books.filter { it.status == BookStatus.FINISHED }
    val rated = books.filter { it.rating > 0 }
    return BookStats(
        finishedCount = finished.size,
        readingCount = books.count { it.status == BookStatus.READING },
        wantCount = books.count { it.status == BookStatus.WANT },
        totalPages = finished.sumOf { it.pageCount },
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
    val stats = remember(books) { computeStats(books) }
    val days = remember(sessions) { sessions.map { epochDay(it.startedAtMs) }.toSet() }
    val streak = remember(days) { computeStreak(days) }
    val longest = remember(days) { computeLongestStreak(days) }

    Scaffold(topBar = { TopAppBar(title = { Text("Stats") }) }) { padding ->
        if (books.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(
                    "No books yet",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Button(
                onClick = onOpenWrap,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Yearly Wrap") }
            if (goal > 0) {
                val year = Year.now().value
                val done = remember(books, year) { finishedInYear(books, year) }
                Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("$year reading goal", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "$done of $goal books · ${goalCaption(done, goal)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LinearProgressIndicator(
                            progress = { (done.toFloat() / goal).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                StatCard("Books read", stats.finishedCount.toString(), Modifier.weight(1f))
                StatCard("Currently reading", stats.readingCount.toString(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                StatCard("Pages read", stats.totalPages.toString(), Modifier.weight(1f))
                StatCard("Time reading", formatDuration(stats.totalTimeMs), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                StatCard("Current streak", "${streak}d", Modifier.weight(1f))
                StatCard("Longest streak", "${longest}d", Modifier.weight(1f))
            }
            StatCard(
                "Average rating",
                if (stats.averageRating == 0f) "—" else "%.1f".format(stats.averageRating),
                Modifier.fillMaxWidth().padding(top = 12.dp)
            )

            Text(
                "Library status",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDonut(stats.finishedCount, stats.readingCount, stats.wantCount)
                Spacer(Modifier.width(20.dp))
                Column {
                    LegendRow(MaterialTheme.colorScheme.primary, "Read (${stats.finishedCount})")
                    LegendRow(MaterialTheme.colorScheme.secondary, "Reading (${stats.readingCount})")
                    LegendRow(MaterialTheme.colorScheme.surfaceVariant, "Want (${stats.wantCount})")
                }
            }

            Text(
                "Books finished per month",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
            )
            MonthChart(stats.perMonth)

            if (stats.topRated.isNotEmpty()) {
                Text(
                    "Top rated",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                )
                stats.topRated.forEach { book ->
                    Text(
                        "${book.title} — ${book.rating}/5",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusDonut(finished: Int, reading: Int, want: Int) {
    val total = (finished + reading + want).coerceAtLeast(1)
    val teal = MaterialTheme.colorScheme.primary
    val orange = MaterialTheme.colorScheme.secondary
    val gray = MaterialTheme.colorScheme.surfaceVariant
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
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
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
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
