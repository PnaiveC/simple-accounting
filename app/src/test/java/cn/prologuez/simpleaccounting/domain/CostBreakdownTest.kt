package cn.prologuez.simpleaccounting.domain

import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class CostBreakdownTest {
    private val year = ReportPeriod(ReportPeriodType.YEAR, YearMonth.of(2026, 7))
    private val row = ReportEntry(1, EntryType.EXPENSE, 2000, 2, year.startDate, setOf(1, 2, 3), note = "房租")
    private val entries = listOf(
        row, row.copy(id = 2, planId = 5, date = year.startDate.plusMonths(2), nonRoutine = true),
        row.copy(id = 3, type = EntryType.INCOME), row.copy(id = 4, returnKind = ReturnKind.REFUND),
        row.copy(id = 5, date = year.startDate.minusDays(1)), row.copy(id = 6, date = year.endDate),
        row.copy(id = 7, tagIds = emptySet()),
    )

    private fun report(filters: ReportFilters = ReportFilters()) = buildReport(
        year, year.anchorMonth.atDay(1), entries, emptyMap(),
        mapOf(1L to "生活", 2L to "固定开销", 3L to "固定开销"), filters, ReportDimension.TAG, EntryType.EXPENSE,
    )

    @Test fun yearlyCostsDeduplicateFixedTagsAndReconcileWithGrossSpending() {
        val result = report()
        val (daily, occasional, fixed) = result.costs
        assertEquals(result.overview.expenseCents, daily.total + occasional.total)
        assertEquals(4000L, daily.total)
        assertEquals(2000L, occasional.total)
        assertEquals(4000L, fixed.total)
        assertEquals(listOf(2L, 1L), fixed.entries.map { it.id })
        assertEquals("房租", fixed.entries.last().note)
    }

    @Test fun breakdownHonorsPlanAndDirection() {
        assertTrue(report(ReportFilters(type = EntryType.INCOME)).costs.isEmpty())
        val (daily, occasional, fixed) = report(ReportFilters(type = EntryType.EXPENSE, planId = 5)).costs
        assertEquals(0L, daily.total)
        assertEquals(2000L, occasional.total)
        assertEquals(2000L, fixed.total)
    }
}
