package com.miz.alitheiasread.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "reading_sessions")
data class ReadingSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val startedAtMs: Long,
    val durationMs: Long,
    val pagesRead: Int = 0
)

@Dao
interface ReadingSessionDao {
    @Insert
    suspend fun insert(session: ReadingSession): Long

    @Query("SELECT * FROM reading_sessions WHERE bookId = :bookId ORDER BY startedAtMs DESC")
    fun observeByBook(bookId: Long): Flow<List<ReadingSession>>

    @Query("SELECT * FROM reading_sessions ORDER BY startedAtMs DESC")
    fun observeAll(): Flow<List<ReadingSession>>

    @Query("UPDATE books SET totalReadingTimeMs = totalReadingTimeMs + :durationMs WHERE id = :bookId")
    suspend fun addReadingTime(bookId: Long, durationMs: Long)

    @Transaction
    suspend fun insertWithReadingTime(session: ReadingSession) {
        insert(session)
        addReadingTime(session.bookId, session.durationMs)
    }
}
