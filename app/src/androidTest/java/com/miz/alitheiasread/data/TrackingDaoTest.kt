package com.miz.alitheiasread.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TrackingDaoTest {

    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun insertAndObserveSession() = runBlocking {
        db.readingSessionDao().insert(
            ReadingSession(bookId = 1, startedAtMs = 1000, durationMs = 5000, pagesRead = 3)
        )
        assertEquals(1, db.readingSessionDao().observeByBook(1).first().size)
    }

    @Test
    fun insertAndDeleteMemo() = runBlocking {
        db.memoDao().insert(Memo(bookId = 1, text = "a quote"))
        val memos = db.memoDao().observeByBook(1).first()
        assertEquals(1, memos.size)
        db.memoDao().delete(memos[0])
        assertEquals(0, db.memoDao().observeByBook(1).first().size)
    }
}
