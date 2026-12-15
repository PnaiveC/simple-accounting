package cn.prologuez.simpleaccounting.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class EntryCsvTest {

    @Test
    fun `导出包含表头与按日期正序的账目`() {
        val csv = EntryCsv.build(
            entries = listOf(
                entry(id = 2L, date = "2026-09-03", type = EntryType.EXPENSE, cents = 3_200L, note = "午饭,加饮料"),
                entry(id = 1L, date = "2026-09-01", type = EntryType.INCOME, cents = 800_000L, note = "工资 \"月\""),
            ),
            categoryNames = mapOf(10L to "吃饭", 20L to "其它"),
        )

        val expected = listOf(
            "日期,类型,分类,描述,金额,预算归属",
            "2026-09-01,收入,其它,\"工资 \"\"月\"\"\",8000.00,",
            "2026-09-03,支出,吃饭,\"午饭,加饮料\",-32.00,月生活费",
        ).joinToString("\n")
        assertEquals(expected, csv)
    }

    @Test
    fun `分类缺失时用未分类兜底`() {
        val csv = EntryCsv.build(
            entries = listOf(
                entry(id = 1L, date = "2026-09-01", type = EntryType.EXPENSE, cents = 1L, note = ""),
            ),
            categoryNames = emptyMap(),
        )

        val expected = listOf(
            "日期,类型,分类,描述,金额,预算归属",
            "2026-09-01,支出,未分类,,-0.01,月生活费",
        ).joinToString("\n")
        assertEquals(expected, csv)
    }

    @Test
    fun `描述包含换行时按 CSV 规则转义`() {
        val csv = EntryCsv.build(
            entries = listOf(
                entry(id = 1L, date = "2026-09-01", type = EntryType.EXPENSE, cents = 100L, note = "第一行\n第二行"),
            ),
            categoryNames = mapOf(10L to "其它"),
        )

        assertEquals(
            "日期,类型,分类,描述,金额,预算归属\n2026-09-01,支出,其它,\"第一行\n第二行\",-1.00,月生活费",
            csv,
        )
    }

    @Test
    fun `没有账目时只导出表头`() {
        assertEquals(EntryCsv.HEADER, EntryCsv.build(entries = emptyList(), categoryNames = emptyMap()))
    }

    private fun entry(
        id: Long,
        date: String,
        type: EntryType,
        cents: Long,
        note: String,
    ): EntryRecord = EntryRecord(
        id = id,
        type = type,
        amountCents = cents,
        categoryId = if (type == EntryType.INCOME) 20L else 10L,
        note = note,
        date = LocalDate.parse(date),
        createdAtMillis = 0L,
        updatedAtMillis = 0L,
    )
}
