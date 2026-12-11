package com.miz.alitheiasread.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaginationTest {

    @Test
    fun emptyTextHasNoPages() {
        assertEquals(emptyList<Int>(), paginateText("") { 0 })
    }

    @Test
    fun textShorterThanOnePageIsOnePage() {
        assertEquals(listOf(0), paginateText("hello") { 5 })
    }

    @Test
    fun exactPageBoundaryDoesNotAddAnEmptyLastPage() {
        assertEquals(listOf(0, 5), paginateText("abcdefghij") { start -> (start + 5).coerceAtMost(10) })
    }

    @Test
    fun pagesCoverTheTextWithoutGaps() {
        val text = "one two three four five six seven"
        val starts = paginateText(text) { start -> (start + 9).coerceAtMost(text.length) }
        assertEquals(0, starts.first())
        assertTrue(starts.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun backOffNeverCutsInsideAWord() {
        val text = " alpha beta gamma delta epsilon"
        for (cut in 0..text.length) {
            val result = backOffToWord(text, cut)
            val isBoundary = result == 0 || result == text.length ||
                text[result - 1].isWhitespace() || text[result].isWhitespace()
            assertTrue("cut $cut -> $result split a word", isBoundary)
        }
    }

    @Test
    fun backOffMovesToPreviousSpace() {
        // "hello world": cutting inside "world" lands after "hello ".
        assertEquals(6, backOffToWord("hello world", 8))
        assertEquals(6, backOffToWord("hello world", 10))
    }

    @Test
    fun pageForOffsetMapsToContainingPage() {
        val starts = listOf(0, 100, 200, 300)
        assertEquals(0, pageForOffset(0, starts))
        assertEquals(0, pageForOffset(99, starts))
        assertEquals(1, pageForOffset(100, starts))
        assertEquals(3, pageForOffset(10_000, starts))
        assertEquals(0, pageForOffset(5, emptyList()))
    }

    @Test
    fun offsetRestoresAfterPageCountChanges() {
        val before = listOf(0, 100, 200, 300)
        val after = listOf(0, 60, 120, 180, 240)
        val saved = 150
        assertEquals(1, pageForOffset(saved, before))
        assertEquals(2, pageForOffset(saved, after))
    }

    @Test
    fun progressMapsToThePageThatEndsThere() {
        val count = 10
        assertEquals(0, pageForProgress(0f, count))
        assertEquals(4, pageForProgress(5f / count, count))
        assertEquals(9, pageForProgress(1f, count))
        assertEquals(0, pageForProgress(0.7f, 1))
        assertEquals(2f / 10f, progressForPage(1, 10), 0.0001f)
    }

    @Test
    fun giantWordStillAdvancesByAtLeastOneChar() {
        val text = "a".repeat(50)
        val starts = paginateText(text) { start -> (start + 10).coerceAtMost(text.length) }
        assertEquals(listOf(0, 10, 20, 30, 40), starts)
    }

    @Test
    fun progressNeverExceedsOneEvenWithAStalePageIndex() {
        assertEquals(1f, progressForPage(9, 3), 0.0001f)
        assertEquals(0.5f, progressForPage(0, 2), 0.0001f)
    }
}
