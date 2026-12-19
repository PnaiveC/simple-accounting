package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportDisplayTest {
    @Test
    fun totalsAndDailyRowsKeepSameSignAndPrecision() {
        assertEquals("−0.01", signedMoney(-1))
        assertEquals("0.00", signedMoney(0))
        assertEquals("+12.30", signedMoney(1230))
    }

    @Test
    fun preferenceLabelsRemainDistinct() {
        assertEquals(listOf("跟随系统", "浅色", "深色"),
            listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK).map { it.displayLabel })
    }
}
