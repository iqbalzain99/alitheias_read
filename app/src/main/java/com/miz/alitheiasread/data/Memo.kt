package com.miz.alitheiasread.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "memos")
data class Memo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val text: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Dao
interface MemoDao {
    @Insert
    suspend fun insert(memo: Memo): Long

    @Query("SELECT * FROM memos WHERE bookId = :bookId ORDER BY createdAtMs DESC")
    fun observeByBook(bookId: Long): Flow<List<Memo>>

    @Delete
    suspend fun delete(memo: Memo)
}
