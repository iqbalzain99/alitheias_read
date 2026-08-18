package com.miz.alitheiasread.data

import com.miz.alitheiasread.network.GutenbergBook
import com.miz.alitheiasread.network.GutendexService
import kotlinx.coroutines.flow.Flow

class BookRepository(
    private val dao: BookDao,
    private val gutendex: GutendexService
) {
    val allBooks: Flow<List<Book>> = dao.observeAll()
    val favorites: Flow<List<Book>> = dao.observeFavorites()

    fun observeBook(id: Long): Flow<Book?> = dao.observeById(id)

    suspend fun getBook(id: Long): Book? = dao.getById(id)

    suspend fun add(book: Book): Long = dao.insert(book)

    suspend fun update(book: Book) = dao.update(book)

    suspend fun delete(book: Book) = dao.delete(book)

    suspend fun search(query: String): List<GutenbergBook> =
        gutendex.search(query).results

    fun toLibraryBook(g: GutenbergBook): Book = Book(
        title = g.title.ifBlank { "Untitled" },
        author = g.authorName,
        coverUrl = g.coverImageUrl,
        source = BookSource.API,
        readUrl = g.plainTextUrl,
        format = BookFormat.TXT
    )
}
