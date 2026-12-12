package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.MonthTotals
import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerDashboardTest {
    @Test fun balancePreservesDeficitAndCents() {
        assertEquals("−0.01", MonthTotals(99, 100).balanceLabel())
        assertEquals("0.00", MonthTotals(100, 100).balanceLabel())
        assertEquals("3.20", MonthTotals(421, 101).balanceLabel())
    }
}
