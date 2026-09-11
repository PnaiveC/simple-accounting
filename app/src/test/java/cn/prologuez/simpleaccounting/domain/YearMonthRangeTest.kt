package cn.prologuez.simpleaccounting.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class YearMonthRangeTest {

    @Test
    fun `月份的首尾 epochDay 覆盖整月`() {
        val september = YearMonth.of(2026, 9)

        assertEquals(LocalDate.of(2026, 9, 1).toEpochDay(), september.firstEpochDay())
        assertEquals(LocalDate.of(2026, 9, 30).toEpochDay(), september.lastEpochDay())
    }

    @Test
    fun `跨年与闰年二月也正确`() {
        assertEquals(LocalDate.of(2026, 12, 31).toEpochDay(), YearMonth.of(2026, 12).lastEpochDay())
        assertEquals(LocalDate.of(2028, 2, 29).toEpochDay(), YearMonth.of(2028, 2).lastEpochDay())
        assertEquals(LocalDate.of(2027, 2, 28).toEpochDay(), YearMonth.of(2027, 2).lastEpochDay())
    }

    @Test
    fun `相邻月份区间不重叠`() {
        val september = YearMonth.of(2026, 9)
        val october = YearMonth.of(2026, 10)

        assertEquals(september.lastEpochDay() + 1, october.firstEpochDay())
    }
}
