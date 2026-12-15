package cn.prologuez.simpleaccounting.domain

import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class SceneTest {
    private val month = YearMonth.of(2026, 6)
    private val first = month.atDay(11).toEpochDay()
    private val trip = Scene("2026-06", 1, first, first + 4, true, true, 180000, 150000, 150000)

    @Test fun selectionAndNormalDaysAreIndependent() {
        val scenes = listOf(trip)
        assertEquals(1L, scenes.defaultPlan(month.atDay(15)))
        assertEquals(0L, scenes.defaultPlan(month.atDay(16)))
        val row = EntryRecord(1, EntryType.EXPENSE, 150000, 1, "", month.atDay(10), 0, 0)
        val rows = listOf(row, row.copy(date = month.atDay(11)), row.copy(planId = 1))
        assertEquals(LivingCost(25, 6000, 180000), livingCost(month, month.atEndOfMonth(), scenes, rows))
        assertNull(livingCost(month, month.atDay(1), listOf(trip.copy(start = first - 10)), rows))
        assertEquals(30, livingCost(month, month.atEndOfMonth(), listOf(trip.copy(exclude = false)), rows)?.days)
    }

    @Test fun recomputeFromOriginal() {
        assertEquals(150000L, suggestion(trip.original, 30, 5))
        assertEquals(162000L, suggestion(trip.original, 30, 3))
    }
}
