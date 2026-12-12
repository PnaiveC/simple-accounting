package cn.prologuez.simpleaccounting.domain

import java.time.LocalDate
import java.time.YearMonth

data class BudgetPace(
    val elapsed: Int,
    val days: Int,
    val dailyAverage: Long?,
    val dailyAvailable: Long?,
    val projectedSpend: Long?,
) {
    val daysLeft get() = days - elapsed
}

/** 金额均为分。今天计入已过天数，舍去日额度余数，避免逐日支取超过余额。 */
fun budgetPace(month: YearMonth, today: LocalDate, budget: Long, spent: Long): BudgetPace {
    val days = month.lengthOfMonth()
    val current = YearMonth.from(today)
    val elapsed = when {
        month < current -> days
        month > current -> 0
        else -> today.dayOfMonth
    }
    val inProgress = elapsed in 1 until days
    return BudgetPace(
        elapsed = elapsed,
        days = days,
        dailyAverage = if (elapsed > 0) dailyAverageCents(spent, elapsed) else null,
        dailyAvailable = if (budget > 0 && inProgress) (budget - spent).coerceAtLeast(0) / (days - elapsed) else null,
        projectedSpend = if (inProgress) roundedDivide(spent * days, elapsed.toLong()) else null,
    )
}
