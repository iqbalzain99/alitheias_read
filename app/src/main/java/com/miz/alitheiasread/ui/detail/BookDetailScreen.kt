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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.BookStatus
import com.miz.alitheiasread.data.Memo
import com.miz.alitheiasread.data.formatAggregatePace
import com.miz.alitheiasread.data.formatPace
import com.miz.alitheiasread.data.normalizeTags
import com.miz.alitheiasread.data.parseTags
import com.miz.alitheiasread.data.projectedFinishDate
import com.miz.alitheiasread.ui.components.RatingStars
import com.miz.alitheiasread.ui.components.formatDate
import com.miz.alitheiasread.ui.components.formatDateTime
import com.miz.alitheiasread.ui.components.formatDuration
import com.miz.alitheiasread.ui.theme.AccentRed
import com.miz.alitheiasread.ui.theme.AppCard
import com.miz.alitheiasread.ui.theme.EmptyState
import com.miz.alitheiasread.ui.theme.SectionHeader
import com.miz.alitheiasread.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId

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
                title = {
                    Text(
                        b.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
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
                .padding(horizontal = Spacing.screen)
                .padding(top = Spacing.screen, bottom = Spacing.section)
        ) {
            if (readable) {
                Button(
                    onClick = onRead,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text(if (b.progress > 0f) "Continue reading" else "Read")
                }
                Spacer(Modifier.height(Spacing.section))
            }

            AppCard {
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
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            b.title.take(1).uppercase(),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(Spacing.item))
                Text(b.title, style = MaterialTheme.typography.titleLarge)
                Text(
                    b.author,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val details = listOfNotNull(
                    b.pageCount.takeIf { it > 0 }?.let { "$it pages" },
                    b.isbn?.takeIf { it.isNotBlank() }
                )
                if (details.isNotEmpty()) {
                    Text(
                        details.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                refreshMessage?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.height(Spacing.small))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.small)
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
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { scope.launch { repository.update(b.copy(favorite = !b.favorite)) } }
                    ) {
                        Icon(
                            Icons.Filled.Favorite,
                            contentDescription = "Favorite",
                            tint = if (b.favorite) AccentRed else MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacing.section))

            AppCard {
                SectionHeader("Progress")
                Text(
                    progressLabel(b.progress, b.pageCount),
                    style = MaterialTheme.typography.bodyMedium
                )
                formatAggregatePace(sessions)?.let { pace ->
                    Text(
                        "Average pace: $pace pages/min",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                projectedFinishDate(b, sessions, System.currentTimeMillis())?.let { date ->
                    Text(
                        "At your recent pace: done by ${formatDate(date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!readable) {
                    Slider(
                        value = b.progress,
                        onValueChange = { p ->
                            scope.launch { repository.update(b.copy(progress = p, position = (p * b.pageCount).toInt())) }
                        }
                    )
                    Spacer(Modifier.height(Spacing.small))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Reading time: ${formatDuration(b.totalReadingTimeMs)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(onClick = onTimer) { Text("Log session") }
                }

                val readDates = listOfNotNull(
                    b.startedAt?.let { "Started ${formatDate(it)}" },
                    b.finishedAt?.let { "Finished ${formatDate(it)}" }
                )
                if (readDates.isNotEmpty()) {
                    Spacer(Modifier.height(Spacing.small))
                    Text(
                        readDates.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(Spacing.section))

            AppCard {
                SectionHeader("Rating")
                RatingStars(b.rating) { r ->
                    scope.launch { repository.update(b.copy(rating = r)) }
                }
                Spacer(Modifier.height(Spacing.small))
                DetailField(
                    value = review,
                    onValueChange = { review = it },
                    label = "Review",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(Spacing.section))

            AppCard {
                SectionHeader("Notes")
                DetailField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Notes",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(Spacing.section))

            AppCard {
                SectionHeader("Tags")
                val currentTags = parseTags(tagsText)
                if (currentTags.isNotEmpty()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.small)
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
                    Spacer(Modifier.height(Spacing.small))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.small)
                ) {
                    DetailField(
                        value = tagInput,
                        onValueChange = { tagInput = it },
                        label = "Add tag",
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
            }

            Spacer(Modifier.height(Spacing.section))

            AppCard {
                SectionHeader("Reading log")
                if (sessions.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.DateRange,
                        title = "No sessions yet",
                        detail = "Log a session from the timer and it shows up here."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        sessions.forEach { s ->
                            val meta = buildList {
                                if (s.pagesRead > 0) add("${s.pagesRead} pages")
                                if (s.durationMs > 0L) add(formatDuration(s.durationMs))
                                formatPace(s.pagesRead, s.durationMs)?.let { add("$it pages/min") }
                            }
                            Column {
                                Text(
                                    formatDateTime(s.startedAtMs),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (meta.isNotEmpty()) {
                                    Text(
                                        meta.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(Spacing.section))

            AppCard {
                SectionHeader("Memos") {
                    TextButton(onClick = { showMemoDialog = true }) { Text("Add") }
                }
                Spacer(Modifier.height(Spacing.small))
                if (memos.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.Edit,
                        title = "No memos yet",
                        detail = "Add a memo to keep a thought next to this book."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        memos.forEach { memo ->
                            MemoRow(memo, onDelete = { scope.launch { repository.deleteMemo(memo) } })
                        }
                    }
                }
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
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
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
private fun DetailField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    )
}

@Composable
private fun MemoRow(memo: Memo, onDelete: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(Spacing.card), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(memo.text, style = MaterialTheme.typography.bodyMedium)
                Text(
                    formatDateTime(memo.createdAtMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete memo")
            }
        }
    }
}

private fun statusChips(): List<Pair<String, String>> = listOf(
    BookStatus.WANT to "Want to read",
    BookStatus.READING to "Reading",
    BookStatus.FINISHED to "Finished",
    BookStatus.DID_NOT_FINISH to "DNF"
)

private fun progressLabel(progress: Float, pageCount: Int): String {
    val pct = (progress * 100).toInt()
    // A started book is never "0%" / "page 0": the reader's pages are finer than
    // the printed page count, so both floors can land on zero.
    val pctLabel = if (progress > 0f && pct == 0) "<1" else "$pct"
    if (pageCount <= 0) return "Progress: $pctLabel%"
    val page = (progress * pageCount).toInt().coerceIn(if (progress > 0f) 1 else 0, pageCount)
    return "Progress: $pctLabel% · page $page of $pageCount"
}
