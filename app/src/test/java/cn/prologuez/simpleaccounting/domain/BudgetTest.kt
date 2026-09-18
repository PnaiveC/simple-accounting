package cn.prologuez.simpleaccounting.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * B2：预算余量与阈值分档的纯逻辑。
 *
 * 口径（plan.md / v1.1-tasks.md）：剩余 ≥30% 正常；<30% 黄色；<10% 红色；
 * 超支单独一档，界面显示「超支 ¥X」。
 */
class BudgetTest {

    @Test
    fun `剩余金额等于总额减支出，超支时为负`() {
        assertEquals(12_000L, budgetRemainingCents(totalCents = 30_000L, spentCents = 18_000L))
        assertEquals(0L, budgetRemainingCents(totalCents = 30_000L, spentCents = 30_000L))
        assertEquals(-2_500L, budgetRemainingCents(totalCents = 30_000L, spentCents = 32_500L))
    }

    @Test
    fun `剩余刚好三成算正常，低于三成转预警`() {
        assertEquals(BudgetLevel.NORMAL, budgetLevelOf(totalCents = 10_000L, spentCents = 7_000L))
        assertEquals(BudgetLevel.NORMAL, budgetLevelOf(totalCents = 10_000L, spentCents = 6_999L))
        assertEquals(BudgetLevel.WARNING, budgetLevelOf(totalCents = 10_000L, spentCents = 7_001L))
    }

    @Test
    fun `剩余刚好一成算预警，低于一成转告警`() {
        assertEquals(BudgetLevel.WARNING, budgetLevelOf(totalCents = 10_000L, spentCents = 9_000L))
        assertEquals(BudgetLevel.WARNING, budgetLevelOf(totalCents = 10_000L, spentCents = 8_999L))
        assertEquals(BudgetLevel.DANGER, budgetLevelOf(totalCents = 10_000L, spentCents = 9_001L))
    }

    @Test
    fun `花光预算算告警，超出预算算超支`() {
        assertEquals(BudgetLevel.DANGER, budgetLevelOf(totalCents = 10_000L, spentCents = 10_000L))
        assertEquals(BudgetLevel.OVERSPENT, budgetLevelOf(totalCents = 10_000L, spentCents = 10_001L))
    }

    @Test
    fun `一分钱预算也不会因为精度被画错档`() {
        // 总额 1 分：没花算正常，花光算告警（剩余 0 不算超支）
        assertEquals(BudgetLevel.NORMAL, budgetLevelOf(totalCents = 1L, spentCents = 0L))
        assertEquals(BudgetLevel.DANGER, budgetLevelOf(totalCents = 1L, spentCents = 1L))
    }

    @Test
    fun `剩余百分比四舍五入取整，超支时为负`() {
        assertEquals(41, budgetRemainingPercent(totalCents = 300_000L, spentCents = 177_000L))
        assertEquals(100, budgetRemainingPercent(totalCents = 300_000L, spentCents = 0L))
        assertEquals(0, budgetRemainingPercent(totalCents = 300_000L, spentCents = 300_000L))
        assertEquals(-20, budgetRemainingPercent(totalCents = 300_000L, spentCents = 360_000L))
        // 1/3 -> 33.33% 四舍五入成 33%
        assertEquals(33, budgetRemainingPercent(totalCents = 3L, spentCents = 2L))
    }

    @Test
    fun `进度条比例夹在 0 到 1 之间，超支满格`() {
        assertEquals(0f, budgetUsedFraction(totalCents = 300_000L, spentCents = 0L))
        assertEquals(0.5f, budgetUsedFraction(totalCents = 300_000L, spentCents = 150_000L))
        assertEquals(1f, budgetUsedFraction(totalCents = 300_000L, spentCents = 300_000L))
        assertEquals(1f, budgetUsedFraction(totalCents = 300_000L, spentCents = 900_000L))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `预算为 0 视为未设置，不允许参与分档`() {
        budgetLevelOf(totalCents = 0L, spentCents = 0L)
    }
}
