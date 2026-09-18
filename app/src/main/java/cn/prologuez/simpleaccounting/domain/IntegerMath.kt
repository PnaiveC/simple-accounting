package cn.prologuez.simpleaccounting.domain

import kotlin.math.absoluteValue

/**
 * 整数四舍五入除法（结果向远离 0 的方向取整）。
 *
 * 金额一律是「分」的整数，不允许出现 Float / Double，
 * 所以百分比、日均这类除法都用这个函数收口。
 */
internal fun roundedDivide(numerator: Long, denominator: Long): Long {
    if (denominator == 0L) return 0L
    val half = denominator.absoluteValue / 2L
    return if (numerator >= 0L) {
        (numerator + half) / denominator
    } else {
        -((-numerator + half) / denominator)
    }
}
