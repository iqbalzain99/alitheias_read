package com.miz.alitheiasread.ui.reader

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.BookSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import kotlin.math.min
import kotlin.math.roundToInt

data class ReaderState(
    val loading: Boolean = true,
    val error: String? = null,
    val title: String = "",
    val text: String? = null,
    val pdfPageCount: Int = 0,
    val initialPosition: Int = 0,
    val initialProgress: Float = 0f
)

class ReaderViewModel(
    private val repo: BookRepository,
    private val bookId: Long,
    private val contentResolver: ContentResolver,
    private val cacheDir: File
) : ViewModel() {

    private val _state = MutableStateFlow(ReaderState())
    val state = _state.asStateFlow()

    private var book: Book? = null
    private var renderer: PdfRenderer? = null
    private val pdfLock = Mutex()
    private val okHttp = OkHttpClient()
    private var lastPosition = -1
    private var lastProgress = -1f

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val b = repo.getBook(bookId)
            if (b == null) {
                _state.update { it.copy(loading = false, error = "Book not found") }
                return@launch
            }
            book = b
            lastPosition = b.position
            lastProgress = b.progress
            _state.update { it.copy(title = b.title, initialPosition = b.position, initialProgress = b.progress) }
            if (b.format == BookFormat.PDF) loadPdf(b) else loadText(b)
        }
    }

    private suspend fun loadPdf(b: Book) = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(b.fileUri) ?: throw IOException("No file")
            val pfd = contentResolver.openFileDescriptor(uri, "r")
                ?: throw IOException("Cannot open file")
            renderer = PdfRenderer(pfd)
            _state.update { it.copy(loading = false, pdfPageCount = renderer?.pageCount ?: 0) }
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = e.message ?: "Failed to open PDF") }
        }
    }

    private suspend fun loadText(b: Book) = withContext(Dispatchers.IO) {
        try {
            val text = if (b.source == BookSource.API) {
                b.readUrl?.let { downloadText(it) } ?: throw IOException("No text URL")
            } else {
                b.fileUri?.let { readUri(it) } ?: throw IOException("No file")
            }
            _state.update { it.copy(loading = false, text = text) }
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = e.message ?: "Failed to load text") }
        }
    }

    private fun downloadText(url: String): String {
        val cached = File(cacheDir, ReaderText.fileName(url))
        if (cached.isFile && cached.length() > 0) {
            return cached.inputStream().use { ReaderText.readText(it) }
        }
        val secure = if (url.startsWith("http://")) "https://" + url.removePrefix("http://") else url
        val request = Request.Builder().url(secure).build()
        val text = okHttp.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException(httpMessage(resp.code))
            val body = resp.body ?: throw IOException("Empty response")
            if (body.contentLength() > ReaderText.MAX_BYTES) throw IOException(ReaderText.TOO_LARGE)
            body.byteStream().use { ReaderText.readText(it) }
        }
        runCatching {
            val tmp = File(cacheDir, cached.name + ".tmp")
            tmp.writeText(text, Charsets.UTF_8)
            if (!tmp.renameTo(cached)) tmp.delete()
        }
        return text
    }

    /** Archive.org answers 401/403 for lending-restricted scans; say so instead of "HTTP 403". */
    private fun httpMessage(code: Int): String = when (code) {
        401, 403 -> "This edition can't be read here - the text is lending-restricted. " +
            "Import your own file or pick a public-domain edition."
        404 -> "The text for this book is no longer available on archive.org."
        in 500..599 -> "Archive.org is having trouble right now. Try again later."
        else -> "Couldn't load the book (HTTP $code)."
    }

    private fun readUri(uriString: String): String {
        val uri = Uri.parse(uriString)
        return contentResolver.openInputStream(uri)?.use { ReaderText.readText(it) }
            ?: throw IOException("Cannot read file")
    }

    suspend fun renderPage(page: Int): Bitmap? = withContext(Dispatchers.IO) {
        pdfLock.withLock {
            val r = renderer ?: return@withLock null
            try {
                val p = r.openPage(page)
                val targetWidth = min(p.width, 1200)
                val scale = targetWidth.toFloat() / p.width
                val bmp = Bitmap.createBitmap(
                    (p.width * scale).toInt(),
                    (p.height * scale).toInt(),
                    Bitmap.Config.ARGB_8888
                )
                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                p.close()
                bmp
            } catch (e: Exception) {
                null
            }
        }
    }

    fun savePosition(position: Int, progress: Float) {
        val b = book ?: return
        if (position == lastPosition && progress == lastProgress) return
        lastPosition = position
        lastProgress = progress
        repo.saveProgress(b.id, position, progress)
    }

    override fun onCleared() {
        // PdfRenderer is not thread-safe: never close it while a page is rendering.
        runBlocking {
            pdfLock.withLock {
                renderer?.close()
                renderer = null
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    repository: BookRepository,
    bookId: Long,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val vm: ReaderViewModel = viewModel {
        ReaderViewModel(repository, bookId, context.contentResolver, context.cacheDir)
    }
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.error != null ->
                    Text(
                        state.error ?: "Error",
                        Modifier.align(Alignment.Center).padding(16.dp),
                        color = MaterialTheme.colorScheme.error
                    )
                state.text != null ->
                    TextReader(state.text!!, state.initialProgress, vm::savePosition)
                state.pdfPageCount > 0 ->
                    PdfReader(vm, state.pdfPageCount, state.initialPosition, vm::savePosition)
            }
        }
    }
}

@Composable
private fun TextReader(
    text: String,
    initialProgress: Float,
    onProgress: (Int, Float) -> Unit
) {
    val scrollState = rememberScrollState()
    // Pixels from a previous layout are meaningless after a rotation: restore the ratio.
    LaunchedEffect(Unit) {
        if (initialProgress > 0f) {
            snapshotFlow { scrollState.maxValue }.first { it > 0 }
            scrollState.scrollTo((scrollState.maxValue * initialProgress).roundToInt())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val max = scrollState.maxValue.coerceAtLeast(1)
            onProgress(scrollState.value, scrollState.value.toFloat() / max)
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PdfReader(
    vm: ReaderViewModel,
    pageCount: Int,
    initialPage: Int,
    onProgress: (Int, Float) -> Unit
) {
    val safeInitial = initialPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeInitial) { pageCount }
    DisposableEffect(Unit) {
        onDispose {
            val page = pagerState.currentPage
            onProgress(page, (page + 1).toFloat() / pageCount)
        }
    }
    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
        val bitmap by produceState<Bitmap?>(initialValue = null, page) {
            value = vm.renderPage(page)
        }
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxSize()
                    .padding(8.dp)
            )
        }
    }
}

internal object ReaderText {
    const val MAX_BYTES = 5 * 1024 * 1024
    const val TOO_LARGE = "File is too large (max 5 MB)"

    fun fileName(url: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return hash.joinToString("") { "%02x".format(it.toInt() and 0xff) }.take(32) + ".txt"
    }

    fun readText(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_BYTES) throw IOException(TOO_LARGE)
            out.write(buffer, 0, read)
        }
        return out.toString("UTF-8")
    }
}
