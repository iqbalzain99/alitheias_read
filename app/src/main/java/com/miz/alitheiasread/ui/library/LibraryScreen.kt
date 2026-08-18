package com.miz.alitheiasread.ui.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.BookSource
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(repository: BookRepository, onOpenBook: (Long) -> Unit) {
    val books by repository.allBooks.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var showAddDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var manualTitle by remember { mutableStateOf("") }
    var manualAuthor by remember { mutableStateOf("") }
    var manualPages by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                if (!importBook(context, repository, uri)) {
                    Toast.makeText(context, "Only PDF or text files", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Library") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add book")
            }
        }
    ) { padding ->
        BookshelfGrid(books, onOpenBook, Modifier.padding(padding))
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add a book") },
            text = { Text("Import a file, or track a physical book you're reading.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        importLauncher.launch(arrayOf("application/pdf", "text/plain", "*/*"))
                    }
                ) { Text("Import file") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        showManualDialog = true
                    }
                ) { Text("Add manually") }
            }
        )
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("Add physical book") },
            text = {
                Column {
                    OutlinedTextField(manualTitle, { manualTitle = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(manualAuthor, { manualAuthor = it }, label = { Text("Author") }, singleLine = true)
                    OutlinedTextField(
                        manualPages,
                        { manualPages = it },
                        label = { Text("Pages (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (manualTitle.isNotBlank()) {
                            scope.launch {
                                repository.add(
                                    Book(
                                        title = manualTitle.trim(),
                                        author = manualAuthor.trim().ifBlank { "Unknown" },
                                        source = BookSource.MANUAL,
                                        format = BookFormat.NONE,
                                        pageCount = manualPages.toIntOrNull() ?: 0
                                    )
                                )
                            }
                            manualTitle = ""
                            manualAuthor = ""
                            manualPages = ""
                            showManualDialog = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(repository: BookRepository, onOpenBook: (Long) -> Unit) {
    val books by repository.favorites.collectAsStateWithLifecycle(emptyList())
    Scaffold(
        topBar = { TopAppBar(title = { Text("Favorites") }) }
    ) { padding ->
        BookshelfGrid(books, onOpenBook, Modifier.padding(padding))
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
                "No books yet",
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
                    Brush.verticalGradient(listOf(Color(0xFFE8E8E8), Color(0xFFCFC9BD))),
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
                .width(spineHeightDp(book) - 12.dp)
                .height(spineWidthDp(book))
                .rotate(-90f),
            contentAlignment = Alignment.Center
        ) {
            Text(
                book.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}

// ponytail: deterministic color per book, no Palette dep; upgrade to cover
// dominant-color extraction if spines should match each cover.
private val SpinePalette = listOf(
    Color(0xFF7B3F2E), Color(0xFF2E4A62), Color(0xFF3F5A36), Color(0xFF5A2E4A),
    Color(0xFF2E5A5A), Color(0xFF6B2E2E), Color(0xFF4A4A6E), Color(0xFF7A6A2E)
)

private fun spineColor(book: Book): Color =
    SpinePalette[(book.id % SpinePalette.size).toInt()]

private fun spineWidthDp(book: Book): Dp {
    val seed = if (book.pageCount > 0) book.pageCount else (book.id % 997L).toInt()
    return (24 + (seed % 41)).dp
}

private fun spineHeightDp(book: Book): Dp {
    val seed = if (book.pageCount > 0) book.pageCount else (book.id % 991L).toInt()
    return (120 + (seed % 61)).dp
}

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

private suspend fun importBook(context: Context, repository: BookRepository, uri: Uri): Boolean {
    val displayName = queryDisplayName(context, uri) ?: "Untitled"
    val title = displayName.substringBeforeLast('.')
    val ext = displayName.substringAfterLast('.', "").lowercase()
    val format = when (ext) {
        "pdf" -> BookFormat.PDF
        "txt", "md", "html", "htm" -> BookFormat.TXT
        else -> null
    } ?: return false

    try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: SecurityException) {
    }

    repository.add(
        Book(
            title = title.ifBlank { "Untitled" },
            author = "Unknown",
            source = BookSource.DEVICE,
            fileUri = uri.toString(),
            format = format
        )
    )
    return true
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    val cursor = context.contentResolver.query(uri, null, null, null, null) ?: return null
    cursor.use {
        val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameIndex >= 0 && it.moveToFirst()) return it.getString(nameIndex)
    }
    return null
}
