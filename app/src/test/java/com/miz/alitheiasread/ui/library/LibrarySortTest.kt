package com.miz.alitheiasread.ui.library

import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookSource
import com.miz.alitheiasread.data.BookStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySortTest {

    private fun book(id: Long, title: String, author: String = "x", addedAt: Long = 0, progress: Float = 0f, status: String = BookStatus.WANT) =
        Book(
            id = id,
            title = title,
            author = author,
            source = BookSource.MANUAL,
            format = BookFormat.NONE,
            status = status,
            addedAt = addedAt,
            progress = progress
        )

    @Test
    fun recentSortsByAddedDescending() {
        val books = listOf(book(1, "A", addedAt = 10), book(2, "B", addedAt = 30), book(3, "C", addedAt = 20))
        assertEquals(listOf(2L, 3L, 1L), sortBooks(books, LibrarySort.RECENT).map { it.id })
    }

    @Test
    fun titleAndAuthorSortIgnoreCase() {
        val books = listOf(book(1, "zeta", "Ray"), book(2, "Alpha", "bob"), book(3, "Beta", "Ann"))
        assertEquals(listOf(2L, 3L, 1L), sortBooks(books, LibrarySort.TITLE).map { it.id })
        assertEquals(listOf(3L, 2L, 1L), sortBooks(books, LibrarySort.AUTHOR).map { it.id })
    }

    @Test
    fun progressSortsDescending() {
        val books = listOf(book(1, "A", progress = 0.2f), book(2, "B", progress = 0.9f), book(3, "C", progress = 0.5f))
        assertEquals(listOf(2L, 3L, 1L), sortBooks(books, LibrarySort.PROGRESS).map { it.id })
    }

    @Test
    fun summaryCountsReadingAndFinished() {
        val books = listOf(
            book(1, "A", status = BookStatus.READING),
            book(2, "B", status = BookStatus.FINISHED),
            book(3, "C", status = BookStatus.FINISHED),
            book(4, "D")
        )
        assertEquals("4 books · 1 reading · 2 finished", librarySummary(books))
    }
}
