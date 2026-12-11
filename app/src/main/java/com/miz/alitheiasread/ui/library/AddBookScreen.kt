package com.miz.alitheiasread.ui.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.BookSource
import com.miz.alitheiasread.network.OpenLibraryDoc
import com.miz.alitheiasread.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBookScreen(
    repository: BookRepository,
    onBack: () -> Unit,
    onAdded: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<OpenLibraryDoc>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var pages by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importBook(context, repository, uri)?.let {
                    Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add a book", style = MaterialTheme.typography.headlineMedium) },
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
                .padding(horizontal = Spacing.screen, vertical = Spacing.card)
        ) {
            Surface(
                onClick = { importLauncher.launch(arrayOf("application/pdf", "text/plain", "*/*")) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(Spacing.card)) {
                    Text(
                        "Import file from device",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "TXT, MD, HTML or PDF",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FilledField(
                value = query,
                onValueChange = { query = it },
                label = "Search online",
                placeholder = "Title, author, or ISBN",
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                modifier = Modifier.padding(top = Spacing.section)
            )
            Text(
                "Tip: type an ISBN (10 or 13 digits) to find one exact edition.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.gap)
            )
            Button(
                onClick = {
                    scope.launch {
                        searching = true
                        searched = true
                        searchError = null
                        try {
                            results = repository.search(query)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            results = emptyList()
                            searchError = "Couldn't reach Open Library. Check your connection."
                        }
                        searching = false
                    }
                },
                enabled = query.isNotBlank() && !searching,
                modifier = Modifier.padding(top = Spacing.card)
            ) { Text("Search") }

            if (searching) {
                CircularProgressIndicator(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(Spacing.section)
                )
            } else if (results.isNotEmpty()) {
                Text(
                    "Open Library results",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = Spacing.section)
                )
                results.forEach { doc ->
                    SearchResultRow(
                        doc = doc,
                        onAdd = {
                            scope.launch { onAdded(repository.add(repository.toLibraryBook(doc))) }
                        }
                    )
                }
            } else if (searchError != null) {
                Text(
                    searchError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = Spacing.card)
                )
            } else if (searched && query.isNotBlank()) {
                Text(
                    "No results. Try a different title, or add it manually below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.card)
                )
            }

            Text(
                "Or add manually",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = Spacing.section)
            )
            FilledField(
                value = title,
                onValueChange = { title = it },
                label = "Title",
                modifier = Modifier.padding(top = Spacing.card)
            )
            FilledField(
                value = author,
                onValueChange = { author = it },
                label = "Author",
                modifier = Modifier.padding(top = Spacing.gap)
            )
            FilledField(
                value = pages,
                onValueChange = { pages = it },
                label = "Pages (optional)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.padding(top = Spacing.gap)
            )
            Button(
                onClick = {
                    scope.launch {
                        onAdded(
                            repository.add(
                                Book(
                                    title = title.trim(),
                                    author = author.trim().ifBlank { "Unknown" },
                                    source = BookSource.MANUAL,
                                    format = BookFormat.NONE,
                                    pageCount = pages.toIntOrNull() ?: 0
                                )
                            )
                        )
                    }
                },
                enabled = title.isNotBlank(),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.card)
                    .heightIn(min = Spacing.touch)
            ) { Text("Add") }
        }
    }
}

/** Filled tonal field: reads calmer than an outlined one on a scrolling form. */
@Composable
private fun FilledField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        leadingIcon = leadingIcon,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedBorderColor = MaterialTheme.colorScheme.primary
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun SearchResultRow(doc: OpenLibraryDoc, onAdd: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.gap)
    ) {
        Row(
            Modifier.padding(Spacing.card),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (doc.coverUrl != null) {
                AsyncImage(
                    model = doc.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
            } else {
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = Spacing.card)
            ) {
                Text(
                    doc.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    doc.author,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                doc.editionLine?.let {
                    Text(
                        it,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FilledTonalButton(onClick = onAdd) { Text("+ Add") }
        }
    }
}

private suspend fun importBook(context: Context, repository: BookRepository, uri: Uri): String? {
    val displayName = queryDisplayName(context, uri) ?: "Untitled"
    val title = displayName.substringBeforeLast('.')
    val ext = displayName.substringAfterLast('.', "").lowercase()
    val format = when (ext) {
        "pdf" -> BookFormat.PDF
        "txt", "md", "html", "htm" -> BookFormat.TXT
        else -> return "Only PDF or text files can be imported"
    }

    // Copy into app storage: a SAF grant can expire and some providers refuse reads later.
    val dir = File(context.filesDir, "books").apply { mkdirs() }
    val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val dest = File(dir, "${System.currentTimeMillis()}-$safeName")
    try {
        withContext(Dispatchers.IO) {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Could not open the selected file")
            input.use { src -> dest.outputStream().use { src.copyTo(it) } }
        }
    } catch (e: Exception) {
        dest.delete()
        return "Couldn't copy the file: ${e.message ?: e.javaClass.simpleName}"
    }
    if (dest.length() == 0L) {
        dest.delete()
        return "The selected file is empty"
    }

    repository.add(
        Book(
            title = title.ifBlank { "Untitled" },
            author = "Unknown",
            source = BookSource.DEVICE,
            fileUri = Uri.fromFile(dest).toString(),
            format = format
        )
    )
    return null
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    val cursor = context.contentResolver.query(uri, null, null, null, null) ?: return null
    cursor.use {
        val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameIndex >= 0 && it.moveToFirst()) return it.getString(nameIndex)
    }
    return null
}
