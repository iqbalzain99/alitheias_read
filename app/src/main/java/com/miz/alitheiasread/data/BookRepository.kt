package com.miz.alitheiasread.data

import com.miz.alitheiasread.network.OpenLibraryDoc
import com.miz.alitheiasread.network.OpenLibraryService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class BookRepository(
    private val dao: BookDao,
    private val api: OpenLibraryService,
    private val sessions: ReadingSessionDao,
    private val memos: MemoDao
) {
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
    suspend fun addMemo(memo: Memo) = memos.insert(memo)
    suspend fun deleteMemo(memo: Memo) = memos.delete(memo)

    suspend fun search(query: String): List<OpenLibraryDoc> = api.search(query).docs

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
