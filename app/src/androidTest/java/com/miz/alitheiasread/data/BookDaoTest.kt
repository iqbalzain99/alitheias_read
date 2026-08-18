package com.miz.alitheiasread.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BookDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: BookDao

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
        dao = db.bookDao()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun insertAndObserve() = runBlocking {
        dao.insert(book("A"))
        dao.insert(book("B"))
        assertEquals(2, dao.observeAll().first().size)
    }

    @Test
    fun favoritesFilter() = runBlocking {
        dao.insert(book("A", favorite = true))
        dao.insert(book("B"))
        val favs = dao.observeFavorites().first()
        assertEquals(1, favs.size)
        assertEquals("A", favs[0].title)
    }

    @Test
    fun updatePersists() = runBlocking {
        val id = dao.insert(book("A"))
        dao.update(dao.getById(id)!!.copy(rating = 4, status = BookStatus.FINISHED))
        val updated = dao.getById(id)!!
        assertEquals(4, updated.rating)
        assertEquals(BookStatus.FINISHED, updated.status)
    }

    @Test
    fun deleteRemoves() = runBlocking {
        val id = dao.insert(book("A"))
        dao.delete(dao.getById(id)!!)
        assertTrue(dao.observeAll().first().isEmpty())
    }

    private fun book(title: String, favorite: Boolean = false) = Book(
        title = title,
        author = "a",
        source = BookSource.MANUAL,
        format = BookFormat.NONE,
        favorite = favorite
    )
}
