package cn.prologuez.simpleaccounting.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * B2/B5：觉察视图的口径——本月 vs 上月、日均支出。
 */
class SpendingInsightTest {

    private val today = LocalDate.of(2026, 9, 11)
    private val september = YearMonth.of(2026, 9)

    @Test
    fun `当月按已过天数含今天算，历史月份按整月天数算`() {
        assertEquals(11, insightDaysInScope(september, today))
        assertEquals(31, insightDaysInScope(YearMonth.of(2026, 8), today))
        assertEquals(31, insightDaysInScope(YearMonth.of(2026, 7), today))
        // 2 月按整月天数算，不按 30 天糊过去
        assertEquals(28, insightDaysInScope(YearMonth.of(2026, 2), today))
    }

    @Test
    fun `日均支出按天数四舍五入到分`() {
        assertEquals(1_122L, dailyAverageCents(expenseCents = 12_345L, days = 11))
        assertEquals(0L, dailyAverageCents(expenseCents = 0L, days = 11))
        // 分母为 0 时不炸，返回 0（理论上看不到，兜底而已）
        assertEquals(0L, dailyAverageCents(expenseCents = 1_000L, days = 0))
    }

    @Test
    fun `环比率按上月支出算，涨跌都带方向`() {
        val up = insight(monthExpense = 12_000L, previousExpense = 10_000L)
        val down = insight(monthExpense = 9_000L, previousExpense = 10_000L)
        val flat = insight(monthExpense = 10_000L, previousExpense = 10_000L)

        assertEquals(20, up.monthOverMonthPercent)
        assertEquals(-10, down.monthOverMonthPercent)
        assertEquals(0, flat.monthOverMonthPercent)
    }

    @Test
    fun `上月没有账目时不给百分比，避免无穷大`() {
        assertNull(insight(monthExpense = 12_000L, previousExpense = null).monthOverMonthPercent)
        // 上月只有收入（支出 0）同样按「上月无数据」处理
        assertNull(insight(monthExpense = 12_000L, previousExpense = 0L).monthOverMonthPercent)
    }

    @Test
    fun `构建觉察数据时口径与天数一起落定`() {
        val current = buildSpendingInsight(
            month = september,
            today = today,
            monthExpenseCents = 12_345L,
            previousMonthExpenseCents = 10_000L,
        )
        assertEquals(InsightScope.ELAPSED_DAYS, current.scope)
        assertEquals(11, current.daysInScope)
        assertEquals(1_122L, current.dailyAverageCents)
        assertEquals(10_000L, current.previousMonthExpenseCents)

        val history = buildSpendingInsight(
            month = YearMonth.of(2026, 8),
            today = today,
            monthExpenseCents = 31_000L,
            previousMonthExpenseCents = null,
        )
        assertEquals(InsightScope.FULL_MONTH, history.scope)
        assertEquals(31, history.daysInScope)
        assertEquals(1_000L, history.dailyAverageCents)
        assertNull(history.previousMonthExpenseCents)
    }

    private fun insight(monthExpense: Long, previousExpense: Long?) = buildSpendingInsight(
        month = september,
        today = today,
        monthExpenseCents = monthExpense,
        previousMonthExpenseCents = previousExpense,
    )
}
