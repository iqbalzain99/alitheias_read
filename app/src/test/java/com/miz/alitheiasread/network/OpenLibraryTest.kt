package com.miz.alitheiasread.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenLibraryTest {

    @Test
    fun normalizeIsbn_acceptsValidIsbn10And13() {
        assertEquals("0306406152", normalizeIsbn("0306406152"))
        assertEquals("9780306406157", normalizeIsbn("9780306406157"))
    }

    @Test
    fun normalizeIsbn_stripsSpacesAndDashes() {
        assertEquals("0306406152", normalizeIsbn("0-306-40615-2"))
        assertEquals("9780306406157", normalizeIsbn("978 0 306 40615 7"))
    }

    @Test
    fun normalizeIsbn_acceptsTrailingX() {
        assertEquals("097522980X", normalizeIsbn("097522980x"))
        assertEquals("097522980X", normalizeIsbn("0-9752298-0-X"))
    }

    @Test
    fun normalizeIsbn_rejectsWrongLengthsAndLetters() {
        assertNull(normalizeIsbn(""))
        assertNull(normalizeIsbn("123456789"))
        assertNull(normalizeIsbn("12345678901"))
        assertNull(normalizeIsbn("12345678901234"))
        assertNull(normalizeIsbn("abcdefghij"))
        assertNull(normalizeIsbn("12345X7890"))
    }

    @Test
    fun searchQuery_wrapsIsbnAndLeavesFreeTextAlone() {
        assertEquals("isbn:9780306406157", searchQuery("978-0-306-40615-7"))
        assertEquals("isbn:097522980X", searchQuery("0 9752298 0 x"))
        assertEquals("the hobbit", searchQuery("the hobbit"))
    }

    @Test
    fun editionLine_showsIsbnAndPagesWhenPresent() {
        val doc = OpenLibraryDoc(coverId = 1, pagesMedian = 412, isbn = listOf("9780306406157"))
        assertEquals("9780306406157 · 412 pages", doc.editionLine)
        assertNull(OpenLibraryDoc().editionLine)
    }
}
