package com.miz.alitheiasread.ui.reader

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.BookSource
import com.miz.alitheiasread.data.ReadingSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.MutableStateFlow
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
import java.util.Locale
import kotlin.math.max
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
    // Session bookkeeping lives in the ViewModel, not the composition: a rotation
    // keeps both the clock and the page marks, and onCleared is the genuine exit.
    private var sessionStartMs = 0L
    private var sessionStartPage = -1
    private var sessionLastPage = -1
    // Foreground-only clock: a book left open with the screen off is not reading time.
    private var foregroundMs = 0L
    private var foregroundSinceMs = 0L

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
        val uri = uriString.toUri()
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
                val bmp = createBitmap(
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

    /** Called for every settled text page; the first call starts the session clock. */
    fun trackPage(page: Int) {
        if (sessionStartMs == 0L) {
            sessionStartMs = System.currentTimeMillis()
            foregroundSinceMs = sessionStartMs
        }
        if (sessionStartPage < 0) sessionStartPage = page
        sessionLastPage = page
    }

    fun onForeground(now: Long = System.currentTimeMillis()) {
        if (sessionStartMs != 0L && foregroundSinceMs == 0L) foregroundSinceMs = now
    }

    fun onBackground(now: Long = System.currentTimeMillis()) {
        if (foregroundSinceMs != 0L) {
            foregroundMs += (now - foregroundSinceMs).coerceAtLeast(0L)
            foregroundSinceMs = 0L
        }
    }

    override fun onCleared() {
        logReadingSession()
        // PdfRenderer is not thread-safe: never close it while a page is rendering.
        runBlocking {
            pdfLock.withLock {
                renderer?.close()
                renderer = null
            }
        }
    }

    private fun logReadingSession() {
        if (sessionStartMs == 0L || sessionStartPage < 0) return
        val now = System.currentTimeMillis()
        val durationMs = foregroundDurationMs(foregroundMs, foregroundSinceMs, now)
        val pages = pagesTurned(sessionStartPage, sessionLastPage)
        if (!shouldLogSession(durationMs, pages)) return
        // addSession only inserts; the pager already owns exact progress.
        val session = ReadingSession(
            bookId = bookId,
            startedAtMs = sessionStartMs,
            durationMs = durationMs,
            pagesRead = pages
        )
        // not viewModelScope: it is cancelled the moment onCleared runs.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { runCatching { repo.addSession(session) } }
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
    // Middle tap in the text reader hides the app bar and the indicator.
    var chromeVisible by rememberSaveable { mutableStateOf(true) }

    // The auto session only counts time the app is actually in front of the reader.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.onForeground()
                Lifecycle.Event.ON_STOP -> vm.onBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val text = state.text
    // Text reading owns the whole window: the app bar floats over the page, so
    // toggling it never resizes the text (which would re-paginate the book).
    if (text != null) {
        TextReader(
            title = state.title,
            onBack = onBack,
            text = text,
            initialProgress = state.initialProgress,
            chromeVisible = chromeVisible,
            onToggleChrome = { chromeVisible = !chromeVisible },
            onProgress = vm::savePosition,
            onPageSettled = vm::trackPage
        )
        return
    }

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
                state.pdfPageCount > 0 ->
                    PdfReader(vm, state.pdfPageCount, state.initialPosition, vm::savePosition)
            }
        }
    }
}

private val ReaderHorizontalPadding = 20.dp
private val ReaderTopInset = 56.dp
private val IndicatorReserve = 72.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextReader(
    title: String,
    onBack: () -> Unit,
    text: String,
    initialProgress: Float,
    chromeVisible: Boolean,
    onToggleChrome: () -> Unit,
    onProgress: (Int, Float) -> Unit,
    onPageSettled: (Int) -> Unit
) {
    val measurer = rememberTextMeasurer()
    var fontSp by remember { mutableFloatStateOf(ReaderPrefs.fontSp) }
    var lineSpacing by remember { mutableFloatStateOf(ReaderPrefs.lineHeightMultiplier) }
    var serif by remember { mutableStateOf(ReaderPrefs.serif) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    // Also the pagination key: a style change re-flows pages, and the anchor
    // offset below keeps the reader on the same sentence.
    val style = MaterialTheme.typography.bodyLarge.copy(
        fontSize = fontSp.sp,
        lineHeight = (fontSp * lineSpacing).sp,
        fontFamily = if (serif) FontFamily.Serif else FontFamily.Default,
        // Without this the page sits in a bare Box, where LocalContentColor falls
        // back to black: invisible ink on the dark background.
        color = MaterialTheme.colorScheme.onBackground
    )
    val fontScale = LocalDensity.current.fontScale
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var pagerSize by remember { mutableStateOf(IntSize.Zero) }

    val horizontal = with(density) { (ReaderHorizontalPadding * 2).roundToPx() }
    val vertical = with(density) { (ReaderTopInset + IndicatorReserve).roundToPx() }
    val widthPx = pagerSize.width - horizontal
    val heightPx = pagerSize.height - vertical

    // First frame has no measured size yet: stays empty, so nothing divides by
    // zero and the pager falls back to a single blank page.
    // One measure pass per page over the whole book, so keep it off the main thread.
    val starts by produceState(
        initialValue = emptyList<Int>(),
        text, widthPx, heightPx, style, fontScale
    ) {
        value = if (widthPx <= 0 || heightPx <= 0) emptyList()
        else withContext(Dispatchers.Default) {
            // A cancelled run does not stop mid-loop, so serialise to keep the
            // shared TextMeasurer single-threaded.
            PaginationLock.withLock { paginatePages(text, widthPx, heightPx, style, measurer) }
        }
    }
    val pageCount = starts.size.coerceAtLeast(1)
    // Character offset of the page on screen; survives rotation and re-pagination.
    // rememberSaveable cannot autosave MutableIntState; keep the boxed state.
    @Suppress("AutoboxingStateCreation")
    var anchor by rememberSaveable { mutableStateOf(-1) }
    // Page-settle saves must not overwrite the anchor before the restore scroll runs.
    var restored by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(initialPage = pageForProgress(initialProgress, pageCount)) { pageCount }

    LaunchedEffect(starts) {
        if (starts.isEmpty()) return@LaunchedEffect
        restored = false
        val target = if (anchor >= 0) pageForOffset(anchor, starts) else pageForProgress(initialProgress, starts.size)
        pagerState.scrollToPage(target)
        anchor = starts.getOrElse(target) { 0 }
        restored = true
    }
    LaunchedEffect(pagerState, starts) {
        if (starts.isEmpty()) return@LaunchedEffect
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (!restored) return@collect
            anchor = starts.getOrElse(page) { 0 }
            onProgress(page, progressForPage(page, pageCount))
            onPageSettled(page)
        }
    }
    val latestStarts by rememberUpdatedState(starts)
    val latestOnProgress by rememberUpdatedState(onProgress)
    DisposableEffect(pagerState) {
        onDispose {
            // Save the page that is actually visible, not the pre-measurement count.
            val count = latestStarts.size
            if (count > 0) {
                val page = pagerState.currentPage.coerceIn(0, count - 1)
                latestOnProgress(page, progressForPage(page, count))
            }
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.systemBars)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize().onSizeChanged { pagerSize = it }
        ) { page ->
            val start = starts.getOrNull(page) ?: 0
            val end = starts.getOrNull(page + 1) ?: text.length
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(
                        PaddingValues(
                            start = ReaderHorizontalPadding,
                            top = ReaderTopInset,
                            end = ReaderHorizontalPadding,
                            bottom = IndicatorReserve
                        )
                    )
                    .pointerInput(pageCount) {
                        detectTapGestures { offset ->
                            val fraction = offset.x / size.width
                            when {
                                fraction < 0.25f -> scope.launch {
                                    pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                }
                                fraction > 0.75f -> scope.launch {
                                    pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(pageCount - 1))
                                }
                                else -> onToggleChrome()
                            }
                        }
                    }
            ) {
                if (starts.isNotEmpty()) {
                    Text(text.substring(start, end), style = style)
                }
            }
        }
        if (chromeVisible) {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { showSettings = true }) { Text("Aa") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ),
                windowInsets = WindowInsets(0),
                modifier = Modifier.align(Alignment.TopCenter)
            )
            PageIndicator(
                page = pagerState.currentPage,
                pageCount = pageCount,
                onSeek = { target -> scope.launch { pagerState.scrollToPage(target) } },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            ReaderSettings(
                fontSp = fontSp,
                lineSpacing = lineSpacing,
                serif = serif,
                onFontSp = {
                    fontSp = it.coerceIn(ReaderPrefs.MIN_FONT_SP, ReaderPrefs.MAX_FONT_SP)
                    ReaderPrefs.fontSp = fontSp
                },
                onLineSpacing = {
                    lineSpacing = it.coerceIn(ReaderPrefs.MIN_LINE, ReaderPrefs.MAX_LINE)
                    ReaderPrefs.lineHeightMultiplier = lineSpacing
                },
                onSerif = {
                    serif = it
                    ReaderPrefs.serif = it
                }
            )
        }
    }
}

@Composable
private fun ReaderSettings(
    fontSp: Float,
    lineSpacing: Float,
    serif: Boolean,
    onFontSp: (Float) -> Unit,
    onLineSpacing: (Float) -> Unit,
    onSerif: (Boolean) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StepRow(
            label = "Text size",
            value = "${fontSp.roundToInt()} sp",
            onMinus = { onFontSp(fontSp - 1f) },
            onPlus = { onFontSp(fontSp + 1f) }
        )
        StepRow(
            label = "Line spacing",
            value = String.format(Locale.US, "%.2f", lineSpacing),
            onMinus = { onLineSpacing(lineSpacing - 0.05f) },
            onPlus = { onLineSpacing(lineSpacing + 0.05f) }
        )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Font", Modifier.weight(1f))
            FilterChip(selected = !serif, onClick = { onSerif(false) }, label = { Text("Sans") })
            FilterChip(selected = serif, onClick = { onSerif(true) }, label = { Text("Serif") })
        }
    }
}

@Composable
private fun StepRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, Modifier.weight(1f))
        TextButton(
            onClick = onMinus,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) { Text("A−") }
        Text(value, style = MaterialTheme.typography.labelLarge)
        TextButton(
            onClick = onPlus,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) { Text("A+") }
    }
}

@Composable
private fun PageIndicator(
    page: Int,
    pageCount: Int,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // The label follows the thumb while dragging; the pager moves once, on
    // release, so scrubbing a 2000-page book does not lay out every page between.
    var dragPage by remember { mutableStateOf<Int?>(null) }
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .padding(horizontal = 20.dp)
    ) {
        Text(
            "${(dragPage ?: page) + 1} / $pageCount",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (pageCount > 1) {
            Slider(
                value = (dragPage ?: page).toFloat(),
                onValueChange = { dragPage = it.roundToInt() },
                onValueChangeFinished = {
                    dragPage?.let(onSeek)
                    dragPage = null
                },
                valueRange = 0f..(pageCount - 1).toFloat(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private val PaginationLock = Mutex()

private fun paginatePages(
    text: String,
    widthPx: Int,
    heightPx: Int,
    style: TextStyle,
    measurer: TextMeasurer
): List<Int> {
    if (text.isEmpty() || widthPx <= 0 || heightPx <= 0) return emptyList()
    val constraints = Constraints(maxWidth = widthPx)
    // Calibrate line height and characters per line on the real text.
    val sample = text.substring(0, min(text.length, 2000))
    val probe = measurer.measure(AnnotatedString(sample), style, constraints = constraints)
    val lines = probe.lineCount.coerceAtLeast(1)
    val lineHeight = (probe.size.height.toFloat() / lines).coerceAtLeast(1f)
    val linesPerPage = max(1, (heightPx / lineHeight).toInt())
    var window = ((sample.length.toFloat() / lines) * linesPerPage * 1.5f).toInt().coerceAtLeast(64)
    return paginateText(text) { start ->
        var end = min(text.length, start + window)
        var layout = measurer.measure(AnnotatedString(text.substring(start, end)), style, constraints = constraints)
        // The window undershot the page: grow it until a full page is in view.
        while (layout.lineCount <= linesPerPage && end < text.length) {
            window *= 2
            end = min(text.length, start + window)
            layout = measurer.measure(AnnotatedString(text.substring(start, end)), style, constraints = constraints)
        }
        if (layout.lineCount <= linesPerPage) end else start + layout.getLineEnd(linesPerPage - 1)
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
    // Slider drags set the target; the effect cancels the previous seek.
    var seekPage by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(seekPage) {
        val target = seekPage ?: return@LaunchedEffect
        pagerState.scrollToPage(target)
        seekPage = null
    }
    DisposableEffect(Unit) {
        onDispose {
            val page = pagerState.currentPage
            onProgress(page, (page + 1).toFloat() / pageCount)
        }
    }
    Box(Modifier.fillMaxSize()) {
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
                        .padding(
                            PaddingValues(
                                start = 8.dp,
                                top = 8.dp,
                                end = 8.dp,
                                bottom = 8.dp + IndicatorReserve
                            )
                        )
                )
            }
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            Text(
                "${pagerState.currentPage + 1} / $pageCount",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (pageCount > 1) {
                Slider(
                    value = pagerState.currentPage.toFloat(),
                    onValueChange = { seekPage = it.roundToInt() },
                    valueRange = 0f..(pageCount - 1).toFloat()
                )
            }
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
