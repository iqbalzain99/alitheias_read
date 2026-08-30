package com.miz.alitheiasread.ui.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.ReadingSession
import com.miz.alitheiasread.ui.components.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(
    repository: BookRepository,
    bookId: Long,
    onBack: () -> Unit
) {
    val book by repository.observeBook(bookId).collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()

    var running by remember { mutableStateOf(false) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var showSave by remember { mutableStateOf(false) }
    var pagesText by remember { mutableStateOf("") }

    LaunchedEffect(running) {
        while (running) {
            delay(1000)
            elapsedMs = System.currentTimeMillis() - startedAt
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(book?.title ?: "Timer") },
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
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            Text(formatHms(elapsedMs), style = MaterialTheme.typography.displayLarge)
            Text(
                if (running) "Reading..." else if (elapsedMs > 0) "Paused" else "Ready",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                when {
                    running -> OutlinedButton(onClick = { running = false }) { Text("Pause") }
                    elapsedMs > 0 -> {
                        OutlinedButton(
                            onClick = {
                                startedAt = System.currentTimeMillis() - elapsedMs
                                running = true
                            }
                        ) { Text("Resume") }
                        Button(onClick = { showSave = true }) { Text("Done") }
                    }
                    else -> Button(onClick = { startedAt = System.currentTimeMillis(); running = true }) { Text("Start") }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (showSave) {
        AlertDialog(
            onDismissRequest = { showSave = false },
            title = { Text("Save reading session") },
            text = {
                Column {
                    Text("Read time: ${formatDuration(elapsedMs)}")
                    OutlinedTextField(
                        value = pagesText,
                        onValueChange = { pagesText = it },
                        label = { Text("Pages read") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            repository.addSession(
                                ReadingSession(
                                    bookId = bookId,
                                    startedAtMs = startedAt,
                                    durationMs = elapsedMs,
                                    pagesRead = pagesText.toIntOrNull() ?: 0
                                )
                            )
                        }
                        showSave = false
                        onBack()
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSave = false }) { Text("Cancel") }
            }
        )
    }
}

private fun formatHms(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}
