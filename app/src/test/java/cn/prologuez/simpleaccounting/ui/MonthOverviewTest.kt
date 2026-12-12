package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.EntryRecord
import cn.prologuez.simpleaccounting.domain.EntryType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 月度总览：某个月 → 一屏状态。合计、排序、分类名兜底、觉察口径都在这里定。
 *
 * 全部跑在 JVM 上；数据库那条真链路由 androidTest 的 `HomeMonthDataTest` 守着。
 */
class MonthOverviewTest {

    private val month = YearMonth.of(2026, 9)
    private val today = LocalDate.of(2026, 9, 11)
    private val categoryNames = mapOf(1L to "吃饭", 2L to "交通", 3L to "其它")

    @Test
    fun `列表按日期倒序排列，同一天后录入的在上面`() {
        val state = buildMonthOverview(
            month = month,
            today = today,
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
        val state = buildMonthOverview(
            month = month,
            today = today,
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
    fun `同期比较正确，旧版未来账目仅保留在列表`() {
        val state = buildMonthOverview(
            month = month,
            today = today,
            entries = listOf(
                record(id = 1L, type = EntryType.INCOME, amountCents = 800_000L),
                record(id = 2L, type = EntryType.EXPENSE, amountCents = 3_200L),
                record(id = 3L, amountCents = 900L, date = month.atDay(12)),
            ),
            previousMonthEntries = listOf(
                record(id = 9L, amountCents = 1_600L, date = month.minusMonths(1).atDay(11)),
                record(id = 10L, amountCents = 8_000L, date = month.minusMonths(1).atDay(12)),
            ),
            categoryNames = categoryNames,
        )

        val insight = requireNotNull(state.insight)
        assertEquals(3_200L, state.totals.expenseCents)
        assertTrue(state.rows.any { it.id == 3L })
        assertEquals(3_200L, insight.period.expenseCents)
        assertEquals(1_600L, insight.previousPeriod.expenseCents)
        assertEquals(100L, insight.allExpenses.percentChange)
    }

    @Test
    fun `分类名查不到时用未分类兜底`() {
        val state = buildMonthOverview(
            month = month,
            today = today,
            entries = listOf(record(id = 1L, categoryId = 99L)),
            categoryNames = categoryNames,
        )

        assertEquals(UNKNOWN_CATEGORY_NAME, state.rows.first().categoryName)
    }

    @Test
    fun `列表为空时进入空态且合计为零`() {
        val state = buildMonthOverview(month = month, today = today, entries = emptyList())

        assertTrue(state.isEmpty)
        assertFalse(state.isLoading)
        assertEquals(0L, state.totals.incomeCents)
        assertEquals(0L, state.totals.expenseCents)
    }

    @Test
    fun `日期、月份与金额的显示格式固定`() {
        assertEquals("2026-09", formatMonthLabel(month))

        val state = buildMonthOverview(
            month = month,
            today = today,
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
    fun `没有账目的月份不显示觉察行`() {
        val empty = buildMonthOverview(
            month = month,
            today = today,
            entries = emptyList(),
            previousMonthEntries = listOf(record(id = 9L, amountCents = 1_000L)),
        )
        assertNull(empty.visibleInsight)

        val withEntries = buildMonthOverview(
            month = month,
            today = today,
            entries = listOf(record(id = 1L)),
            previousMonthEntries = listOf(record(id = 9L, amountCents = 1_000L)),
        )
        assertTrue(withEntries.visibleInsight != null)
    }

    @Test
    fun `上月没有账目时不编造百分比`() {
        val state = buildMonthOverview(
            month = month,
            today = today,
            entries = listOf(record(id = 1L, amountCents = 1_000L)),
            previousMonthEntries = emptyList(),
        )

        val insight = requireNotNull(state.insight)
        assertFalse(insight.previousPeriod.hasEntries)
        assertNull(insight.allExpenses.percentChange)
        assertEquals("较上月同期多花 ¥10.00", insight.monthOverMonthText())
    }

    @Test
    fun `上月只有收入时同期有账目且支出为零`() {
        val state = buildMonthOverview(
            month = month,
            today = today,
            entries = listOf(record(id = 1L, amountCents = 1_000L)),
            previousMonthEntries = listOf(
                record(id = 9L, type = EntryType.INCOME, amountCents = 500_000L,
                    date = month.minusMonths(1).atDay(1)),
            ),
        )

        val insight = requireNotNull(state.insight)
        assertTrue(insight.previousPeriod.hasEntries)
        assertEquals(0L, insight.previousPeriod.expenseCents)
        assertNull(insight.allExpenses.percentChange)
    }

    @Test
    fun `预算金额为 0 视为未设置，上月的预算只用于沿用`() {
        val state = buildMonthOverview(
            month = month,
            today = today,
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
