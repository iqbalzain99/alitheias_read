package com.miz.alitheiasread.ui.timer

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.miz.alitheiasread.R
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.ReadingSession
import com.miz.alitheiasread.data.advancedProgress
import com.miz.alitheiasread.data.formatPace
import com.miz.alitheiasread.ui.components.formatDuration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** Wall-clock elapsed time for a paused/accumulated session plus the current run segment. */
fun elapsedMs(accumulatedMs: Long, runStartedAt: Long, now: Long, running: Boolean): Long =
    if (running) accumulatedMs + (now - runStartedAt).coerceAtLeast(0L) else accumulatedMs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(
    repository: BookRepository,
    bookId: Long,
    onBack: () -> Unit
) {
    val book by repository.observeBook(bookId).collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()

    var running by rememberSaveable { mutableStateOf(false) }
    var accumulatedMs by rememberSaveable { mutableLongStateOf(0L) }
    var runStartedAt by rememberSaveable { mutableLongStateOf(0L) }
    var sessionStartedAt by rememberSaveable { mutableLongStateOf(0L) }
    var pagesText by rememberSaveable { mutableStateOf("") }
    var showSave by rememberSaveable { mutableStateOf(false) }
    var showLeave by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    // Last observed wall clock, saved so a process kill cannot inflate the session.
    var lastTickMs by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }

    // Only runs while the timer does; cancelled when paused or when this screen leaves.
    LaunchedEffect(running) {
        while (running) {
            lastTickMs = System.currentTimeMillis()
            delay(1000)
        }
    }
    // After process death the clock jumped; rebase the run start so the dead time is not counted.
    LaunchedEffect(Unit) {
        if (running) {
            val now = System.currentTimeMillis()
            val alive = (lastTickMs - runStartedAt).coerceAtLeast(0L)
            runStartedAt = now - alive
            lastTickMs = now
        }
    }

    val elapsed = elapsedMs(accumulatedMs, runStartedAt, lastTickMs, running)
    val hasSession = running || accumulatedMs > 0

    fun pause() {
        accumulatedMs = elapsedMs(accumulatedMs, runStartedAt, System.currentTimeMillis(), true)
        running = false
    }

    fun start() {
        val now = System.currentTimeMillis()
        if (sessionStartedAt == 0L) sessionStartedAt = now
        runStartedAt = now
        running = true
    }

    fun leave() {
        if (saving) return
        if (hasSession) showLeave = true else onBack()
    }

    BackHandler(enabled = saving) { }
    BackHandler(enabled = !saving && !showSave && !showLeave && hasSession) { showLeave = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(book?.title ?: "Timer") },
                navigationIcon = {
                    IconButton(onClick = { leave() }, enabled = !saving) {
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
            ReadingCat(reading = running)
            Text(formatHms(elapsed), style = MaterialTheme.typography.displayLarge)
            Text(
                if (running) "Reading..." else if (elapsed > 0) "Paused" else "Ready",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                when {
                    running -> OutlinedButton(onClick = { pause() }) { Text("Pause") }
                    accumulatedMs > 0 -> {
                        OutlinedButton(onClick = { start() }) { Text("Resume") }
                        Button(onClick = { saveFailed = false; showSave = true }) { Text("Done") }
                    }
                    else -> Button(onClick = { start() }) { Text("Start") }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (showSave) {
        AlertDialog(
            onDismissRequest = { if (!saving) showSave = false },
            title = { Text("Save reading session") },
            text = {
                Column {
                    Text("Read time: ${formatDuration(accumulatedMs)}")
                    OutlinedTextField(
                        value = pagesText,
                        onValueChange = { pagesText = it.filter { c -> c.isDigit() } },
                        label = { Text("Pages read") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    val enteredPages = pagesText.toIntOrNull() ?: 0
                    formatPace(enteredPages, accumulatedMs)?.let { pace ->
                        Text(
                            "≈ $pace pages/min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    book?.let { b ->
                        if (enteredPages > 0 && b.pageCount > 0) {
                            val reached = (advancedProgress(b.progress, enteredPages, b.pageCount) * 100).toInt()
                            Text(
                                "will reach $reached%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (saveFailed) {
                        Text(
                            "Couldn't save the session. Try again.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        saveFailed = false
                        scope.launch {
                            try {
                                repository.logSession(
                                    ReadingSession(
                                        bookId = bookId,
                                        startedAtMs = sessionStartedAt,
                                        durationMs = accumulatedMs,
                                        pagesRead = pagesText.toIntOrNull() ?: 0
                                    )
                                )
                                showSave = false
                                onBack()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                saving = false
                                saveFailed = true
                            }
                        }
                    }
                ) { Text(if (saving) "Saving..." else "Save") }
            },
            dismissButton = {
                TextButton(onClick = { if (!saving) showSave = false }) { Text("Cancel") }
            }
        )
    }

    if (showLeave) {
        AlertDialog(
            onDismissRequest = { showLeave = false },
            title = { Text("Leave without saving?") },
            text = { Text("You have unsaved reading time.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeave = false
                        if (running) pause()
                        saveFailed = false
                        showSave = true
                    }
                ) { Text("Save session") }
            },
            dismissButton = {
                TextButton(onClick = { showLeave = false; onBack() }) { Text("Discard") }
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

/**
 * Decorative: "Reading Cat" by JuanMakes (LottieFiles), Lottie Simple License.
 * The idle pose is the same cat with the book and arm layers dropped from the source
 * composition, so it only breathes and swishes its tail away from a session.
 */
@Composable
private fun ReadingCat(reading: Boolean, modifier: Modifier = Modifier) {
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(if (reading) R.raw.reading_cat else R.raw.idle_cat)
    )
    LottieAnimation(
        composition = composition,
        modifier = modifier.size(132.dp),
        isPlaying = ValueAnimator.areAnimatorsEnabled(),
        // One page turn per 1.4 s when reading; a slower, calmer loop when idle.
        speed = if (reading) 1f else 0.5f,
        iterations = LottieConstants.IterateForever,
    )
}
