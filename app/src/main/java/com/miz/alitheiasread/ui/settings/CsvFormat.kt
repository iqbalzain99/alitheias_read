package com.miz.alitheiasread.ui.settings

import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookSource
import com.miz.alitheiasread.data.BookStatus
import com.miz.alitheiasread.data.normalizeTags
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val Header = listOf(
    "Title", "Author", "ISBN", "My Rating", "Number of Pages", "Exclusive Shelf",
    "Bookshelves", "My Review", "Private Notes", "Date Added", "Date Read"
)

private val IsoDate = DateTimeFormatter.ISO_LOCAL_DATE
private val SlashDate = DateTimeFormatter.ofPattern("yyyy/MM/dd")
private val Spaces = Regex("\\s+")

data class CsvImportResult(val books: List<Book>, val skipped: Int)

fun booksToCsv(books: List<Book>): String {
    val sb = StringBuilder()
    sb.append(Header.joinToString(",") { escapeCsv(it) }).append("\r\n")
    books.forEach { b ->
        val fields = listOf(
            b.title,
            b.author,
            b.isbn.orEmpty(),
            b.rating.toString(),
            b.pageCount.toString(),
            shelfFor(b.status),
            b.tags,
            b.review,
            b.note,
            formatDate(b.addedAt),
            formatDate(b.finishedAt)
        )
        sb.append(fields.joinToString(",") { escapeCsv(it) }).append("\r\n")
    }
    return sb.toString()
}

fun shelfFor(status: String): String = when (status) {
    BookStatus.WANT -> "want-to-read"
    BookStatus.READING -> "currently-reading"
    BookStatus.FINISHED -> "read"
    BookStatus.DID_NOT_FINISH -> "did-not-finish"
    else -> "want-to-read"
}

fun parseCsv(text: String, existing: List<Book>): CsvImportResult {
    val rows = readCsvRows(text)
    if (rows.size < 2) return CsvImportResult(emptyList(), 0)

    val index = headerIndex(rows.first())
    val knownIsbns = existing.mapNotNull { isbnKey(it.isbn) }.filter { it.isNotEmpty() }.toMutableSet()
    val knownKeys = existing.map { bookKey(it.title, it.author) }.toMutableSet()
    val imported = mutableListOf<Book>()
    var skipped = 0

    for (row in rows.drop(1)) {
        fun field(name: String): String =
            index[name]?.let { row.getOrNull(it) }?.trim().orEmpty()

        val title = field("title")
        if (title.isEmpty()) {
            skipped++
            continue
        }
        val author = field("author").ifEmpty { "Unknown" }
        val isbn = isbnKey(field("isbn")).orEmpty()
        val key = bookKey(title, author)
        if ((isbn.isNotEmpty() && isbn in knownIsbns) || key in knownKeys) {
            skipped++
            continue
        }

        imported.add(
            Book(
                title = title,
                author = author,
                source = BookSource.MANUAL,
                format = BookFormat.NONE,
                rating = field("rating").toIntOrNull()?.coerceIn(0, 5) ?: 0,
                pageCount = field("pages").toIntOrNull()?.coerceAtLeast(0) ?: 0,
                isbn = isbn.ifEmpty { null },
                tags = normalizeTags(field("bookshelves")),
                review = field("review"),
                note = field("notes"),
                status = statusFor(field("shelf")),
                addedAt = parseDate(field("dateAdded")) ?: System.currentTimeMillis(),
                finishedAt = parseDate(field("dateRead"))
            )
        )
        if (isbn.isNotEmpty()) knownIsbns.add(isbn)
        knownKeys.add(key)
    }
    return CsvImportResult(imported, skipped)
}

private fun statusFor(shelf: String): String = when (
    shelf.trim().lowercase().replace('_', '-').replace(' ', '-')
) {
    "currently-reading" -> BookStatus.READING
    "read" -> BookStatus.FINISHED
    "did-not-finish" -> BookStatus.DID_NOT_FINISH
    else -> BookStatus.WANT
}

private fun escapeCsv(value: String): String =
    if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"" + value.replace("\"", "\"\"") + "\""
    } else {
        value
    }

private fun formatDate(ms: Long?): String {
    if (ms == null || ms <= 0L) return ""
    return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toString()
}

private fun parseDate(raw: String): Long? {
    val s = raw.trim()
    if (s.isEmpty()) return null
    return try {
        LocalDate.parse(s, IsoDate)
    } catch (_: Exception) {
        try {
            LocalDate.parse(s, SlashDate)
        } catch (_: Exception) {
            return null
        }
    }.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

private fun isbnKey(raw: String?): String? =
    raw?.trim()
        ?.removePrefix("=\"")
        ?.removeSuffix("\"")
        ?.filter { it.isDigit() || it == 'x' || it == 'X' }
        ?.uppercase()

private fun bookKey(title: String, author: String): String =
    Spaces.replace(title.trim().lowercase(), " ") + "\u0000" +
        Spaces.replace(author.trim().lowercase(), " ")

private fun headerIndex(header: List<String>): Map<String, Int> {
    val index = mutableMapOf<String, Int>()
    header.forEachIndexed { column, raw ->
        when (raw.replace("\uFEFF", "").trim().lowercase()) {
            "title" -> index["title"] = column
            "author", "authors" -> index["author"] = column
            "isbn", "isbn13", "isbn 13", "isbn-13" -> index["isbn"] = column
            "my rating", "rating" -> index["rating"] = column
            "number of pages", "pages" -> index["pages"] = column
            "exclusive shelf", "shelf" -> index["shelf"] = column
            "bookshelves", "tags" -> index["bookshelves"] = column
            "my review", "review" -> index["review"] = column
            "private notes", "notes" -> index["notes"] = column
            "date added" -> index["dateAdded"] = column
            "date read", "date finished" -> index["dateRead"] = column
        }
    }
    return index
}

// RFC4180 reader: quoted fields, embedded commas/newlines, doubled quotes, optional BOM.
private fun readCsvRows(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var i = if (text.startsWith('\uFEFF')) 1 else 0

    fun endRow() {
        row.add(cell.toString())
        cell.clear()
        if (row.any { it.isNotBlank() }) rows.add(row.toList())
        row.clear()
    }

    while (i < text.length) {
        val c = text[i]
        if (quoted) {
            if (c == '"') {
                if (i + 1 < text.length && text[i + 1] == '"') {
                    cell.append('"')
                    i += 2
                } else {
                    quoted = false
                    i++
                }
            } else {
                cell.append(c)
                i++
            }
        } else {
            when (c) {
                '"' -> { quoted = true; i++ }
                ',' -> { row.add(cell.toString()); cell.clear(); i++ }
                '\r' -> { endRow(); i += if (i + 1 < text.length && text[i + 1] == '\n') 2 else 1 }
                '\n' -> { endRow(); i++ }
                else -> { cell.append(c); i++ }
            }
        }
    }
    if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
    return rows
}
