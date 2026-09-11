package cn.prologuez.simpleaccounting.data

import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.domain.EntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MappersTest {

    @Test
    fun `账目实体转换为月度合计`() {
        val entries = listOf(
            entry(typeCode = EntryType.INCOME.code, amountCents = 10_000L),
            entry(typeCode = EntryType.EXPENSE.code, amountCents = 3_00L),
        )

        val totals = entries.toMonthTotals()

        assertEquals(10_000L, totals.incomeCents)
        assertEquals(300L, totals.expenseCents)
        assertEquals(9_700L, totals.balanceCents)
    }

    @Test
    fun `未知的收支类型编码会报错`() {
        val entries = listOf(entry(typeCode = 9, amountCents = 100L))

        assertThrows(IllegalArgumentException::class.java) { entries.toMonthTotals() }
    }

    private fun entry(typeCode: Int, amountCents: Long) = EntryEntity(
        id = 0L,
        amountCents = amountCents,
        type = typeCode,
        categoryId = 1L,
        note = "",
        occurredOn = 0L,
        createdAt = 0L,
        updatedAt = 0L,
    )
}
