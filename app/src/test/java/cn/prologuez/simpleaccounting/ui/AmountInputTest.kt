package cn.prologuez.simpleaccounting.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountInputTest {

    private fun type(vararg keys: KeypadKey): String =
        keys.fold("") { current, key -> AmountInput.applyKey(current, key) }

    @Test
    fun `依次按键拼出金额`() {
        assertEquals("32", type(KeypadKey.THREE, KeypadKey.TWO))
        assertEquals("32.5", type(KeypadKey.THREE, KeypadKey.TWO, KeypadKey.DOT, KeypadKey.FIVE))
    }

    @Test
    fun `小数点最多一个，最多两位小数`() {
        val input = type(
            KeypadKey.ONE,
            KeypadKey.DOT,
            KeypadKey.TWO,
            KeypadKey.THREE,
            // 第三位小数应被忽略
            KeypadKey.FOUR,
            // 第二个小数点也应被忽略
            KeypadKey.DOT,
        )

        assertEquals("1.23", input)
    }

    @Test
    fun `先按小数点会补一个前导零`() {
        assertEquals("0.", type(KeypadKey.DOT))
        assertEquals("0.5", type(KeypadKey.DOT, KeypadKey.FIVE))
    }

    @Test
    fun `整数部分不出现前导零`() {
        assertEquals("0", type(KeypadKey.ZERO))
        assertEquals("5", type(KeypadKey.ZERO, KeypadKey.FIVE))
        assertEquals("10", type(KeypadKey.ONE, KeypadKey.ZERO))
    }

    @Test
    fun `整数最多九位，超出后按键无效`() {
        val nineDigits = type(*Array(9) { KeypadKey.ONE })
        assertEquals("111111111", nineDigits)

        // 第 10 位应被忽略
        assertEquals("111111111", AmountInput.applyKey(nineDigits, KeypadKey.NINE))
        // 但小数点仍然可以按
        assertEquals("111111111.", AmountInput.applyKey(nineDigits, KeypadKey.DOT))
    }

    @Test
    fun `退格逐位删除，删空后回到空串`() {
        var input = type(KeypadKey.ONE, KeypadKey.TWO, KeypadKey.DOT, KeypadKey.THREE)
        assertEquals("12.3", input)

        repeat(4) { input = AmountInput.applyKey(input, KeypadKey.BACKSPACE) }
        assertEquals("", input)

        // 空串上再退格不应崩
        assertEquals("", AmountInput.applyKey(input, KeypadKey.BACKSPACE))
    }
}
