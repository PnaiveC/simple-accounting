package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.EntryRecord
import cn.prologuez.simpleaccounting.domain.EntryType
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
    )
}
