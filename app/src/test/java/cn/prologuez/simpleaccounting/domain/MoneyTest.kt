package cn.prologuez.simpleaccounting.domain

import cn.prologuez.simpleaccounting.ui.AmountInput
import cn.prologuez.simpleaccounting.ui.KeypadKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `解析整数金额`() {
        assertEquals(10000L, Money.parseYuanToCents("100"))
    }

    @Test
    fun `解析一位小数金额`() {
        assertEquals(1230L, Money.parseYuanToCents("12.3"))
    }

    @Test
    fun `解析两位小数金额`() {
        assertEquals(5L, Money.parseYuanToCents("0.05"))
        assertEquals(707L, Money.parseYuanToCents("7.07"))
    }

    @Test
    fun `忽略首尾空白`() {
        assertEquals(1230L, Money.parseYuanToCents(" 12.3 "))
    }

    @Test
    fun `拒绝超过两位小数`() {
        assertNull(Money.parseYuanToCents("12.345"))
    }

    @Test
    fun `拒绝零与负数`() {
        assertNull(Money.parseYuanToCents("0"))
        assertNull(Money.parseYuanToCents("0.00"))
        assertNull(Money.parseYuanToCents("-1"))
    }

    @Test
    fun `拒绝非数字与空输入`() {
        assertNull(Money.parseYuanToCents(""))
        assertNull(Money.parseYuanToCents("abc"))
        assertNull(Money.parseYuanToCents("1.2.3"))
        assertNull(Money.parseYuanToCents("12元"))
    }

    @Test
    fun `拒绝超过上限的金额`() {
        assertNull(Money.parseYuanToCents("1000000000"))
        assertEquals(Money.MAX_CENTS, Money.parseYuanToCents("999999999.99"))
    }

    @Test
    fun `格式化固定两位小数`() {
        assertEquals("123.45", Money.formatCents(12345L))
        assertEquals("0.05", Money.formatCents(5L))
        assertEquals("3.20", Money.formatCents(-320L))
        assertEquals("0.00", Money.formatCents(0L))
    }

    @Test
    fun `解析与格式化可往返`() {
        val samples = listOf("0.01", "12.30", "7.07", "999999999.99")
        for (sample in samples) {
            val cents = requireNotNull(Money.parseYuanToCents(sample)) { "应能解析 $sample" }
            assertEquals(sample, Money.formatCents(cents))
            assertEquals(cents, Money.parseYuanToCents(Money.formatCents(cents)))
        }
    }

    @Test
    fun `回填输入框时去掉无意义的小数尾零`() {
        assertEquals("32", Money.formatCentsForInput(3_200L))
        assertEquals("32.5", Money.formatCentsForInput(3_250L))
        assertEquals("32.05", Money.formatCentsForInput(3_205L))
        assertEquals("100", Money.formatCentsForInput(10_000L))
    }

    @Test
    fun `回填文本可以继续按键盘编辑`() {
        // 回填 "32" 之后还能再按一位数字（若是 "32.00" 就会被「已满两位小数」挡住）
        val backfilled = Money.formatCentsForInput(3_200L)

        assertEquals("325", AmountInput.applyKey(backfilled, KeypadKey.FIVE))
    }
}
