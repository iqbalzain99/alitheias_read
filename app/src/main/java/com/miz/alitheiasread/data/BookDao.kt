package com.miz.alitheiasread.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE favorite = 1 ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE id = :id")
    fun observeById(id: Long): Flow<Book?>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getById(id: Long): Book?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(book: Book): Long

    @Update
    suspend fun update(book: Book)

    @Query("UPDATE books SET note = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String)

    @Query("UPDATE books SET review = :review WHERE id = :id")
    suspend fun updateReview(id: Long, review: String)

    @Query("UPDATE books SET position = :position, progress = :progress WHERE id = :id")
    suspend fun updateProgress(id: Long, position: Int, progress: Float)

    @Query("UPDATE books SET tags = :tags WHERE id = :id")
    suspend fun updateTags(id: Long, tags: String)

    @Delete
    suspend fun delete(book: Book)

    @Query("DELETE FROM memos WHERE bookId = :bookId")
    suspend fun deleteMemosForBook(bookId: Long)

    @Query("DELETE FROM reading_sessions WHERE bookId = :bookId")
    suspend fun deleteSessionsForBook(bookId: Long)

    @Transaction
    suspend fun deleteCascade(book: Book) {
        deleteMemosForBook(book.id)
        deleteSessionsForBook(book.id)
        delete(book)
    }
}
