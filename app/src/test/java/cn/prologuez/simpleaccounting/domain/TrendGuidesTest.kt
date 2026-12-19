package cn.prologuez.simpleaccounting.domain

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrendGuidesTest {
    private val march = ReportPeriod(ReportPeriodType.MONTH, YearMonth.of(2024, 3))
    private val points = List(31) { ReportTrendPoint(it.toString(), 200, if (it == 0) 1001 else 0) }

    @Test
    fun includesZeroDaysButExcludesFutureDays() {
        val guides = trendGuides(march, march.startDate.plusDays(3), points, emptyList(), ReportFilters(), 31000)
        assertEquals(250L, guides.average)
        assertEquals(0L, guides.median)
        assertEquals(1000L, guides.budget)
        assertEquals(4, guides.previous.size)
    }

    @Test
    fun shortPriorMonthStopsAtLeapDayAndUsesSameFilters() {
        val entry = ReportEntry(1, EntryType.EXPENSE, 500, 1, march.startDate.minusDays(1), emptySet(), true)
        val guides = trendGuides(march, march.endDate, points,
            listOf(entry, entry.copy(nonRoutine = false), entry.copy(categoryId = 2)),
            ReportFilters(categoryIds = setOf(1), type = EntryType.EXPENSE, nonRoutine = true), 0)
        assertEquals(29, guides.previous.size)
        assertEquals(500L, guides.previous.last())
        assertNull(guides.budget)
    }

    @Test
    fun budgetLineRequiresTheEntireLivingExpenseScopeWithoutReturns() {
        val expense = ReportEntry(1, EntryType.EXPENSE, 500, 1, march.startDate, emptySet())
        fun budget(other: ReportEntry, filters: ReportFilters = ReportFilters()): Long? {
            val report = buildReport(march, march.endDate, listOf(expense, other), emptyMap(), emptyMap(),
                filters, ReportDimension.CATEGORY, EntryType.EXPENSE)
            return trendGuides(march, march.endDate, report.trend, emptyList(), filters, 31000,
                report.budgetComparable).budget
        }
        val special = expense.copy(id = 2, planId = 7)
        assertNull(budget(special))
        assertNull(budget(expense.copy(returnKind = ReturnKind.REFUND)))
        assertNull(budget(expense, ReportFilters(categoryIds = setOf(1))))
        assertNull(budget(expense, ReportFilters(minimumAmountCents = 1)))
        assertNull(budget(expense, ReportFilters(type = EntryType.EXPENSE, nonRoutine = false)))
        assertEquals(1000L, budget(special, ReportFilters(type = EntryType.EXPENSE, planId = 0)))
        assertEquals(1000L, budget(special.copy(date = march.startDate.minusDays(1))))
    }

    @Test
    fun incomeAndAnnualViewsDoNotUseMonthlyBudget() {
        val annual = march.withType(ReportPeriodType.YEAR)
        val entry = ReportEntry(1, EntryType.INCOME, 700, 1, march.startDate.minusYears(1), emptySet())
        val income = trendGuides(annual, march.startDate, points, listOf(entry),
            ReportFilters(type = EntryType.INCOME), 31000)
        assertEquals(200L, income.average)
        assertEquals(200L, income.median)
        assertEquals(listOf(0L, 0L, 700L), income.previous)
        assertNull(income.budget)
        val expense = trendGuides(annual, march.startDate.minusDays(1), points, emptyList(), ReportFilters(), 31000)
        assertEquals(501L, expense.median)
        assertNull(expense.budget)
        assertNull(trendGuides(march, march.endDate, points, emptyList(),
            ReportFilters(type = EntryType.INCOME), 31000).budget)
    }
}
