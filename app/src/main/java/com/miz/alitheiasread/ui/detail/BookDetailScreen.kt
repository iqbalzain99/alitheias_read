package com.miz.alitheiasread.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.BookStatus
import com.miz.alitheiasread.data.Memo
import com.miz.alitheiasread.data.ReadingSession
import com.miz.alitheiasread.data.normalizeTags
import com.miz.alitheiasread.data.parseTags
import com.miz.alitheiasread.ui.components.RatingStars
import com.miz.alitheiasread.ui.components.formatDate
import com.miz.alitheiasread.ui.components.formatDateTime
import com.miz.alitheiasread.ui.components.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    repository: BookRepository,
    bookId: Long,
    onBack: () -> Unit,
    onRead: () -> Unit,
    onTimer: () -> Unit
) {
    val book by repository.observeBook(bookId).collectAsStateWithLifecycle(initialValue = null)
    val sessions by repository.observeSessions(bookId).collectAsStateWithLifecycle(emptyList())
    val memos by repository.observeMemos(bookId).collectAsStateWithLifecycle(emptyList())

    val scope = rememberCoroutineScope()
    var showDelete by remember { mutableStateOf(false) }
    // Keyed on the loaded book so the null first frame cannot wipe stored text.
    var note by remember(book?.id) { mutableStateOf(book?.note ?: "") }
    var review by remember(book?.id) { mutableStateOf(book?.review ?: "") }
    var tagsText by remember(book?.id) { mutableStateOf(book?.tags ?: "") }
    var tagInput by remember { mutableStateOf("") }
    var showMemoDialog by remember { mutableStateOf(false) }
    var memoText by remember { mutableStateOf("") }
    var refreshing by remember { mutableStateOf(false) }
    var refreshMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(note, bookId) {
        val b = book ?: return@LaunchedEffect
        if (note == b.note) return@LaunchedEffect
        delay(500)
        repository.saveNote(bookId, note)
    }
    LaunchedEffect(review, bookId) {
        val b = book ?: return@LaunchedEffect
        if (review == b.review) return@LaunchedEffect
        delay(500)
        repository.saveReview(bookId, review)
    }
    // onDispose is remembered from the first frame, so it must not capture the
    // keyed delegates (they are still "" until the book arrives): read the latest
    // text through stable holders instead.
    val currentNote by rememberUpdatedState(note)
    val currentReview by rememberUpdatedState(review)
    // Debounce must not eat the last keystrokes when the screen goes away.
    DisposableEffect(bookId) {
        onDispose {
            val b = book ?: return@onDispose
            if (currentNote != b.note) repository.saveNote(bookId, currentNote)
            if (currentReview != b.review) repository.saveReview(bookId, currentReview)
        }
    }

    val b = book
    if (b == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val readable = b.readUrl != null || b.fileUri != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(b.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (refreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(12.dp).size(24.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(
                            onClick = {
                                refreshing = true
                                refreshMessage = null
                                scope.launch {
                                    val updated = runCatching { repository.updateMetadata(b) }
                                        .getOrDefault(false)
                                    refreshMessage = if (updated) "Details updated" else "No metadata found"
                                    refreshing = false
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh details")
                        }
                    }
                    IconButton(onClick = { showDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete")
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
                .padding(16.dp)
        ) {
            if (b.coverUrl != null) {
                AsyncImage(
                    model = b.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        b.title.take(1).uppercase(),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(b.title, style = MaterialTheme.typography.titleLarge)
            Text(
                b.author,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            refreshMessage?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                statusChips().forEach { (status, label) ->
                    FilterChip(
                        selected = b.status == status,
                        onClick = {
                            scope.launch {
                                val now = System.currentTimeMillis()
                                repository.update(
                                    b.copy(
                                        status = status,
                                        startedAt = if (status == BookStatus.READING) b.startedAt ?: now else b.startedAt,
                                        finishedAt = when (status) {
                                            BookStatus.FINISHED -> b.finishedAt ?: now
                                            BookStatus.DID_NOT_FINISH -> null
                                            else -> b.finishedAt
                                        }
                                    )
                                )
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                RatingStars(b.rating) { r ->
                    scope.launch { repository.update(b.copy(rating = r)) }
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { scope.launch { repository.update(b.copy(favorite = !b.favorite)) } }
                ) {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = "Favorite",
                        tint = if (b.favorite) Color(0xFFE53935) else MaterialTheme.colorScheme.outline
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = review,
                onValueChange = { review = it },
                label = { Text("Review") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Text("Tags", style = MaterialTheme.typography.titleSmall)
            val currentTags = parseTags(tagsText)
            if (currentTags.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currentTags.forEach { tag ->
                        InputChip(
                            selected = false,
                            onClick = {
                                val updated = (parseTags(tagsText) - tag).joinToString(",")
                                tagsText = updated
                                repository.saveTags(bookId, updated)
                            },
                            label = { Text(tag) },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove $tag",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text("Add tag") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        val updated = normalizeTags(
                            (parseTags(tagsText) + tagInput).joinToString(",")
                        )
                        tagsText = updated
                        tagInput = ""
                        repository.saveTags(bookId, updated)
                    },
                    enabled = tagInput.isNotBlank()
                ) { Text("Add") }
            }

            if (!readable) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Progress: ${(b.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = b.progress,
                    onValueChange = { p ->
                        scope.launch { repository.update(b.copy(progress = p, position = (p * b.pageCount).toInt())) }
                    }
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Reading time: ${formatDuration(b.totalReadingTimeMs)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = onTimer) { Text("Log session") }
            }

            val readDates = listOfNotNull(
                b.startedAt?.let { "Started ${formatDate(it)}" },
                b.finishedAt?.let { "Finished ${formatDate(it)}" }
            )
            if (readDates.isNotEmpty()) {
                Text(
                    readDates.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (readable) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onRead, modifier = Modifier.fillMaxWidth()) {
                    Text(if (b.progress > 0f) "Resume reading" else "Read")
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("Reading log", style = MaterialTheme.typography.titleMedium)
            if (sessions.isEmpty()) {
                Text(
                    "No sessions yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                sessions.forEach { s ->
                    Text(
                        "${formatDateTime(s.startedAtMs)} · ${formatDuration(s.durationMs)}" +
                            if (s.pagesRead > 0) " · ${s.pagesRead} pages" else "",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Memos", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = { showMemoDialog = true }) { Text("Add") }
            }
            memos.forEach { memo ->
                MemoRow(memo, onDelete = { scope.launch { repository.deleteMemo(memo) } })
            }
        }
    }

    if (showMemoDialog) {
        AlertDialog(
            onDismissRequest = { showMemoDialog = false },
            title = { Text("Add memo") },
            text = {
                OutlinedTextField(
                    value = memoText,
                    onValueChange = { memoText = it },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val text = memoText.trim()
                        if (text.isNotBlank()) {
                            // Capture before clearing: the coroutine would otherwise read "".
                            scope.launch { repository.addMemo(Memo(bookId = bookId, text = text)) }
                            memoText = ""
                            showMemoDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showMemoDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete book?") },
            text = { Text("This removes it from your library.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDelete = false
                        scope.launch {
                            repository.delete(b)
                            onBack()
                        }
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MemoRow(memo: Memo, onDelete: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(memo.text, style = MaterialTheme.typography.bodyMedium)
            Text(
                formatDateTime(memo.createdAtMs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete memo")
        }
    }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
}

private fun statusChips(): List<Pair<String, String>> = listOf(
    BookStatus.WANT to "Want to read",
    BookStatus.READING to "Reading",
    BookStatus.FINISHED to "Finished",
    BookStatus.DID_NOT_FINISH to "DNF"
)
