package cn.prologuez.simpleaccounting.data

import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.domain.EntryType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MappersTest {

    @Test
    fun `账目实体转换为领域记录`() {
        val entry = EntryEntity(
            id = 7L,
            amountCents = 3_200L,
            type = EntryType.EXPENSE.code,
            categoryId = 1L,
            note = "午饭",
            occurredOn = LocalDate.of(2026, 9, 11).toEpochDay(),
            createdAt = 0L,
            updatedAt = 0L,
        )

        val record = entry.toRecord()

        assertEquals(7L, record.id)
        assertEquals(EntryType.EXPENSE, record.type)
        assertEquals(3_200L, record.amountCents)
        assertEquals(1L, record.categoryId)
        assertEquals("午饭", record.note)
        assertEquals(LocalDate.of(2026, 9, 11), record.date)
        assertEquals(0L, record.createdAtMillis)
        assertEquals(0L, record.updatedAtMillis)
    }

    // 「实体列表 → 月度合计」这条路径在 S3 去掉了：汇总改由月度总览 module 从领域记录一次算完，
    // 对应用例见 ui/MonthOverviewTest.kt。
    @Test
    fun `未知的收支类型编码会报错`() {
        val entry = entry(typeCode = 9, amountCents = 100L)

        assertThrows(IllegalArgumentException::class.java) { entry.toRecord() }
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
