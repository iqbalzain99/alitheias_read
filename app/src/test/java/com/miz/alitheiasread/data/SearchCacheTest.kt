package com.miz.alitheiasread.data

import com.miz.alitheiasread.network.OpenLibraryDoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SearchCacheTest {

    @Before
    fun setUp() = SearchCache.clear()

    private fun docs(key: String) = listOf(OpenLibraryDoc(key = key, title = key))

    @Test
    fun missReturnsNull() = assertNull(SearchCache.get("dune"))

    @Test
    fun hitReturnsTheSameListAfterPut() {
        val results = docs("dune")
        SearchCache.put("dune", results)
        assertSame(results, SearchCache.get("dune"))
    }

    @Test
    fun thirtyThirdQueryEvictsLeastRecentlyUsed() {
        for (i in 1..32) SearchCache.put("q$i", docs("q$i"))
        SearchCache.get("q1") // touch q1, so q2 is now the least recently used
        SearchCache.put("q33", docs("q33"))

        assertNull(SearchCache.get("q2"))
        assertTrue(SearchCache.get("q1") != null)
        assertTrue(SearchCache.get("q33") != null)
    }

    @Test
    fun lastReturnsMostRecentQueryAndResults() {
        val results = docs("dune")
        SearchCache.rememberLast("Dune Herbert", results)

        val last = SearchCache.last()
        assertEquals("Dune Herbert", last?.first)
        assertSame(results, last?.second)
    }
}
