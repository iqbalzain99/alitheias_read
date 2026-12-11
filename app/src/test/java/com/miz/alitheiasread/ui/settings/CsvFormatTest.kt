package com.miz.alitheiasread.ui.settings

import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookSource
import com.miz.alitheiasread.data.BookStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CsvFormatTest {

    private fun book(title: String = "Dune", author: String = "Frank Herbert") = Book(
        title = title,
        author = author,
        source = BookSource.MANUAL,
        format = BookFormat.NONE
    )

    @Test
    fun exportRoundTrip_handlesQuotesCommasAndNewlines() {
        val original = book(title = "A, \"B\"").copy(
            review = "First line\nSecond, line",
            note = "He said \"yes\"",
            rating = 4,
            pageCount = 412,
            tags = "sci-fi,classic",
            status = BookStatus.FINISHED
        )
        val csv = booksToCsv(listOf(original))

        assertTrue(csv.startsWith("Title,Author,ISBN,My Rating,Number of Pages,Exclusive Shelf,"))
        assertTrue(csv.contains("\"A, \"\"B\"\"\""))
        assertTrue(csv.contains("\"First line\nSecond, line\""))

        val parsed = parseCsv(csv, emptyList()).books.single()
        assertEquals(original.title, parsed.title)
        assertEquals(original.author, parsed.author)
        assertEquals(original.review, parsed.review)
        assertEquals(original.note, parsed.note)
        assertEquals(4, parsed.rating)
        assertEquals(412, parsed.pageCount)
        assertEquals("sci-fi,classic", parsed.tags)
        assertEquals(BookStatus.FINISHED, parsed.status)
    }

    @Test
    fun parser_acceptsBomAndCrlf() {
        val text = "\uFEFFTitle,Author,My Rating\r\nDune,Frank,5\r\n"
        val parsed = parseCsv(text, emptyList()).books.single()
        assertEquals("Dune", parsed.title)
        assertEquals(5, parsed.rating)
    }

    @Test
    fun parser_handlesEmbeddedCommasNewlinesAndDoubledQuotes() {
        val text = "Title,Author,My Review\r\n" +
            "\"A, B\",\"He said \"\"Hi\"\"\",\"line1\r\nline2, still quoted\"\r\n"
        val parsed = parseCsv(text, emptyList()).books.single()
        assertEquals("A, B", parsed.title)
        assertEquals("He said \"Hi\"", parsed.author)
        assertEquals("line1\r\nline2, still quoted", parsed.review)
    }

    @Test
    fun unparseableNumbersAndDates_fallBack() {
        val text = "Title,Number of Pages,My Rating,Date Added,Date Read\r\n" +
            "X,abc,nope,not-a-date,also-bad\r\n" +
            "Y,10,9,,\r\n"
        val before = System.currentTimeMillis()
        val result = parseCsv(text, emptyList())
        assertEquals(0, result.books[0].pageCount)
        assertEquals(0, result.books[0].rating)
        // No usable Date Added: fall back to "now" so imports sort to the top of the shelf.
        assertTrue(result.books[0].addedAt in before..System.currentTimeMillis())
        assertNull(result.books[0].finishedAt)
        assertEquals(5, result.books[1].rating)
    }

    @Test
    fun headerAliasesAndDates_areMapped() {
        val text = "title,Authors,Rating,Pages,Shelf,Tags,Review,Notes,Date Finished\r\n" +
            "Dune,Frank Herbert,5,412,read,\"sci-fi, classic\",Great,Secret,2024-02-03\r\n" +
            "Emma,Jane Austen,4,300,currently-reading,,,,\r\n"
        val result = parseCsv(text, emptyList())
        val dune = result.books[0]
        assertEquals(BookStatus.FINISHED, dune.status)
        assertEquals("sci-fi,classic", dune.tags)
        assertEquals("Great", dune.review)
        assertEquals("Secret", dune.note)
        assertNotNull(dune.finishedAt)
        assertEquals(BookStatus.READING, result.books[1].status)
    }

    @Test
    fun dates_exportAsYyyyMmDdAndEmptyWhenNull() {
        val ms = LocalDate.of(2024, 2, 3)
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val csv = booksToCsv(listOf(book().copy(addedAt = ms, finishedAt = ms)))
        assertTrue(csv.trimEnd().endsWith("2024-02-03,2024-02-03"))
        assertTrue(booksToCsv(listOf(book())).trimEnd().endsWith(","))
    }

    @Test
    fun shelfNames_matchGoodreads() {
        assertEquals("want-to-read", shelfFor(BookStatus.WANT))
        assertEquals("currently-reading", shelfFor(BookStatus.READING))
        assertEquals("read", shelfFor(BookStatus.FINISHED))
        assertEquals("did-not-finish", shelfFor(BookStatus.DID_NOT_FINISH))
        assertEquals("want-to-read", shelfFor("UNKNOWN"))
    }

    @Test
    fun duplicates_areSkippedByIsbnOrTitleAuthor() {
        val existing = listOf(book().copy(isbn = "978-0-441-01359-3"))
        val text = "Title,Author,ISBN\r\n" +
            "Dune,Frank Herbert,9780441013593\r\n" +
            "Dune,Frank Herbert,\r\n" +
            "Other,Someone,9780441013593\r\n" +
            "New Title,New Author,\r\n" +
            "New Title,New Author,\r\n"
        val result = parseCsv(text, existing)
        assertEquals(1, result.books.size)
        assertEquals(4, result.skipped)
    }
}
