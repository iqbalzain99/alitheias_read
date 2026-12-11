package com.miz.alitheiasread.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TagsTest {

    @Test
    fun parseTags_emptyInput() {
        assertEquals(emptyList<String>(), parseTags(""))
        assertEquals(emptyList<String>(), parseTags("  , ,, "))
    }

    @Test
    fun parseTags_trimsLowercasesAndDropsDuplicates() {
        assertEquals(listOf("fantasy", "sci-fi"), parseTags(" Fantasy , FANTASY, sci-fi "))
    }

    @Test
    fun parseTags_trailingCommas() {
        assertEquals(listOf("a", "b"), parseTags("a,b,,"))
    }

    @Test
    fun normalizeTags_roundTrips() {
        assertEquals("fantasy,sci-fi", normalizeTags(" Fantasy , fantasy,Sci-Fi "))
        assertEquals("", normalizeTags(" , "))
        assertEquals("a,b", normalizeTags(normalizeTags("A, a, B")))
    }
}
