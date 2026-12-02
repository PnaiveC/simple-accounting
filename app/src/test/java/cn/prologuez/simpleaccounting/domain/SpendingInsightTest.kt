package cn.prologuez.simpleaccounting.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpendingInsightTest {
    @Test
    fun `日均支出四舍五入到分`() {
        assertEquals(1_122L, dailyAverageCents(12_345L, 11))
        assertEquals(0L, dailyAverageCents(0L, 11))
        assertEquals(0L, dailyAverageCents(1_000L, 0))
    }

    @Test
    fun `短月按双方共有天数比较日均仍截至当天`() {
        for ((year, endDay) in listOf(2026 to 28, 2028 to 29)) {
            val today = LocalDate.of(year, 3, 31)
            val month = YearMonth.from(today)
            val insight = buildSpendingInsight(
                month, today,
                listOf(expense(month.atDay(endDay), 3_100L), expense(today, 3_100L)),
                listOf(expense(month.minusMonths(1).atDay(endDay), 1_500L)),
            )
            assertEquals(month.atDay(endDay), insight.period.end)
            assertEquals(month.minusMonths(1).atDay(endDay), insight.previousPeriod.end)
            assertEquals(3_100L, insight.period.expenseCents)
            assertEquals(1_500L, insight.previousPeriod.expenseCents)
            assertEquals(200L, insight.dailyAverageCents)
            assertEquals(31, insight.daysInScope)
        }
    }

    @Test
    fun `历史月跨年比较双方整月`() {
        val month = YearMonth.of(2026, 1)
        val insight = buildSpendingInsight(
            month, LocalDate.of(2026, 3, 1),
            listOf(expense(month.atEndOfMonth(), 31_000L)),
            listOf(expense(LocalDate.of(2025, 12, 31), 40_000L)),
        )
        assertEquals(InsightScope.FULL_MONTH, insight.scope)
        assertEquals(LocalDate.of(2025, 12, 1), insight.previousPeriod.start)
        assertEquals(LocalDate.of(2025, 12, 31), insight.previousPeriod.end)
        assertEquals(1_000L, insight.dailyAverageCents)
        assertEquals(-23L, insight.allExpenses.percentChange)
    }

    @Test
    fun `两边排除各自一次性支出，工资本身不计入支出`() {
        val today = LocalDate.of(2026, 12, 10)
        val month = YearMonth.from(today)
        val previous = month.minusMonths(1).atDay(10)
        val insight = buildSpendingInsight(
            month, today,
            listOf(
                expense(today, 60_000L), expense(today, 32_000L, marked = true),
                expense(today, 800_000L).copy(type = EntryType.INCOME),
            ),
            listOf(expense(previous, 60_000L), expense(previous, 5_000L, marked = true)),
        )
        assertEquals(92_000L, insight.period.expenseCents)
        assertEquals(27_000L, insight.allExpenses.differenceCents)
        assertEquals(42L, insight.allExpenses.percentChange)
        assertEquals(1, insight.period.oneTimeExpenseCount)
        assertEquals(5_000L, insight.previousPeriod.oneTimeExpenseCents)
        assertEquals(SpendingComparison(60_000L, 60_000L), insight.withoutOneTimeExpenses)
        assertEquals(9_200L, insight.dailyAverageCents)
    }

    @Test
    fun `排除后前月为零时仍有差额但无变化率`() {
        val today = LocalDate.of(2026, 9, 11)
        val month = YearMonth.from(today)
        val previous = month.minusMonths(1).atDay(1)
        val insight = buildSpendingInsight(
            month, today, listOf(expense(today, 2_000L)), listOf(expense(previous, 100L, marked = true)),
        )
        val adjusted = requireNotNull(insight.withoutOneTimeExpenses)
        assertEquals(2_000L, adjusted.differenceCents)
        assertNull(adjusted.percentChange)
        assertNull(buildSpendingInsight(month, today, emptyList(), emptyList()).withoutOneTimeExpenses)
    }

    private fun expense(date: LocalDate, cents: Long, marked: Boolean = false) = EntryRecord(
        id = 1L, type = EntryType.EXPENSE, amountCents = cents, categoryId = 1L, note = "",
        date = date, createdAtMillis = 0L, updatedAtMillis = 0L, isOneTimeExpense = marked,
    )
}
