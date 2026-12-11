package com.miz.alitheiasread.data

import androidx.room.withTransaction
import com.miz.alitheiasread.network.OpenLibraryDoc
import com.miz.alitheiasread.network.OpenLibraryService
import com.miz.alitheiasread.network.normalizeIsbn
import com.miz.alitheiasread.network.searchQuery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class BookRepository(
    private val db: AppDatabase,
    private val dao: BookDao,
    private val api: OpenLibraryService,
    private val sessions: ReadingSessionDao,
    private val memos: MemoDao
) {
    /** Runs [block] in one DB transaction; any throw rolls the whole thing back. */
    suspend fun <T> inTransaction(block: suspend () -> T): T = db.withTransaction(block)

    // Outlives screens: progress/notes must survive the ViewModel being cleared.
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val allBooks: Flow<List<Book>> = dao.observeAll()
    val favorites: Flow<List<Book>> = dao.observeFavorites()
    val allSessions: Flow<List<ReadingSession>> = sessions.observeAll()

    fun observeBook(id: Long): Flow<Book?> = dao.observeById(id)
    fun observeSessions(bookId: Long): Flow<List<ReadingSession>> = sessions.observeByBook(bookId)
    fun observeMemos(bookId: Long): Flow<List<Memo>> = memos.observeByBook(bookId)

    suspend fun getBook(id: Long): Book? = dao.getById(id)

    suspend fun add(book: Book): Long = dao.insert(book)
    suspend fun update(book: Book) = dao.update(book)
    suspend fun delete(book: Book) = dao.deleteCascade(book)

    fun saveNote(bookId: Long, note: String) {
        persist { dao.updateNote(bookId, note) }
    }

    fun saveReview(bookId: Long, review: String) {
        persist { dao.updateReview(bookId, review) }
    }

    fun saveProgress(bookId: Long, position: Int, progress: Float) {
        persist { dao.updateProgress(bookId, position, progress) }
    }

    fun saveTags(bookId: Long, tags: String) {
        persist { dao.updateTags(bookId, tags) }
    }

    // Best effort: a closed DB during teardown must not crash the app.
    private fun persist(block: suspend () -> Unit) {
        writeScope.launch { runCatching { block() } }
    }

    suspend fun addSession(session: ReadingSession) = sessions.insertWithReadingTime(session)

    /**
     * Timer path: a logged session is how a reader reports progress, so advance
     * the book by the pages read instead of making them drag the slider too.
     */
    suspend fun logSession(session: ReadingSession) {
        db.withTransaction {
            sessions.insertWithReadingTime(session)
            val book = dao.getById(session.bookId) ?: return@withTransaction
            val progress = advancedProgress(book.progress, session.pagesRead, book.pageCount)
            if (progress != book.progress) {
                dao.updateProgress(book.id, (progress * book.pageCount).toInt(), progress)
            }
        }
    }
    suspend fun addMemo(memo: Memo) = memos.insert(memo)
    suspend fun deleteMemo(memo: Memo) = memos.delete(memo)

    suspend fun search(query: String): List<OpenLibraryDoc> {
        val key = searchQuery(query)
        SearchCache.get(key)?.let { return it }
        val docs = api.search(key).docs
        SearchCache.put(key, docs)
        return docs
    }

    /**
     * Re-fetches cover/pages/ISBN from the best Open Library match. User-owned
     * fields (title, author, notes, rating, status, progress) are never touched.
     * Returns false when there is no match or nothing actually changed.
     */
    suspend fun updateMetadata(book: Book): Boolean {
        val isbn = book.isbn?.let(::normalizeIsbn)
        val query = if (isbn != null) "isbn:$isbn" else "${book.title} ${book.author}".trim()
        val doc = runCatching { search(query).firstOrNull() }.getOrNull() ?: return false
        // Re-read before writing so a stale screen snapshot cannot clobber edits.
        val current = dao.getById(book.id) ?: return false
        val merged = current.withRemoteMetadata(doc)
        if (merged == current) return false
        dao.update(merged)
        return true
    }

    fun toLibraryBook(doc: OpenLibraryDoc): Book {
        val readUrl = doc.fullTextUrl
        return Book(
            title = doc.title.ifBlank { "Untitled" },
            author = doc.author,
            coverUrl = doc.coverUrl,
            source = if (readUrl != null) BookSource.API else BookSource.MANUAL,
            readUrl = readUrl,
            format = if (readUrl != null) BookFormat.TXT else BookFormat.NONE,
            pageCount = doc.pagesMedian ?: 0,
            isbn = doc.isbn.firstOrNull()
        )
    }
}

/** Progress after logging [pagesRead] of a [pageCount]-page book, clamped to 0..1. */
internal fun advancedProgress(current: Float, pagesRead: Int, pageCount: Int): Float =
    if (pageCount <= 0 || pagesRead <= 0) current
    else (current + pagesRead.toFloat() / pageCount).coerceIn(0f, 1f)

/** Remote metadata refreshes cover/pages/ISBN; user-owned fields are never touched. */
fun Book.withRemoteMetadata(doc: OpenLibraryDoc): Book = copy(
    coverUrl = doc.coverUrl ?: coverUrl,
    pageCount = doc.pagesMedian?.takeIf { it > 0 } ?: pageCount,
    isbn = doc.isbn.firstOrNull { it.isNotBlank() } ?: isbn
)
