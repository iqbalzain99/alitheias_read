package com.miz.alitheiasread.data

import androidx.room.Entity
import androidx.room.PrimaryKey

object BookSource {
    const val API = "API"
    const val DEVICE = "DEVICE"
}

object BookFormat {
    const val TXT = "TXT"
    const val PDF = "PDF"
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
    val addedAt: Long = System.currentTimeMillis()
)
