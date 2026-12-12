package cn.prologuez.simpleaccounting.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportTest {

    private val september = ReportPeriod(
        type = ReportPeriodType.MONTH,
        anchorMonth = YearMonth.of(2026, 9),
    )
    private val today = LocalDate.of(2026, 9, 11)
    private val categories = mapOf(1L to "吃饭", 2L to "交通", 3L to "工资")
    private val tags = mapOf(10L to "出差", 11L to "聚餐")

    @Test
    fun `月视图汇总收支并按已过天数计算日均`() {
        val report = buildReport(
            period = september,
            today = today,
            entries = listOf(
                entry(1, EntryType.EXPENSE, 10_000, 1, "2026-09-03", setOf(10)),
                entry(2, EntryType.EXPENSE, 2_000, 2, "2026-09-03", emptySet()),
                entry(3, EntryType.INCOME, 50_000, 3, "2026-09-05", emptySet()),
            ),
            categoryNames = categories,
            tagNames = tags,
            filters = ReportFilters(),
            dimension = ReportDimension.CATEGORY,
            shareType = EntryType.EXPENSE,
        )

        assertEquals(12_000L, report.overview.expenseCents)
        assertEquals(50_000L, report.overview.incomeCents)
        assertEquals(38_000L, report.overview.balanceCents)
        assertEquals(11, report.overview.elapsedDays)
        assertEquals(1_091L, report.overview.dailyAverageCents)
        assertEquals(30, report.trend.size)
        assertEquals(2, report.dailyRows.size)
        assertEquals(LocalDate.of(2026, 9, 5), report.dailyRows.first().date)
    }

    @Test
    fun `金额分类与收支筛选条件取交集且金额严格大于阈值`() {
        val entries = listOf(
            entry(1, EntryType.EXPENSE, 10_000, 1, "2026-09-03", emptySet()),
            entry(2, EntryType.EXPENSE, 20_000, 2, "2026-09-04", emptySet()),
            entry(3, EntryType.INCOME, 30_000, 1, "2026-09-05", emptySet()),
        )
        val report = buildReport(
            period = september,
            today = today,
            entries = entries,
            categoryNames = categories,
            tagNames = tags,
            filters = ReportFilters(
                minimumAmountCents = 10_000,
                categoryIds = setOf(1),
                type = EntryType.INCOME,
            ),
            dimension = ReportDimension.CATEGORY,
            shareType = EntryType.INCOME,
        )

        assertEquals(1, report.matchingEntryCount)
        assertEquals(30_000L, report.overview.incomeCents)
        assertEquals(0L, report.overview.expenseCents)
    }

    @Test
    fun `只按收入筛选时支出不会混入报表`() {
        val report = buildReport(
            period = september,
            today = today,
            entries = listOf(
                entry(1, EntryType.EXPENSE, 10_000, 1, "2026-09-03", emptySet()),
                entry(2, EntryType.INCOME, 30_000, 3, "2026-09-05", emptySet()),
            ),
            categoryNames = categories,
            tagNames = tags,
            filters = ReportFilters(type = EntryType.INCOME),
            dimension = ReportDimension.CATEGORY,
            shareType = EntryType.INCOME,
        )

        assertEquals(1, report.matchingEntryCount)
        assertEquals(30_000L, report.overview.incomeCents)
        assertEquals(0L, report.overview.expenseCents)
        assertEquals(listOf("工资"), report.shares.map { it.name })
    }

    @Test
    fun `年视图保留十二个月刻度，未来账目不计入支出`() {
        val report = buildReport(
            period = ReportPeriod(ReportPeriodType.YEAR, YearMonth.of(2026, 10)),
            today = LocalDate.of(2026, 10, 30),
            entries = listOf(
                entry(1, EntryType.EXPENSE, 100, 1, "2026-01-02", emptySet()),
                entry(2, EntryType.EXPENSE, 200, 1, "2026-01-03", emptySet()),
                entry(3, EntryType.EXPENSE, 300, 2, "2026-12-31", emptySet()),
            ),
            categoryNames = categories,
            tagNames = tags,
            filters = ReportFilters(),
            dimension = ReportDimension.CATEGORY,
            shareType = EntryType.EXPENSE,
        )

        assertEquals(12, report.trend.size)
        assertEquals(300L, report.trend.first().expenseCents)
        assertEquals(0L, report.trend.last().expenseCents)
        assertEquals(300L, report.overview.expenseCents)
        assertEquals(2, report.dailyRows.size)
        assertEquals(LocalDate.of(2026, 1, 3), report.dailyRows.first().date)
    }

    @Test
    fun `分类明细完整保留很小占比并展示对应百分比`() {
        val report = buildReport(
            period = september,
            today = today,
            entries = listOf(
                entry(1, EntryType.EXPENSE, 9_950, 1, "2026-09-03", emptySet()),
                entry(2, EntryType.EXPENSE, 50, 2, "2026-09-04", emptySet()),
            ),
            categoryNames = categories,
            tagNames = tags,
            filters = ReportFilters(),
            dimension = ReportDimension.CATEGORY,
            shareType = EntryType.EXPENSE,
        )

        assertEquals(2, report.shares.size)
        val tiny = report.shares.first { it.name == "交通" }
        assertEquals(50, tiny.basisPoints)
        assertEquals("0.5%", formatBasisPoints(tiny.basisPoints))
    }

    @Test
    fun `多标签重复累计金额并以标签合计计算占比`() {
        val report = buildReport(
            period = september,
            today = today,
            entries = listOf(
                entry(1, EntryType.EXPENSE, 10_000, 1, "2026-09-03", setOf(10, 11)),
                entry(2, EntryType.EXPENSE, 5_000, 2, "2026-09-04", setOf(10)),
            ),
            categoryNames = categories,
            tagNames = tags,
            filters = ReportFilters(),
            dimension = ReportDimension.TAG,
            shareType = EntryType.EXPENSE,
        )

        assertEquals(15_000L, report.overview.expenseCents)
        assertEquals(25_000L, report.shares.sumOf { it.amountCents })
        val businessTrip = report.shares.first { it.name == "出差" }
        val dinner = report.shares.first { it.name == "聚餐" }
        assertEquals(15_000L, businessTrip.amountCents)
        assertEquals(10_000L, dinner.amountCents)
        assertEquals(6_000, businessTrip.basisPoints)
        assertEquals(4_000, dinner.basisPoints)
    }

    @Test
    fun `百分比整数格式化不丢小数`() {
        assertEquals("100%", formatBasisPoints(10_000))
        assertEquals("5%", formatBasisPoints(500))
        assertEquals("0.5%", formatBasisPoints(50))
        assertEquals("1.25%", formatBasisPoints(125))
        assertTrue(formatBasisPoints(1).endsWith("%"))
    }

    @Test
    fun `图表参考线把最大值向上取整到整元`() {
        assertEquals(0L, reportReferenceLineCents(0L))
        assertEquals(100L, reportReferenceLineCents(1L))
        assertEquals(3_000L, reportReferenceLineCents(3_000L))
        assertEquals(3_200L, reportReferenceLineCents(3_101L))
    }

    private fun entry(
        id: Long,
        type: EntryType,
        amount: Long,
        categoryId: Long,
        date: String,
        tagIds: Set<Long>,
    ) = ReportEntry(
        id = id,
        type = type,
        amountCents = amount,
        categoryId = categoryId,
        date = LocalDate.parse(date),
        tagIds = tagIds,
    )
}
