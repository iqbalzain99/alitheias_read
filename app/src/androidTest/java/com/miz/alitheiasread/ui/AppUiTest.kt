package com.miz.alitheiasread.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.miz.alitheiasread.data.AppDatabase
import com.miz.alitheiasread.data.Book
import com.miz.alitheiasread.data.BookFormat
import com.miz.alitheiasread.data.BookRepository
import com.miz.alitheiasread.data.BookSource
import com.miz.alitheiasread.network.OpenLibraryResponse
import com.miz.alitheiasread.network.OpenLibraryService
import com.miz.alitheiasread.ui.detail.BookDetailScreen
import com.miz.alitheiasread.ui.library.LibraryScreen
import com.miz.alitheiasread.ui.theme.AlitheiasReadTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AppUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: AppDatabase
    private lateinit var repo: BookRepository

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
        repo = BookRepository(
            db,
            db.bookDao(),
            object : OpenLibraryService {
                override suspend fun search(query: String, limit: Int, fields: String): OpenLibraryResponse =
                    OpenLibraryResponse()
            },
            db.readingSessionDao(),
            db.memoDao()
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun libraryShowsEmptyState() {
        composeRule.setContent { AlitheiasReadTheme { LibraryScreen(repo, onOpenBook = {}, onSettings = {}, onAdd = {}) } }
        composeRule.onNodeWithText("No books found").assertIsDisplayed()
    }

    @Test
    fun librarySpineHasAccessibleDescription() {
        runBlocking {
            repo.add(Book(title = "Moby Dick", author = "Melville", source = BookSource.MANUAL, format = BookFormat.NONE))
        }
        composeRule.setContent { AlitheiasReadTheme { LibraryScreen(repo, onOpenBook = {}, onSettings = {}, onAdd = {}) } }
        composeRule.onNodeWithContentDescription("Book: Moby Dick by Melville").assertIsDisplayed()
    }

    @Test
    fun detailRatingPersists() {
        val id = runBlocking {
            repo.add(Book(title = "Moby Dick", author = "Melville", source = BookSource.MANUAL, format = BookFormat.NONE))
        }
        composeRule.setContent {
            AlitheiasReadTheme { BookDetailScreen(repo, id, onBack = {}, onRead = {}, onTimer = {}) }
        }
        composeRule.onNodeWithContentDescription("5 stars").performClick()
        composeRule.waitForIdle()
        val rating = runBlocking { repo.getBook(id)!!.rating }
        assertEquals(5, rating)
    }
}
