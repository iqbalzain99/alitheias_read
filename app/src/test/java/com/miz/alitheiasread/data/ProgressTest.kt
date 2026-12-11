package com.miz.alitheiasread.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressTest {

    @Test
    fun loggedPagesAdvanceProgressByTheirShareOfTheBook() {
        assertEquals(100f / 351f, advancedProgress(0f, 100, 351), 0.0001f)
        assertEquals(0.5f + 50f / 400f, advancedProgress(0.5f, 50, 400), 0.0001f)
    }

    @Test
    fun progressNeverPassesAFullBook() {
        assertEquals(1f, advancedProgress(0.9f, 100, 100), 0.0001f)
        assertEquals(1f, advancedProgress(1f, 5, 100), 0.0001f)
    }

    @Test
    fun unknownPageCountOrEmptySessionLeavesProgressAlone() {
        assertEquals(0.3f, advancedProgress(0.3f, 100, 0), 0f)
        assertEquals(0.3f, advancedProgress(0.3f, 0, 351), 0f)
    }
}
