package cn.prologuez.simpleaccounting.domain

import java.time.LocalDate
import java.time.YearMonth

/** 日均支出的计算口径。 */
enum class InsightScope {
    /** 当月：按已过天数（含今天）算 */
    ELAPSED_DAYS,

    /** 历史（或未来）月份：按整月天数算 */
    FULL_MONTH,
}

/**
 * 觉察视图的数据：本月支出 vs 上月、日均支出。
 *
 * [previousMonthExpenseCents] 为 null 表示上月没有可对比的支出，界面显示「上月无数据」，
 * 不显示无穷大的百分比。所有金额单位都是「分」。
 */
data class SpendingInsight(
    val monthExpenseCents: Long,
    val previousMonthExpenseCents: Long?,
    val dailyAverageCents: Long,
    val daysInScope: Int,
    val scope: InsightScope,
) {
    /** 环比变化百分比（四舍五入取整）；上月无数据时为 null。 */
    val monthOverMonthPercent: Int?
        get() = previousMonthExpenseCents?.let { previous ->
            if (previous <= 0L) {
                null
            } else {
                roundedDivide((monthExpenseCents - previous) * 100L, previous).toInt()
            }
        }
}

/**
 * 日均口径的天数：当月按已过天数（含今天）算，其它月份按整月天数算。
 */
fun insightDaysInScope(month: YearMonth, today: LocalDate): Int =
    if (month == YearMonth.from(today)) today.dayOfMonth else month.lengthOfMonth()

/** 日均支出（单位：分），四舍五入到分。 */
fun dailyAverageCents(expenseCents: Long, days: Int): Long =
    if (days <= 0) 0L else roundedDivide(expenseCents, days.toLong())

/**
 * 组装觉察视图数据。
 *
 * [previousMonthExpenseCents] 传 null（上月一条账目都没有）或 0（上月只有收入）
 * 都视为「上月无数据」。
 */
fun buildSpendingInsight(
    month: YearMonth,
    today: LocalDate,
    monthExpenseCents: Long,
    previousMonthExpenseCents: Long?,
): SpendingInsight {
    val days = insightDaysInScope(month, today)
    return SpendingInsight(
        monthExpenseCents = monthExpenseCents,
        previousMonthExpenseCents = previousMonthExpenseCents?.takeIf { it > 0L },
        dailyAverageCents = dailyAverageCents(monthExpenseCents, days),
        daysInScope = days,
        scope = if (month == YearMonth.from(today)) InsightScope.ELAPSED_DAYS else InsightScope.FULL_MONTH,
    )
}
