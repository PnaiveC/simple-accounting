package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.EntryType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 列表日期分组与标题文案。
 *
 * 口径（plan.md 收支列表）：同一天只显示一次日期作为分组标题，
 * 支持今天 / 昨天 / 具体日期三种写法。
 */
class EntryGroupingTest {

    private fun row(id: Long, date: LocalDate) = EntryRow(
        id = id,
        date = date,
        categoryName = "吃饭",
        note = "",
        type = EntryType.EXPENSE,
        amountCents = 100L,
    )

    @Test
    fun `同一天的账目合成一组，保持传入顺序`() {
        val today = LocalDate.of(2026, 9, 19)
        val groups = groupEntriesByDate(
            listOf(
                row(3L, today),
                row(2L, today),
                row(1L, today.minusDays(3)),
            ),
        )

        assertEquals(listOf(today, today.minusDays(3)), groups.map { it.date })
        assertEquals(listOf(3L, 2L), groups.first().rows.map { it.id })
        assertEquals(listOf(1L), groups.last().rows.map { it.id })
    }

    @Test
    fun `最近三天用相对日期，其余用月-日`() {
        val today = LocalDate.of(2026, 9, 19)

        assertEquals("09-19 今天", formatDateHeaderLabel(today, today))
        assertEquals("09-18 昨天", formatDateHeaderLabel(today.minusDays(1), today))
        assertEquals("09-17 前天", formatDateHeaderLabel(today.minusDays(2), today))
    }

    @Test
    fun `跨年的日期补上年份`() {
        val today = LocalDate.of(2026, 1, 3)

        assertEquals("2025-12-31", formatDateHeaderLabel(LocalDate.of(2025, 12, 31), today))
    }

    @Test fun calendarAndGrossTotals() {
        val today = LocalDate.of(2026, 12, 15)
        assertEquals(listOf(false, true, true, true, false),
            (-1L..3L).map { today.minusDays(it).expandedByDefault(today) })
        val entry = row(1, today)
        val refund = entry.copy(id = 2, refundOf = 1)
        val income = entry.copy(id = 3, type = EntryType.INCOME)
        assertEquals(listOf("支出 ¥1.00", "收入 ¥1.00", "回款 ¥1.00"),
            EntryGroup(today, listOf(entry, refund, income)).daySummary())
        assertEquals(listOf("回款 ¥1.00"), EntryGroup(today, listOf(refund)).daySummary())
    }
}
