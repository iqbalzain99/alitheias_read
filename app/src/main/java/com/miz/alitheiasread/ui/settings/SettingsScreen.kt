package com.miz.alitheiasread.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.ui.theme.AppCard
import com.miz.alitheiasread.ui.theme.SectionHeader
import com.miz.alitheiasread.ui.theme.Spacing
import com.miz.alitheiasread.ui.theme.ThemeMode
import com.miz.alitheiasread.ui.theme.ThemeStore
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MaxImportBytes = 20 * 1024 * 1024

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(repository: BookRepository, onBack: () -> Unit) {
    val mode by ThemeStore.mode.collectAsStateWithLifecycle()
    val goal by ReadingGoalStore.goal.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }
    var editingGoal by remember { mutableStateOf(false) }

    fun runOp(block: suspend () -> String) {
        if (busy) return
        busy = true
        status = null
        scope.launch {
            try {
                // Leaving the screen must not truncate a file that is being written.
                status = withContext(NonCancellable) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Failed: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = false
            }
        }
    }

    val exportCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) runOp {
            val books = repository.allBooks.first()
            val csv = withContext(Dispatchers.Default) { booksToCsv(books) }
            withContext(Dispatchers.IO) { writeText(context, uri, csv) }
            "Exported ${books.size} books"
        }
    }

    val importCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) runOp {
            val existing = repository.allBooks.first()
            val text = withContext(Dispatchers.IO) { readText(context, uri) }
            val result = withContext(Dispatchers.Default) { parseCsv(text, existing) }
            result.books.forEach { repository.add(it) }
            "Imported ${result.books.size}, skipped ${result.skipped} duplicates"
        }
    }

    val backupJson = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) runOp {
            val books = repository.allBooks.first()
            val sessions = repository.allSessions.first()
            val memos = withContext(Dispatchers.IO) {
                books.flatMap { repository.observeMemos(it.id).first() }
            }
            val text = withContext(Dispatchers.Default) { BackupJson.encode(books, sessions, memos) }
            withContext(Dispatchers.IO) { writeText(context, uri, text) }
            "Backed up ${books.size} books and ${sessions.size} sessions"
        }
    }

    val restoreJson = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestore = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.headlineMedium) },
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
                .padding(Spacing.screen)
        ) {
            SectionHeader("Appearance")
            Spacer(Modifier.height(Spacing.small))
            AppCard {
                listOf(
                    ThemeMode.SYSTEM to "Follow system",
                    ThemeMode.LIGHT to "Light",
                    ThemeMode.DARK to "Dark"
                ).forEach { (m, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { ThemeStore.set(m) }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = Spacing.card, vertical = Spacing.item),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        RadioButton(selected = mode == m, onClick = { ThemeStore.set(m) })
                    }
                }
            }

            SectionHeader("Reading", Modifier.padding(top = Spacing.section))
            Spacer(Modifier.height(Spacing.small))
            AppCard {
                DataRow(
                    "Yearly goal: ${if (goal == 0) "off" else "$goal books"}",
                    enabled = true
                ) { editingGoal = true }
            }

            SectionHeader("Data", Modifier.padding(top = Spacing.section))
            Spacer(Modifier.height(Spacing.small))
            AppCard {
                DataRow("Export CSV", enabled = !busy) {
                    exportCsv.launch("alitheias-read-books.csv")
                }
                DataRow("Import CSV", enabled = !busy) {
                    importCsv.launch(
                        arrayOf(
                            "text/csv",
                            "text/comma-separated-values",
                            "text/plain",
                            "application/vnd.ms-excel"
                        )
                    )
                }
                DataRow("Back up (JSON)", enabled = !busy) {
                    backupJson.launch("alitheias-read-backup.json")
                }
                DataRow("Restore from backup", enabled = !busy) {
                    restoreJson.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
                if (busy) {
                    Text(
                        "Working...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.small)
                    )
                } else {
                    status?.let { text ->
                        Text(
                            text,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (text.startsWith("Failed")) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(top = Spacing.small)
                        )
                    }
                }
            }

            SectionHeader("About", Modifier.padding(top = Spacing.section))
            Spacer(Modifier.height(Spacing.small))
            AppCard {
                Text(
                    "Alitheia's Read\nVersion " + runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull().orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Cat animation: “Reading Cat” by JuanMakes (LottieFiles), Lottie Simple License.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.small)
                )
                Text(
                    "Backup & sync to Google Drive is coming in a future update.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.small)
                )
            }
        }
    }

    val restoreUri = pendingRestore
    if (restoreUri != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore from backup?") },
            text = {
                Text(
                    "This replaces all current library data: every book, reading session and memo " +
                        "will be deleted before the backup is imported."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestore = null
                        runOp { restoreFrom(context, restoreUri, repository) }
                    }
                ) { Text("Replace") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("Cancel") }
            }
        )
    }

    if (editingGoal) {
        AlertDialog(
            onDismissRequest = { editingGoal = false },
            title = { Text("Yearly reading goal") },
            text = {
                Column {
                    listOf(
                        0 to "Off",
                        12 to "One a month",
                        24 to "Two a month",
                        52 to "One a week"
                    ).forEach { (value, label) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    ReadingGoalStore.set(value)
                                    editingGoal = false
                                }
                                .padding(vertical = Spacing.small),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = goal == value,
                                onClick = {
                                    ReadingGoalStore.set(value)
                                    editingGoal = false
                                }
                            )
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingGoal = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun DataRow(label: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = Spacing.card, vertical = Spacing.item),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            },
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun readText(context: Context, uri: Uri): String {
    val stream = try {
        context.contentResolver.openInputStream(uri)
    } catch (e: Exception) {
        // Some document providers throw NPE instead of IOException; keep the cause visible.
        throw IOException("Could not open the file (${e.javaClass.simpleName})", e)
    } ?: throw IOException("Could not open the selected file")
    stream.use { input ->
        val buffer = ByteArray(MaxImportBytes + 1)
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read <= 0) break
            total += read
        }
        if (total > MaxImportBytes) throw IOException("File is too large (max 20 MB)")
        return String(buffer, 0, total, Charsets.UTF_8)
    }
}

private fun writeText(context: Context, uri: Uri, text: String) {
    val stream = context.contentResolver.openOutputStream(uri, "wt")
        ?: throw IOException("Could not open the selected file")
    stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
}

private suspend fun restoreFrom(context: Context, uri: Uri, repository: BookRepository): String {
    val text = withContext(Dispatchers.IO) { readText(context, uri) }
    val backup = withContext(Dispatchers.Default) { BackupJson.decode(text) }
    require(backup.formatVersion == 1) { "Unsupported backup version ${backup.formatVersion}" }
    require(backup.books.isNotEmpty()) { "This backup file contains no books - nothing was changed." }
    require(backup.books.any { it.title.isNotBlank() }) {
        "This file does not look like an Alitheia's Read backup - nothing was changed."
    }

    // One transaction: if anything throws, the previous library comes back on its own.
    val restored = withContext(NonCancellable) {
        repository.inTransaction { applyBackup(backup, repository) }
    }
    return "Restored $restored books"
}

/** Wipes the library, inserts [backup] and remaps session/memo book ids. */
private suspend fun applyBackup(backup: Backup, repository: BookRepository): Int {
    val idMap = mutableMapOf<Long, Long>()
    var restored = 0
    repository.allBooks.first().forEach { repository.delete(it) }
    backup.books.forEach { dto ->
        idMap[dto.id] = repository.add(dto.toBook().copy(id = 0))
        restored++
    }
    backup.sessions.forEach { dto ->
        val bookId = idMap[dto.bookId] ?: return@forEach
        repository.addSession(dto.toSession().copy(id = 0, bookId = bookId))
    }
    backup.memos.forEach { dto ->
        val bookId = idMap[dto.bookId] ?: return@forEach
        repository.addMemo(dto.toMemo().copy(id = 0, bookId = bookId))
    }
    // addSession increments totalReadingTimeMs, so restore the backed-up total.
    backup.books.forEach { dto ->
        val bookId = idMap[dto.id] ?: return@forEach
        val book = repository.getBook(bookId) ?: return@forEach
        if (book.totalReadingTimeMs != dto.totalReadingTimeMs) {
            repository.update(book.copy(totalReadingTimeMs = dto.totalReadingTimeMs))
        }
    }
    return restored
}
