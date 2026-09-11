package cn.prologuez.simpleaccounting.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MonthTotalsTest {

    @Test
    fun `分别统计收入与支出并算出结余`() {
        val flows = listOf(
            MoneyFlow(EntryType.INCOME, 12345L),
            MoneyFlow(EntryType.EXPENSE, 500L),
            MoneyFlow(EntryType.EXPENSE, 1000L),
        )

        val totals = calculateMonthTotals(flows)

        assertEquals(12345L, totals.incomeCents)
        assertEquals(1500L, totals.expenseCents)
        assertEquals(10845L, totals.balanceCents)
    }

    @Test
    fun `空列表返回全零`() {
        assertEquals(MonthTotals.EMPTY, calculateMonthTotals(emptyList()))
    }

    @Test
    fun `负数金额视为非法输入`() {
        assertThrows(IllegalArgumentException::class.java) {
            calculateMonthTotals(listOf(MoneyFlow(EntryType.EXPENSE, -1L)))
        }
    }

    @Test
    fun `大额累加不丢精度`() {
        // 8.7 元 × 100 笔 = 870.00 元；浮点累加会得到 870.0000000000015
        val flows = List(100) { MoneyFlow(EntryType.EXPENSE, 870L) }

        assertEquals(87000L, calculateMonthTotals(flows).expenseCents)
    }
}
