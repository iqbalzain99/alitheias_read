package com.miz.alitheiasread.ui.library

import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookStatus

enum class LibrarySort(val label: String) {
    RECENT("Recently added"),
    TITLE("Title"),
    AUTHOR("Author"),
    PROGRESS("Progress")
}

fun sortBooks(books: List<Book>, mode: LibrarySort): List<Book> = when (mode) {
    LibrarySort.RECENT -> books.sortedByDescending { it.addedAt }
    LibrarySort.TITLE -> books.sortedBy { it.title.lowercase() }
    LibrarySort.AUTHOR -> books.sortedBy { it.author.lowercase() }
    LibrarySort.PROGRESS -> books.sortedByDescending { it.progress }
}

fun librarySummary(books: List<Book>): String {
    val reading = books.count { it.status == BookStatus.READING }
    val finished = books.count { it.status == BookStatus.FINISHED }
    return "${books.size} books · $reading reading · $finished finished"
}
