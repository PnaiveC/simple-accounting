package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.budgetPace
import cn.prologuez.simpleaccounting.domain.budgetRemainingPercent
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetDashboardTest {
    @Test fun decemberFixture() {
        val month = YearMonth.of(2026, 12)
        val pace = budgetPace(month, month.atDay(15), 88000, 46479)
        assertEquals(16, pace.daysLeft)
        assertEquals(2595L, pace.dailyAvailable)
        assertEquals(53L, 100 - budgetRemainingPercent(88000, 46479))
        assertEquals("预算还剩 ¥415.21", budgetStatusText(88000 - 46479))
        assertEquals(null, budgetPace(month, month.atEndOfMonth(), 88000, 46479).dailyAvailable)
    }
}
