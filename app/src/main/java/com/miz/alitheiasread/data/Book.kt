package com.miz.alitheiasread.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

object BookSource {
    const val API = "API"
    const val DEVICE = "DEVICE"
    const val MANUAL = "MANUAL"
}

object BookFormat {
    const val TXT = "TXT"
    const val PDF = "PDF"
    const val NONE = "NONE"
}

object BookStatus {
    const val WANT = "WANT"
    const val READING = "READING"
    const val FINISHED = "FINISHED"
    const val DID_NOT_FINISH = "DID_NOT_FINISH"
}

@Entity(tableName = "books")
data class Book(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String,
    val coverUrl: String? = null,
    val source: String,
    val readUrl: String? = null,
    val fileUri: String? = null,
    val format: String,
    val position: Int = 0,
    val progress: Float = 0f,
    val rating: Int = 0,
    val note: String = "",
    val favorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val status: String = BookStatus.WANT,
    val review: String = "",
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val totalReadingTimeMs: Long = 0,
    val pageCount: Int = 0,
    val isbn: String? = null,
    @ColumnInfo(defaultValue = "''") val tags: String = ""
)
