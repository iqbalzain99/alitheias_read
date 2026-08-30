package com.miz.alitheiasread.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.BookStatus
import com.miz.alitheiasread.ui.components.truncateTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    repository: BookRepository,
    onOpenBook: (Long) -> Unit,
    onSettings: () -> Unit,
    onAdd: () -> Unit
) {
    val allBooks by repository.allBooks.collectAsStateWithLifecycle(emptyList())

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<String?>(null) }
    var showFavorites by remember { mutableStateOf(false) }
    val books = remember(allBooks, query, statusFilter, showFavorites) {
        allBooks.filter { book ->
            (statusFilter == null || book.status == statusFilter) &&
                (!showFavorites || book.favorite) &&
                (query.isBlank() ||
                    book.title.contains(query, ignoreCase = true) ||
                    book.author.contains(query, ignoreCase = true))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Alitheia's Read") },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = "Add book")
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search your library") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null && !showFavorites,
                    onClick = { statusFilter = null; showFavorites = false },
                    label = { Text("All") }
                )
                statusChips().forEach { (status, label) ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { statusFilter = status },
                        label = { Text(label) }
                    )
                }
                FilterChip(
                    selected = showFavorites,
                    onClick = { showFavorites = !showFavorites },
                    label = { Text("Favorites") }
                )
            }
            BookshelfGrid(books, onOpenBook, Modifier.fillMaxSize())
        }
    }
}

@Composable
fun BookshelfGrid(
    books: List<Book>,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (books.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No books found",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    BoxWithConstraints(modifier) {
        val shelves = remember(books, maxWidth) { chunkBooks(books, maxWidth) }
        LazyColumn(contentPadding = PaddingValues(12.dp)) {
            items(shelves) { shelf ->
                ShelfRow(shelf, onOpen)
            }
        }
    }
}

@Composable
private fun ShelfRow(shelf: List<Book>, onOpen: (Long) -> Unit) {
    val maxHeight = shelf.maxOf { spineHeightDp(it) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(maxHeight),
            verticalAlignment = Alignment.Bottom
        ) {
            shelf.forEach { book ->
                BookSpine(book, onClick = { onOpen(book.id) })
                Spacer(Modifier.width(6.dp))
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFC9A25B),
                            Color(0xFF6B3A22),
                            Color(0xFF3E2010)
                        )
                    ),
                    RoundedCornerShape(3.dp)
                )
        )
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun BookSpine(book: Book, onClick: () -> Unit) {
    val color = spineColor(book)
    Box(
        modifier = Modifier
            .width(spineWidthDp(book))
            .height(spineHeightDp(book))
            .shadow(4.dp, RoundedCornerShape(2.dp))
            .clip(RoundedCornerShape(2.dp))
            .background(color)
            .semantics { contentDescription = "Book: ${book.title} by ${book.author}" }
            .clickable(onClick = onClick)
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Black.copy(0.3f), Color.Transparent, Color.Black.copy(0.3f))
                    )
                )
        )
        if (book.favorite) {
            Icon(
                Icons.Filled.Favorite,
                contentDescription = null,
                tint = Color(0xFFE53935),
                modifier = Modifier.align(Alignment.TopCenter).size(14.dp)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .requiredWidth(spineHeightDp(book) - 8.dp)
                .height(spineWidthDp(book))
                .rotate(-90f),
            contentAlignment = Alignment.Center
        ) {
            Text(
                truncateTitle(book.title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFF5EFE0)
            )
        }
    }
}

// ponytail: deterministic color per book, no Palette dep; upgrade to cover
// dominant-color extraction if spines should match each cover.
private val SpinePalette = listOf(
    Color(0xFF6B2737), Color(0xFF2F4A2F), Color(0xFF1F3A5F), Color(0xFF5A3A2A),
    Color(0xFF6D1A36), Color(0xFF4A4A2A), Color(0xFF2E3A4A), Color(0xFF4A2A4A)
)

private fun spineColor(book: Book): Color =
    SpinePalette[(book.id % SpinePalette.size).toInt()]

private fun spineWidthDp(book: Book): Dp {
    val seed = if (book.pageCount > 0) book.pageCount else (book.id % 997L).toInt()
    return (28 + (seed % 41)).dp
}

private fun spineHeightDp(book: Book): Dp {
    val seed = if (book.pageCount > 0) book.pageCount else (book.id % 991L).toInt()
    return (150 + (seed % 51)).dp
}

private fun statusChips(): List<Pair<String, String>> = listOf(
    BookStatus.WANT to "Want",
    BookStatus.READING to "Reading",
    BookStatus.FINISHED to "Finished"
)

private fun chunkBooks(books: List<Book>, maxWidthDp: Dp): List<List<Book>> {
    val max = maxWidthDp.value
    val gap = 6f
    val shelves = mutableListOf<List<Book>>()
    var current = mutableListOf<Book>()
    var width = 0f
    for (b in books) {
        val w = spineWidthDp(b).value
        if (current.isNotEmpty() && width + w > max) {
            shelves.add(current)
            current = mutableListOf()
            width = 0f
        }
        current.add(b)
        width += w + gap
    }
    if (current.isNotEmpty()) shelves.add(current)
    return shelves
}
