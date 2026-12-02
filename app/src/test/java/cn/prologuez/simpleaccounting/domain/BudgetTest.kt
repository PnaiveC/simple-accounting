package cn.prologuez.simpleaccounting.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * B2：预算余量与阈值分档的纯逻辑。
 *
 * 口径（plan.md 预算栏「颜色阈值逻辑」）：剩余 >25% 正常；剩余 ≤25% 提醒；
 * 超支单独一档，界面显示「本月已超支」。
 */
class BudgetTest {

    @Test
    fun `剩余金额等于总额减支出，超支时为负`() {
        assertEquals(12_000L, budgetRemainingCents(totalCents = 30_000L, spentCents = 18_000L))
        assertEquals(0L, budgetRemainingCents(totalCents = 30_000L, spentCents = 30_000L))
        assertEquals(-2_500L, budgetRemainingCents(totalCents = 30_000L, spentCents = 32_500L))
    }

    @Test
    fun `剩余高于四分之一算正常，到四分之一转提醒`() {
        assertEquals(BudgetLevel.NORMAL, budgetLevelOf(totalCents = 10_000L, spentCents = 7_400L))
        assertEquals(BudgetLevel.LOW, budgetLevelOf(totalCents = 10_000L, spentCents = 7_500L))
        assertEquals(BudgetLevel.LOW, budgetLevelOf(totalCents = 10_000L, spentCents = 7_501L))
    }

    @Test
    fun `花光预算算提醒，超出预算算超支`() {
        assertEquals(BudgetLevel.LOW, budgetLevelOf(totalCents = 10_000L, spentCents = 10_000L))
        assertEquals(BudgetLevel.OVERSPENT, budgetLevelOf(totalCents = 10_000L, spentCents = 10_001L))
    }

    @Test
    fun `一分钱预算也不会因为精度被画错档`() {
        // 总额 1 分：没花算正常，花光算提醒（剩余 0 不算超支）
        assertEquals(BudgetLevel.NORMAL, budgetLevelOf(totalCents = 1L, spentCents = 0L))
        assertEquals(BudgetLevel.LOW, budgetLevelOf(totalCents = 1L, spentCents = 1L))
    }

    @Test
    fun `剩余百分比四舍五入取整，超支时为负`() {
        assertEquals(41L, budgetRemainingPercent(totalCents = 300_000L, spentCents = 177_000L))
        assertEquals(100L, budgetRemainingPercent(totalCents = 300_000L, spentCents = 0L))
        assertEquals(0L, budgetRemainingPercent(totalCents = 300_000L, spentCents = 300_000L))
        assertEquals(-20L, budgetRemainingPercent(totalCents = 300_000L, spentCents = 360_000L))
        // 1/3 -> 33.33% 四舍五入成 33%
        assertEquals(33L, budgetRemainingPercent(totalCents = 3L, spentCents = 2L))
        assertEquals(-9_999_999_999_800L, budgetRemainingPercent(1L, Money.MAX_CENTS))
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
