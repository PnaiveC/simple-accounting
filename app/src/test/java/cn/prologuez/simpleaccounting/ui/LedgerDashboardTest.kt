package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.MonthTotals
import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerDashboardTest {
    @Test fun comparisonUsesCommonDaysAndKeepsNegativeChanges() {
        val month = java.time.YearMonth.of(2026, 3)
        val row = cn.prologuez.simpleaccounting.domain.EntryRecord(
            1, cn.prologuez.simpleaccounting.domain.EntryType.EXPENSE, 600, 1, "", month.atDay(5), 0, 0, true,
        )
        val data = requireNotNull(monthlyComparison(month, month.atEndOfMonth(), listOf(
            row, row.copy(date = month.atDay(31)), row.copy(categoryId = 2, date = month.atDay(5).minusMonths(1)),
        )))
        val historical = requireNotNull(monthlyComparison(month, month.plusMonths(2).atDay(1),
            listOf(row, row.copy(date = month.atDay(31)), row.copy(date = month.atDay(5).minusMonths(1)))))
        assertEquals(28, historical.insight.period.end.dayOfMonth)
        assertEquals(28, historical.insight.previousPeriod.end.dayOfMonth)
        assertEquals(600L, historical.current.last())
        val firstMonth = requireNotNull(monthlyComparison(month, month.atDay(15), listOf(row)))
        assertEquals(false, firstMonth.comparable)
        assertEquals(600L, firstMonth.current.last())
        assertEquals(true, data.comparable)
        assertEquals(29, data.current.size)
        assertEquals(600L, data.current.last())
        assertEquals(600L, data.previous.last())
        assertEquals(mapOf(1L to 600L, 2L to -600L), data.changes.toMap())
        assertEquals(0L, data.insight.withoutOneTimeExpenses?.differenceCents)
    }

    @Test fun balancePreservesDeficitAndCents() {
        assertEquals("−0.01", MonthTotals(99, 100).balanceLabel())
        assertEquals("0.00", MonthTotals(100, 100).balanceLabel())
        assertEquals("3.20", MonthTotals(421, 101).balanceLabel())
    }
}
