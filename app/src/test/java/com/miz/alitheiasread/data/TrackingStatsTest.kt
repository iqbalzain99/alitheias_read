package com.miz.alitheiasread.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackingStatsTest {

    @Test
    fun computeStreak_countsConsecutiveDays() {
        assertEquals(3, computeStreak(setOf(1L, 2L, 3L), today = 3L))
    }

    @Test
    fun computeStreak_allowsGapToday() {
        assertEquals(2, computeStreak(setOf(1L, 2L), today = 3L))
    }

    @Test
    fun computeStreak_brokenStreak() {
        assertEquals(1, computeStreak(setOf(1L, 3L), today = 3L))
    }

    @Test
    fun computeStreak_empty() {
        assertEquals(0, computeStreak(emptySet(), today = 3L))
    }

    @Test
    fun computeLongestStreak() {
        assertEquals(3, computeLongestStreak(setOf(1L, 2L, 5L, 6L, 7L)))
    }
}
