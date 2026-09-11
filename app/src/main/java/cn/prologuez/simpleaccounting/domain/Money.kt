package cn.prologuez.simpleaccounting.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs

/**
 * 金额规则（已确认方案 A）：内部一律使用「分」为单位的 [Long]，禁止 Float / Double。
 *
 * 显示层固定两位小数，例如 12345 分 -> "123.45"；解析层把用户输入换算成分，
 * 输入非法时返回 null 由界面提示，不做静默修正。
 */
object Money {

    /** 金额上限：999,999,999.99 元。用于挡住误输入与溢出。 */
    const val MAX_CENTS: Long = 99_999_999_999L

    /** 合法输入：可选 1~9 位整数 + 最多 2 位小数，不接受负号、空白之外的字符。 */
    private val INPUT_PATTERN = Regex("""^\d{1,9}(\.\d{1,2})?$""")

    /**
     * 把「元」字符串解析为「分」。
     *
     * @return 解析成功返回分数；空串、非数字、负数、超过两位小数、金额为 0
     *         或超过 [MAX_CENTS] 时返回 null。
     */
    fun parseYuanToCents(input: String): Long? {
        val text = input.trim()
        if (!INPUT_PATTERN.matches(text)) return null

        val cents = try {
            BigDecimal(text)
                .movePointRight(2)
                .setScale(0, RoundingMode.UNNECESSARY)
                .longValueExact()
        } catch (_: ArithmeticException) {
            return null
        }

        return if (cents in 1..MAX_CENTS) cents else null
    }

    /**
     * 把「分」格式化为固定两位小数的字符串（不含正负号，符号由调用方按收支类型添加）。
     *
     * 例：12345 -> "123.45"，5 -> "0.05"，-320 -> "3.20"
     */
    fun formatCents(cents: Long): String {
        val magnitude = abs(cents)
        return String.format(Locale.US, "%d.%02d", magnitude / 100, magnitude % 100)
    }

    /**
     * 把「分」格式化成适合回填到输入框的文本：去掉无意义的小数尾零。
     *
     * 例：3200 -> "32"，3250 -> "32.5"，3205 -> "32.05"。
     * 编辑已有账目时用它回填，否则用户想改金额会先被「已满两位小数」挡住。
     */
    fun formatCentsForInput(cents: Long): String =
        formatCents(cents).trimEnd('0').trimEnd('.')
}
