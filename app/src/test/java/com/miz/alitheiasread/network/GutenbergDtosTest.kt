package com.miz.alitheiasread.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GutenbergDtosTest {

    @Test
    fun plainTextUrl_prefersHttps() {
        val book = GutenbergBook(
            formats = mapOf(
                "text/plain; charset=us-ascii" to "http://www.gutenberg.org/files/84/84-0.txt",
                "text/plain" to "https://www.gutenberg.org/ebooks/84.txt.utf-8"
            )
        )
        assertEquals("https://www.gutenberg.org/ebooks/84.txt.utf-8", book.plainTextUrl)
    }

    @Test
    fun plainTextUrl_fallsBackToHttp() {
        val book = GutenbergBook(
            formats = mapOf("text/plain" to "http://www.gutenberg.org/files/84/84-0.txt")
        )
        assertEquals("http://www.gutenberg.org/files/84/84-0.txt", book.plainTextUrl)
    }

    @Test
    fun plainTextUrl_nullWhenNoText() {
        val book = GutenbergBook(formats = mapOf("image/jpeg" to "https://x/j.jpg"))
        assertNull(book.plainTextUrl)
    }

    @Test
    fun authorName_fallsBackToUnknown() {
        assertEquals("Unknown", GutenbergBook().authorName)
    }

    @Test
    fun coverImageUrl_picksJpeg() {
        val book = GutenbergBook(
            formats = mapOf(
                "image/jpeg" to "https://x/j.jpg",
                "text/plain" to "https://x/t.txt"
            )
        )
        assertEquals("https://x/j.jpg", book.coverImageUrl)
    }
}
