package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.*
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
        val ledger = buildMonthOverview(month, month.plusMonths(2).atDay(1),
            listOf(row, row.copy(date = month.atDay(31))), listOf(row.copy(date = month.atDay(5).minusMonths(1))))
        assertEquals(ledger.insight, historical.insight)
        assertEquals(1200L, ledger.totals.expenseCents)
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

    @Test fun reportAndLedgerAgreeOnConsumptionAndCashReturnsAcrossPlans() {
        val month = java.time.YearMonth.of(2026, 3)
        val date = month.atDay(5)
        val expense = EntryRecord(1, EntryType.EXPENSE, 1000, 1, "", date, 0, 0)
        val rows = listOf(expense, expense.copy(id = 2, planId = 5),
            expense.copy(id = 3, type = EntryType.INCOME, amountCents = 4000),
            expense.copy(id = 4, refundOf = 1, returnKind = ReturnKind.REFUND, amountCents = 300),
            expense.copy(id = 5, refundOf = 2, planId = 5, returnKind = ReturnKind.ADVANCE, amountCents = 150),
            expense.copy(id = 6, date = date.plusDays(1)))
        val ledger = buildMonthOverview(month, date, rows)
        val report = buildReport(ReportPeriod(ReportPeriodType.MONTH, month), date, rows.map {
            ReportEntry(it.id, it.type, it.amountCents, it.categoryId, it.date, emptySet(),
                returnKind = it.returnKind, planId = it.planId)
        }, emptyMap(), emptyMap(), ReportFilters(), ReportDimension.CATEGORY, EntryType.EXPENSE)
        assertEquals(700L, ledger.living.budgetSpent)
        assertEquals(1550L, ledger.totals.netCents)
        assertEquals(ledger.totals.expenseCents, report.trend.sumOf { it.expenseCents })
        assertEquals(ledger.totals.balanceCents, report.overview.balanceCents)
        assertEquals(ledger.totals.returnedCents, report.dailyRows.single().returnedCents)
        assertEquals(300L, report.overview.refundCents)
    }

    @Test fun balancePreservesDeficitAndCents() {
        assertEquals("−0.01", MonthTotals(99, 100).balanceLabel())
        assertEquals("0.00", MonthTotals(100, 100).balanceLabel())
        assertEquals("3.20", MonthTotals(421, 101).balanceLabel())
    }
}
