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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.CoverLookupStore
import com.miz.alitheiasread.data.BookStatus
import com.miz.alitheiasread.data.parseTags
import com.miz.alitheiasread.ui.components.BookCover
import com.miz.alitheiasread.ui.components.coverHeightDp
import com.miz.alitheiasread.ui.components.coverWidthDp
import com.miz.alitheiasread.ui.theme.EmptyState
import com.miz.alitheiasread.ui.theme.ShelfWoodHighlight
import com.miz.alitheiasread.ui.theme.ShelfWoodMid
import com.miz.alitheiasread.ui.theme.ShelfWoodShadow
import com.miz.alitheiasread.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest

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
    var tagFilter by remember { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(LibrarySort.RECENT) }
    var sortMenu by remember { mutableStateOf(false) }
    val allTags = remember(allBooks) {
        allBooks.flatMap { parseTags(it.tags) }.distinct().sorted()
    }
    val filtering = query.isNotBlank() || statusFilter != null || showFavorites || tagFilter != null
    val continueReading = remember(allBooks, filtering) {
        if (filtering) emptyList() else allBooks
            .filter { it.status == BookStatus.READING }
            .sortedByDescending { it.progress }
    }
    val books = remember(allBooks, query, statusFilter, showFavorites, tagFilter, sort) {
        sortBooks(allBooks.filter { book ->
            (statusFilter == null || book.status == statusFilter) &&
                (!showFavorites || book.favorite) &&
                (tagFilter == null || tagFilter in parseTags(book.tags)) &&
                (query.isBlank() ||
                    book.title.contains(query, ignoreCase = true) ||
                    book.author.contains(query, ignoreCase = true))
        }, sort)
    }
    val summary = if (allBooks.isEmpty()) "Your shelf is empty" else librarySummary(allBooks)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Alitheia's Read", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAdd,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add book")
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search your library") },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.section)
            )
            Column(Modifier.padding(top = Spacing.section)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.screen),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.small)
                    ) {
                        FilterChip(
                            selected = statusFilter == null && !showFavorites && tagFilter == null,
                            onClick = {
                                statusFilter = null
                                showFavorites = false
                                tagFilter = null
                            },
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
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Sort")
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            LibrarySort.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label) },
                                    onClick = {
                                        sort = mode
                                        sortMenu = false
                                    },
                                    trailingIcon = {
                                        if (mode == sort) Icon(Icons.Filled.Check, contentDescription = null)
                                    }
                                )
                            }
                        }
                    }
                }
                if (allTags.isNotEmpty()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.small),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.small)
                    ) {
                        allTags.forEach { tag ->
                            FilterChip(
                                selected = tagFilter == tag,
                                onClick = { tagFilter = if (tagFilter == tag) null else tag },
                                label = { Text(tag) }
                            )
                        }
                    }
                }
            }
            if (continueReading.isNotEmpty()) {
                ContinueReading(continueReading, onOpenBook)
            }
            if (allBooks.isEmpty()) {
                EmptyShelf()
            } else {
                BookshelfGrid(books, onOpenBook, repository, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun EmptyShelf() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.screen),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Your shelf is empty", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Spacing.small))
        Text(
            "Add a book or search Open Library to get started.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ContinueReading(books: List<Book>, onOpen: (Long) -> Unit) {
    Column(Modifier.padding(top = Spacing.section)) {
        Text(
            "Continue reading",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.small)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = Spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(Spacing.small)
        ) {
            items(books, key = { it.id }) { book ->
                Row(
                    Modifier
                        .width(232.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { onOpen(book.id) }
                        .padding(Spacing.card),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BookCover(book, onClick = { onOpen(book.id) }, modifier = Modifier.height(88.dp))
                    Spacer(Modifier.width(Spacing.small))
                    Column(Modifier.weight(1f)) {
                        Text(
                            book.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            book.author,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(Spacing.small))
                        LinearProgressIndicator(
                            progress = { book.progress.coerceIn(0f, 1f) },
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "${(book.progress.coerceIn(0f, 1f) * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BookshelfGrid(
    books: List<Book>,
    onOpen: (Long) -> Unit,
    repository: BookRepository,
    modifier: Modifier = Modifier
) {
    if (books.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Filled.Search,
                title = "No books found",
                detail = "Try a different search, filter or tag."
            )
        }
        return
    }

    BoxWithConstraints(modifier) {
        val shelves = remember(books, maxWidth) {
            // The LazyColumn below pads Spacing.screen on each side; pack against that.
            chunkBooks(books, (maxWidth - Spacing.screen * 2).coerceAtLeast(0.dp))
        }
        val listState = rememberLazyListState()
        val currentShelves by rememberUpdatedState(shelves)
        val attempted = remember { mutableSetOf<Long>() }

        // Backfill missing covers once per book, sequentially, for on-screen books
        // only. collectLatest cancels the loop as soon as the shelf starts scrolling.
        LaunchedEffect(repository) {
            snapshotFlow {
                listState.isScrollInProgress to
                    listState.layoutInfo.visibleItemsInfo.map { it.index }
            }.collectLatest { (scrolling, indices) ->
                if (scrolling) return@collectLatest
                val visible = indices.flatMap { currentShelves.getOrNull(it).orEmpty() }
                for (book in visible) {
                    if (book.coverUrl != null || !attempted.add(book.id)) continue
                    // Already looked up once and found nothing: don't ask again next launch.
                    if (CoverLookupStore.wasLookedUp(book.id)) continue
                    val docs = try {
                        repository.search("${book.title} ${book.author}")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Temporary failure: leave unmarked so the next launch retries.
                        continue
                    }
                    val cover = docs.firstNotNullOfOrNull { it.coverUrl }
                    if (cover == null) {
                        CoverLookupStore.markLookedUp(book.id)
                        continue
                    }
                    // Re-read before writing so an in-flight rating/progress edit is not overwritten.
                    val current = repository.getBook(book.id) ?: continue
                    if (current.coverUrl != null) continue
                    repository.update(current.copy(coverUrl = cover))
                }
            }
        }

        LazyColumn(
            state = listState,
            // Bottom padding keeps the last shelf clear of the floating add button.
            contentPadding = PaddingValues(
                start = Spacing.screen,
                end = Spacing.screen,
                top = Spacing.section,
                bottom = 88.dp
            )
        ) {
            items(shelves) { shelf ->
                ShelfRow(shelf, onOpen)
            }
        }
    }
}

@Composable
private fun ShelfRow(shelf: List<Book>, onOpen: (Long) -> Unit) {
    val maxHeight = shelf.maxOf { coverHeightDp(it) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(maxHeight),
            verticalAlignment = Alignment.Bottom
        ) {
            shelf.forEach { book ->
                BookCover(
                    book = book,
                    onClick = { onOpen(book.id) },
                    modifier = Modifier.height(coverHeightDp(book))
                )
                Spacer(Modifier.width(10.dp))
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ShelfWoodHighlight,
                            ShelfWoodMid,
                            ShelfWoodShadow
                        )
                    ),
                    RoundedCornerShape(3.dp)
                )
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f))
            )
        }
        Spacer(Modifier.height(22.dp))
    }
}

private fun statusChips(): List<Pair<String, String>> = listOf(
    BookStatus.WANT to "Want",
    BookStatus.READING to "Reading",
    BookStatus.FINISHED to "Finished",
    BookStatus.DID_NOT_FINISH to "DNF"
)

private fun chunkBooks(books: List<Book>, maxWidthDp: Dp): List<List<Book>> {
    val max = maxWidthDp.value
    val gap = 10f
    val shelves = mutableListOf<List<Book>>()
    var current = mutableListOf<Book>()
    var width = 0f
    for (b in books) {
        val w = coverWidthDp(b).value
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
