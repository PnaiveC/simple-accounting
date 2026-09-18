package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.EntryRecord
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.buildSpendingInsight
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeUiStateTest {

    private val month = YearMonth.of(2026, 9)
    private val categoryNames = mapOf(1L to "吃饭", 2L to "交通", 3L to "其它")

    @Test
    fun `列表按日期倒序排列，同一天后录入的在上面`() {
        val state = buildHomeUiState(
            month = month,
            entries = listOf(
                record(id = 1L, date = LocalDate.of(2026, 9, 1)),
                record(id = 3L, date = LocalDate.of(2026, 9, 5)),
                record(id = 2L, date = LocalDate.of(2026, 9, 5)),
                record(id = 4L, date = LocalDate.of(2026, 9, 3)),
            ),
            categoryNames = categoryNames,
        )

        assertEquals(listOf(3L, 2L, 4L, 1L), state.rows.map { it.id })
    }

    @Test
    fun `合计按收支类型分别累加，条目本身不丢失`() {
        val state = buildHomeUiState(
            month = month,
            entries = listOf(
                record(id = 1L, type = EntryType.INCOME, amountCents = 800_000L),
                record(id = 2L, type = EntryType.EXPENSE, amountCents = 3_200L),
                record(id = 3L, type = EntryType.EXPENSE, amountCents = 600L),
            ),
            categoryNames = categoryNames,
        )

        assertEquals(800_000L, state.totals.incomeCents)
        assertEquals(3_800L, state.totals.expenseCents)
        assertEquals(796_200L, state.totals.balanceCents)
        assertEquals(3, state.rows.size)
    }

    @Test
    fun `分类名查不到时用未分类兜底`() {
        val state = buildHomeUiState(
            month = month,
            entries = listOf(record(id = 1L, categoryId = 99L)),
            categoryNames = categoryNames,
        )

        assertEquals(UNKNOWN_CATEGORY_NAME, state.rows.first().categoryName)
    }

    @Test
    fun `列表为空时进入空态且合计为零`() {
        val state = buildHomeUiState(month, emptyList(), categoryNames)

        assertTrue(state.isEmpty)
        assertFalse(state.isLoading)
        assertEquals(0L, state.totals.incomeCents)
        assertEquals(0L, state.totals.expenseCents)
    }

    @Test
    fun `首次读取期间不算空态，避免闪一下空列表提示`() {
        val state = HomeUiState.loading(month)

        assertFalse(state.isEmpty)
        assertTrue(state.isLoading)
    }

    @Test
    fun `日期、月份与金额的显示格式固定`() {
        assertEquals("2026-09", formatMonthLabel(month))
        assertEquals("09-05", formatDateLabel(LocalDate.of(2026, 9, 5)))

        val state = buildHomeUiState(
            month = month,
            entries = listOf(
                record(id = 1L, type = EntryType.INCOME, amountCents = 800_000L),
                record(id = 2L, type = EntryType.EXPENSE, amountCents = 5L),
            ),
            categoryNames = categoryNames,
        )

        assertEquals("+8000.00", state.rows.first { it.id == 1L }.signedAmountText())
        assertEquals("−0.05", state.rows.first { it.id == 2L }.signedAmountText())
        assertEquals("+8000.00", state.totals.incomeText())
        assertEquals("−0.05", state.totals.expenseText())
    }

    @Test
    fun `新增账目的默认日期：当月用今天，历史月份用同一天`() {
        val today = LocalDate.of(2026, 9, 11)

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
            today = LocalDate.of(2026, 9, 11),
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
            today = LocalDate.of(2026, 9, 11),
            monthExpenseCents = 12_345L,
            previousMonthExpenseCents = null,
        )

        assertEquals("上月无数据 · 日均 −11.22", insight.summaryText())
    }

    @Test
    fun `历史月份的日均口径写明整月`() {
        val insight = buildSpendingInsight(
            month = YearMonth.of(2026, 8),
            today = LocalDate.of(2026, 9, 11),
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

    @Test
    fun `没有账目的月份不显示觉察行`() {
        val insight = buildSpendingInsight(
            month = month,
            today = LocalDate.of(2026, 9, 11),
            monthExpenseCents = 0L,
            previousMonthExpenseCents = null,
        )

        assertEquals(null, buildHomeUiState(month, emptyList(), categoryNames, insight = insight).visibleInsight)
        assertEquals(
            insight,
            buildHomeUiState(
                month = month,
                entries = listOf(record(id = 1L)),
                categoryNames = categoryNames,
                insight = insight,
            ).visibleInsight,
        )
    }

    @Test
    fun `预算金额为 0 视为未设置，上月的预算只用于沿用`() {
        val state = buildHomeUiState(
            month = month,
            entries = listOf(record(id = 1L)),
            categoryNames = categoryNames,
            budgetCents = 0L,
            previousBudgetCents = 300_000L,
        )

        assertFalse(state.hasBudget)
        assertTrue(state.canUsePreviousBudget)

        val withBudget = state.copy(budgetCents = 300_000L, previousBudgetCents = 0L)
        assertTrue(withBudget.hasBudget)
        assertFalse(withBudget.canUsePreviousBudget)
    }

    private fun record(
        id: Long,
        type: EntryType = EntryType.EXPENSE,
        amountCents: Long = 100L,
        categoryId: Long = 1L,
        note: String = "",
        date: LocalDate = LocalDate.of(2026, 9, 1),
    ) = EntryRecord(
        id = id,
        type = type,
        amountCents = amountCents,
        categoryId = categoryId,
        note = note,
        date = date,
        createdAtMillis = 0L,
        updatedAtMillis = 0L,
    )
}
