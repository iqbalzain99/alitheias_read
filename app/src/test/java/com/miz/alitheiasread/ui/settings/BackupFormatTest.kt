package com.miz.alitheiasread.ui.settings

import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookSource
import com.miz.alitheiasread.data.BookStatus
import com.miz.alitheiasread.data.Memo
import com.miz.alitheiasread.data.ReadingSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFormatTest {

    private val book = Book(
        id = 7,
        title = "Dune",
        author = "Frank Herbert",
        coverUrl = "https://covers.openlibrary.org/b/id/1-M.jpg",
        source = BookSource.API,
        readUrl = "https://archive.org/read",
        fileUri = "content://book/7",
        format = BookFormat.PDF,
        position = 10,
        progress = 0.5f,
        rating = 5,
        note = "private note",
        favorite = true,
        addedAt = 100L,
        status = BookStatus.FINISHED,
        review = "great book",
        startedAt = 50L,
        finishedAt = 90L,
        totalReadingTimeMs = 1_000L,
        pageCount = 412,
        isbn = "9780441013593",
        tags = "sci-fi,classic"
    )

    @Test
    fun jsonRoundTrip_keepsBooksSessionsAndMemos() {
        val sessions = listOf(
            ReadingSession(id = 3, bookId = 7, startedAtMs = 1_000L, durationMs = 600_000L, pagesRead = 12)
        )
        val memos = listOf(Memo(id = 4, bookId = 7, text = "a, memo\nwith lines", createdAtMs = 2_000L))

        val json = BackupJson.encode(listOf(book), sessions, memos, exportedAt = 42L)
        val backup = BackupJson.decode(json)

        assertEquals(1, backup.formatVersion)
        assertEquals(42L, backup.exportedAt)
        assertEquals(book, backup.books.single().toBook())
        assertEquals(sessions.single(), backup.sessions.single().toSession())
        assertEquals(memos.single(), backup.memos.single().toMemo())
    }

    @Test
    fun unknownExtraFields_areIgnored() {
        val text = """
            {
              "formatVersion": 1,
              "exportedAt": 0,
              "futureTopLevel": true,
              "books": [
                {"id": 1, "title": "Dune", "author": "Frank Herbert", "futureBookField": "x"}
              ],
              "sessions": [],
              "memos": []
            }
        """.trimIndent()
        val backup = BackupJson.decode(text)
        assertEquals(1, backup.books.size)
        assertEquals("Dune", backup.books.single().title)
        assertEquals(BookSource.MANUAL, backup.books.single().toBook().source)
    }

    @Test
    fun encodedJsonKeepsDefaultsSoFieldsAreNotDropped() {
        // encodeDefaults=false silently omitted formatVersion/sessions; this locks it down.
        val json = BackupJson.encode(emptyList(), emptyList(), emptyList(), exportedAt = 1L)
        assertTrue("formatVersion missing", json.contains("formatVersion"))
        assertTrue("sessions missing", json.contains("sessions"))
        assertTrue("memos missing", json.contains("memos"))
    }
}
