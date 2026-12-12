package cn.prologuez.simpleaccounting.domain

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BudgetPaceTest {
    private val month = YearMonth.of(2026, 12)
    private val today = month.atDay(12)

    @Test fun projectsFromUnroundedSpendAndFloorsAllowance() {
        assertEquals(BudgetPace(12, 31, 12500, 7894, 387500), budgetPace(month, today, 300000, 150000))
        assertEquals(3L, budgetPace(month, today, 100, 1).projectedSpend)
        assertEquals(0L, budgetPace(month, today, 100, 100).dailyAvailable)
        assertEquals(0L, budgetPace(month, today, 100, 120).dailyAvailable)
        assertNull(budgetPace(month, today, 0, 100).dailyAvailable)
    }

    @Test fun respectsMonthBoundaries() {
        val feb = YearMonth.of(2028, 2)
        assertEquals(BudgetPace(28, 29, 10, 20, 290), budgetPace(feb, feb.atDay(28), 300, 280))
        assertEquals(BudgetPace(29, 29, 10, null, null), budgetPace(feb, feb.atEndOfMonth(), 300, 290))
        assertEquals(BudgetPace(0, 29, null, null, null), budgetPace(feb, today, 300, 0))
        assertEquals(BudgetPace(31, 31, 10, null, null), budgetPace(month, feb.atDay(1), 500, 310))
    }
}
