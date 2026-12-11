package com.miz.alitheiasread.ui.settings

import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookSource
import com.miz.alitheiasread.data.BookStatus
import com.miz.alitheiasread.data.Memo
import com.miz.alitheiasread.data.ReadingSession
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Backup(
    val formatVersion: Int = 1,
    val exportedAt: Long = 0L,
    val books: List<BackupBook> = emptyList(),
    val sessions: List<BackupSession> = emptyList(),
    val memos: List<BackupMemo> = emptyList()
)

@Serializable
data class BackupBook(
    val id: Long = 0L,
    val title: String = "",
    val author: String = "",
    val coverUrl: String? = null,
    val source: String = BookSource.MANUAL,
    val readUrl: String? = null,
    val fileUri: String? = null,
    val format: String = BookFormat.NONE,
    val position: Int = 0,
    val progress: Float = 0f,
    val rating: Int = 0,
    val note: String = "",
    val favorite: Boolean = false,
    val addedAt: Long = 0L,
    val status: String = BookStatus.WANT,
    val review: String = "",
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val totalReadingTimeMs: Long = 0L,
    val pageCount: Int = 0,
    val isbn: String? = null,
    val tags: String = ""
)

@Serializable
data class BackupSession(
    val id: Long = 0L,
    val bookId: Long = 0L,
    val startedAtMs: Long = 0L,
    val durationMs: Long = 0L,
    val pagesRead: Int = 0
)

@Serializable
data class BackupMemo(
    val id: Long = 0L,
    val bookId: Long = 0L,
    val text: String = "",
    val createdAtMs: Long = 0L
)

fun Book.toBackup(): BackupBook = BackupBook(
    id = id,
    title = title,
    author = author,
    coverUrl = coverUrl,
    source = source,
    readUrl = readUrl,
    fileUri = fileUri,
    format = format,
    position = position,
    progress = progress,
    rating = rating,
    note = note,
    favorite = favorite,
    addedAt = addedAt,
    status = status,
    review = review,
    startedAt = startedAt,
    finishedAt = finishedAt,
    totalReadingTimeMs = totalReadingTimeMs,
    pageCount = pageCount,
    isbn = isbn,
    tags = tags
)

fun BackupBook.toBook(): Book = Book(
    id = id,
    title = title,
    author = author,
    coverUrl = coverUrl,
    source = source,
    readUrl = readUrl,
    fileUri = fileUri,
    format = format,
    position = position,
    progress = progress,
    rating = rating,
    note = note,
    favorite = favorite,
    addedAt = addedAt,
    status = status,
    review = review,
    startedAt = startedAt,
    finishedAt = finishedAt,
    totalReadingTimeMs = totalReadingTimeMs,
    pageCount = pageCount,
    isbn = isbn,
    tags = tags
)

fun ReadingSession.toBackup(): BackupSession = BackupSession(
    id = id,
    bookId = bookId,
    startedAtMs = startedAtMs,
    durationMs = durationMs,
    pagesRead = pagesRead
)

fun BackupSession.toSession(): ReadingSession = ReadingSession(
    id = id,
    bookId = bookId,
    startedAtMs = startedAtMs,
    durationMs = durationMs,
    pagesRead = pagesRead
)

fun Memo.toBackup(): BackupMemo = BackupMemo(
    id = id,
    bookId = bookId,
    text = text,
    createdAtMs = createdAtMs
)

fun BackupMemo.toMemo(): Memo = Memo(
    id = id,
    bookId = bookId,
    text = text,
    createdAtMs = createdAtMs
)

object BackupJson {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        // Without this, fields equal to their default (formatVersion, empty lists,
        // empty strings) are omitted and the file cannot be trusted as a backup.
        encodeDefaults = true
    }

    fun encode(
        books: List<Book>,
        sessions: List<ReadingSession>,
        memos: List<Memo>,
        exportedAt: Long = System.currentTimeMillis()
    ): String = json.encodeToString(
        Backup.serializer(),
        Backup(
            formatVersion = 1,
            exportedAt = exportedAt,
            books = books.map { it.toBackup() },
            sessions = sessions.map { it.toBackup() },
            memos = memos.map { it.toBackup() }
        )
    )

    fun decode(text: String): Backup =
        json.decodeFromString(Backup.serializer(), text.removePrefix("\uFEFF"))
}
