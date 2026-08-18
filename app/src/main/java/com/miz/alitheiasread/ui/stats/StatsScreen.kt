package com.miz.alitheiasread.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.BookStatus
import com.miz.alitheiasread.ui.components.formatDuration
import java.time.Instant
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(repository: BookRepository) {
    val books by repository.allBooks.collectAsStateWithLifecycle(emptyList())
    val stats = remember(books) { computeStats(books) }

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
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Books read", stats.finishedCount.toString(), Modifier.weight(1f))
                StatCard("Currently reading", stats.readingCount.toString(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                StatCard("Pages read", stats.totalPages.toString(), Modifier.weight(1f))
                StatCard("Time reading", formatDuration(stats.totalTimeMs), Modifier.weight(1f))
            }
            StatCard(
                "Average rating",
                if (stats.averageRating == 0f) "—" else "%.1f".format(stats.averageRating),
                Modifier.fillMaxWidth().padding(top = 12.dp)
            )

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
