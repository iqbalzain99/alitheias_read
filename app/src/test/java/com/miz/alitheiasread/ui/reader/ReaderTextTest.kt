package com.miz.alitheiasread.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class ReaderTextTest {

    @Test
    fun fileName_isStableAndUrlSpecific() {
        val url = "https://archive.org/download/book/book_djvu.txt"
        assertEquals(ReaderText.fileName(url), ReaderText.fileName(url))
        assertNotEquals(ReaderText.fileName(url), ReaderText.fileName("$url?x=1"))
        assertTrue(ReaderText.fileName(url).endsWith(".txt"))
    }

    @Test
    fun readText_decodesUtf8() {
        val text = "Héllo — wörld"
        val read = ReaderText.readText(ByteArrayInputStream(text.toByteArray()))
        assertEquals(text, read)
    }

    @Test
    fun readText_acceptsFileAtCap() {
        val bytes = ByteArray(ReaderText.MAX_BYTES) { 'a'.code.toByte() }
        assertEquals(ReaderText.MAX_BYTES, ReaderText.readText(ByteArrayInputStream(bytes)).length)
    }

    @Test
    fun readText_rejectsFileOverCap() {
        val bytes = ByteArray(ReaderText.MAX_BYTES + 1) { 'a'.code.toByte() }
        val error = assertThrows(IOException::class.java) {
            ReaderText.readText(ByteArrayInputStream(bytes))
        }
        assertEquals(ReaderText.TOO_LARGE, error.message)
    }
}
