package cn.prologuez.simpleaccounting.domain

import cn.prologuez.simpleaccounting.ui.buildMonthOverview
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReturnsTest {
    @Test fun categoryBudgetUsesOnlyItsOwnReturnsAndExcludesFutureDates() {
        val day = LocalDate.of(2026, 2, 1)
        val purchase = EntryRecord(1, EntryType.EXPENSE, 8000, 1, "", day, 0, 0)
        val back = purchase.copy(id = 2, amountCents = 2000, refundOf = 1, returnKind = ReturnKind.REFUND)
        val other = purchase.copy(id = 3, categoryId = 2, amountCents = 500)
        val future = back.copy(id = 4, date = day.plusDays(1))
        val state = buildMonthOverview(YearMonth.from(day), day, listOf(purchase, back, other, future),
            categories = listOf(Category(1, "吃饭", EntryType.EXPENSE), Category(2, "出行", EntryType.EXPENSE)),
            limits = mapOf(1L to 7000L, 2L to 900L))
        assertEquals(6500L, state.totals.budgetSpent)
        assertEquals(listOf(6000L, 500L), state.categoryLimits.map { it.spent })
        assertEquals(2000L, state.totals.refundCents)
    }

    @Test fun crossMonthReturnDoesNotInflateIncomeOrBudget() {
        val day = LocalDate.of(2026, 1, 2)
        val month = YearMonth.from(day)
        val original = EntryRecord(1, EntryType.EXPENSE, 5000, 1, "鞋", day.minusMonths(1), 0, 0)
        val back = original.copy(id = 2, date = day, refundOf = 1, note = "", returnKind = ReturnKind.REFUND)
        val expense = original.copy(id = 3, date = day, amountCents = 1000)
        val state = buildMonthOverview(month, day, listOf(back, expense), listOf(original), budgetCents = 2900,
            categories = listOf(Category(1, "鞋", EntryType.EXPENSE, isArchived = true)))
        assertEquals(-4000L, state.categoryLimits.single().netCents)
        assertEquals(0L, state.categoryLimits.single().spent)
        assertEquals(0L, state.totals.incomeCents)
        assertEquals(-4000L, state.totals.netCents)
        assertEquals(4000L, state.totals.balanceCents)
        assertEquals(100L, state.pace.dailyAvailable)
        assertTrue(EntryCsv.build(listOf(back), emptyMap()).contains("退款,未分类,原支出 #1,50.00"))
        val rows = listOf(back, expense).map {
            ReportEntry(it.id, it.type, it.amountCents, 1, day, emptySet(),
                returnKind = it.returnKind)
        }
        val report = buildReport(ReportPeriod(ReportPeriodType.MONTH, month), day, rows,
            emptyMap(), emptyMap(), ReportFilters(), ReportDimension.CATEGORY, EntryType.EXPENSE)
        assertEquals(4000L, report.overview.balanceCents)
        assertEquals(4000L, report.dailyRows.single().balanceCents)
        assertEquals(1000L, report.trend[1].expenseCents)
        assertEquals(1000L, report.shares.single().amountCents)
    }
}
