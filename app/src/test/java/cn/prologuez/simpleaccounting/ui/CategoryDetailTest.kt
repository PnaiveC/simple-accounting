package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.*
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class CategoryDetailTest {
    private val month = YearMonth.of(2026, 3)
    private val row = EntryRecord(1, EntryType.EXPENSE, 2000, 1, "午饭", month.atDay(1), 0, 0)
    private val old = row.copy(id = 2, date = month.minusMonths(1).atDay(1))

    @Test fun drillDownReconcilesWithCommonDayTotalsAndExcludesReturnsAndIncome() {
        val report = requireNotNull(monthlyComparison(month, month.atEndOfMonth(), listOf(
            row, row.copy(id = 3, amountCents = 1900), row.copy(id = 4, isOneTimeExpense = true),
            row.copy(id = 5, date = month.atDay(31)), row.copy(id = 6, type = EntryType.INCOME),
            row.copy(id = 7, refundOf = 1, returnKind = ReturnKind.REFUND),
            old, old.copy(id = 8, categoryId = 2), row.copy(id = 9, categoryId = 3),
        )))
        val main = report.categories.first()
        assertEquals(3, main.current.small.size)
        assertEquals(1, main.current.nonRoutine.size)
        assertEquals(listOf(4L, 3L, 1L), main.current.entries.map { it.id })
        assertEquals(4000L, main.frequencyEffect)
        assertEquals(-100L, main.averageEffect)
        assertEquals("主要是笔数增加", main.explanation())
        assertEquals(report.insight.allExpenses.differenceCents, report.categories.sumOf { it.delta })
        assertEquals(report.current.last(), report.categories.sumOf { it.current.total })
        assertEquals(report.previous.last(), report.categories.sumOf { it.previous.total })
        assertEquals("本期无此类支出", report.categories.single { it.categoryId == 2L }.explanation())
        assertEquals("上期无此类支出", report.categories.single { it.categoryId == 3L }.explanation())
    }

    @Test fun attributionUsesUnroundedPreviousAverageAndPreservesEveryCent() {
        val prior = PurchaseGroup(listOf(old, old.copy(amountCents = 2001)))
        val less = CategoryChange(1, PurchaseGroup(listOf(row)), prior)
        assertEquals(-2001L, less.frequencyEffect)
        assertEquals(0L, less.averageEffect)
        val more = CategoryChange(1, PurchaseGroup(List(4) { row.copy(amountCents = 3000) }), prior)
        assertEquals(4001L, more.frequencyEffect)
        assertEquals(3998L, more.averageEffect)
        val even = CategoryChange(1, PurchaseGroup(listOf(row.copy(amountCents = 4001))), prior)
        assertEquals("笔数与笔均变化相抵", even.explanation())
        assertEquals("主要是笔均下降", CategoryChange(1, PurchaseGroup(listOf(row, row)), prior).explanation())
        assertNull(CategoryChange(1, PurchaseGroup(emptyList()), prior).frequencyEffect)
    }
}
