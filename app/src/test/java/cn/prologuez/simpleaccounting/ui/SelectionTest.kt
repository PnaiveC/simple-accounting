package cn.prologuez.simpleaccounting.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionTest {

    @Test
    fun `勾选与取消勾选`() {
        var selected = toggleSelection(emptySet(), 1L)
        assertEquals(setOf(1L), selected)

        selected = toggleSelection(selected, 2L)
        assertEquals(setOf(1L, 2L), selected)

        selected = toggleSelection(selected, 1L)
        assertEquals(setOf(2L), selected)

        selected = toggleSelection(selected, 2L)
        assertTrue(selected.isEmpty())
    }

    @Test
    fun `重复勾选同一条不会重复计数`() {
        val selected = toggleSelection(toggleSelection(emptySet(), 7L), 7L)

        assertTrue(selected.isEmpty())
    }
}
