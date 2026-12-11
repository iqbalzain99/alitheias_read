package com.miz.alitheiasread.data

import com.miz.alitheiasread.network.OpenLibraryDoc
import org.junit.Assert.assertEquals
import org.junit.Test

class BookMetadataTest {

    private fun book() = Book(
        id = 7,
        title = "Dune",
        author = "Frank Herbert",
        source = BookSource.MANUAL,
        format = BookFormat.NONE,
        rating = 5,
        note = "my note",
        review = "my review",
        status = BookStatus.FINISHED,
        progress = 0.5f,
        favorite = true,
        coverUrl = "https://local/cover.jpg",
        pageCount = 100,
        isbn = "0306406152",
        finishedAt = 123L
    )

    @Test
    fun fillsOnlyBlankMetadata() {
        val local = book().copy(coverUrl = null, pageCount = 0, isbn = null)
        val doc = OpenLibraryDoc(
            coverId = 42,
            pagesMedian = 412,
            isbn = listOf("9780306406157")
        )
        val merged = local.withRemoteMetadata(doc)
        assertEquals("https://covers.openlibrary.org/b/id/42-M.jpg", merged.coverUrl)
        assertEquals(412, merged.pageCount)
        assertEquals("9780306406157", merged.isbn)
    }

    @Test
    fun emptyRemoteValuesNeverOverwriteLocalData() {
        val local = book()
        val merged = local.withRemoteMetadata(OpenLibraryDoc())
        assertEquals(local, merged)
    }

    @Test
    fun zeroPageCountIsTreatedAsMissing() {
        val local = book().copy(pageCount = 0)
        assertEquals(0, local.withRemoteMetadata(OpenLibraryDoc(pagesMedian = 0)).pageCount)
    }

    @Test
    fun userOwnedFieldsAreNeverTouched() {
        val local = book()
        val doc = OpenLibraryDoc(coverId = 99, pagesMedian = 999, isbn = listOf("1111111111"))
        val merged = local.withRemoteMetadata(doc)
        assertEquals(local.title, merged.title)
        assertEquals(local.author, merged.author)
        assertEquals(local.rating, merged.rating)
        assertEquals(local.note, merged.note)
        assertEquals(local.review, merged.review)
        assertEquals(local.status, merged.status)
        assertEquals(local.progress, merged.progress)
        assertEquals(local.favorite, merged.favorite)
        assertEquals(local.finishedAt, merged.finishedAt)
        assertEquals(local.addedAt, merged.addedAt)
    }
}
