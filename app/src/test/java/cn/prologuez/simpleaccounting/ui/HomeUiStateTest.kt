package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.buildSpendingInsight
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 首页状态的文案与默认值：加载态、默认日期、觉察摘要口径。
 *
 * 「某个月 → 一屏状态」的组装在 [MonthOverviewTest] 里测（S3）。
 */
class HomeUiStateTest {

    private val month = YearMonth.of(2026, 9)
    private val today = LocalDate.of(2026, 9, 11)

    @Test
    fun `首次读取期间不算空态，避免闪一下空列表提示`() {
        val state = HomeUiState.loading(month)

        assertFalse(state.isEmpty)
        assertTrue(state.isLoading)
    }

    @Test
    fun `新增账目的默认日期：当月用今天，历史月份用同一天`() {
        assertEquals(today, defaultEntryDate(YearMonth.of(2026, 9), today))
        assertEquals(LocalDate.of(2026, 8, 11), defaultEntryDate(YearMonth.of(2026, 8), today))
        assertEquals(LocalDate.of(2025, 12, 11), defaultEntryDate(YearMonth.of(2025, 12), today))
    }

    @Test
    fun `查看的月份没有这一天时退到月末`() {
        val endOfMarch = LocalDate.of(2026, 3, 31)

        assertEquals(LocalDate.of(2026, 2, 28), defaultEntryDate(YearMonth.of(2026, 2), endOfMarch))
        // 闰年 2 月是 29 天
        assertEquals(
            LocalDate.of(2028, 2, 29),
            defaultEntryDate(YearMonth.of(2028, 2), LocalDate.of(2028, 3, 31)),
        )
    }

    @Test
    fun `觉察摘要一行说清环比与日均`() {
        val insight = buildSpendingInsight(
            month = month,
            today = today,
            monthExpenseCents = 12_345L,
            previousMonthExpenseCents = 11_000L,
        )

        assertEquals("较上月 +12% · 日均 −11.22", insight.summaryText())
        assertEquals("较上月 +12%", insight.monthOverMonthText())
        assertEquals("日均 −11.22", insight.dailyAverageText())
        assertEquals("按已过 11 天", insight.daysScopeText())
    }

    @Test
    fun `上月无数据时摘要不显示百分比`() {
        val insight = buildSpendingInsight(
            month = month,
            today = today,
            monthExpenseCents = 12_345L,
            previousMonthExpenseCents = null,
        )

        assertEquals("上月无数据 · 日均 −11.22", insight.summaryText())
    }

    @Test
    fun `历史月份的日均口径写明整月`() {
        val insight = buildSpendingInsight(
            month = YearMonth.of(2026, 8),
            today = today,
            monthExpenseCents = 30_000L,
            previousMonthExpenseCents = 20_000L,
        )

        assertEquals("按整月 31 天", insight.daysScopeText())
        assertEquals("日均 −9.68", insight.dailyAverageText())
        assertEquals("较上月 +50%", insight.monthOverMonthText())
    }

    @Test
    fun `环比下降与零变化都带符号显示`() {
        assertEquals("−8%", signedPercentText(-8))
        assertEquals("+8%", signedPercentText(8))
        assertEquals("0%", signedPercentText(0))
    }
}
