package com.miz.alitheiasread.data

import com.miz.alitheiasread.network.OpenLibraryDoc
import com.miz.alitheiasread.network.OpenLibraryService
import kotlinx.coroutines.flow.Flow

class BookRepository(
    private val dao: BookDao,
    private val api: OpenLibraryService,
    private val sessions: ReadingSessionDao,
    private val memos: MemoDao
) {
    val allBooks: Flow<List<Book>> = dao.observeAll()
    val favorites: Flow<List<Book>> = dao.observeFavorites()
    val allSessions: Flow<List<ReadingSession>> = sessions.observeAll()

    fun observeBook(id: Long): Flow<Book?> = dao.observeById(id)
    fun observeSessions(bookId: Long): Flow<List<ReadingSession>> = sessions.observeByBook(bookId)
    fun observeMemos(bookId: Long): Flow<List<Memo>> = memos.observeByBook(bookId)

    suspend fun getBook(id: Long): Book? = dao.getById(id)

    suspend fun add(book: Book): Long = dao.insert(book)
    suspend fun update(book: Book) = dao.update(book)
    suspend fun delete(book: Book) = dao.delete(book)

    suspend fun addSession(session: ReadingSession) = sessions.insert(session)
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
            format = if (readUrl != null) BookFormat.TXT else BookFormat.NONE
        )
    }
}
