package cn.prologuez.simpleaccounting.domain

import java.time.LocalDate
import java.time.YearMonth

enum class InsightScope { ELAPSED_DAYS, FULL_MONTH }

data class SpendingPeriod(
    val start: LocalDate,
    val end: LocalDate,
    val hasEntries: Boolean,
    val expenseCents: Long,
    val oneTimeExpenseCents: Long,
    val oneTimeExpenseCount: Int,
)

data class SpendingComparison(val expenseCents: Long, val previousExpenseCents: Long) {
    val differenceCents: Long get() = expenseCents - previousExpenseCents

    val percentChange: Long?
        get() = if (previousExpenseCents > 0) {
            roundedDivide(differenceCents * 100L, previousExpenseCents)
        } else {
            null
        }
}

data class SpendingInsight(
    val period: SpendingPeriod,
    val previousPeriod: SpendingPeriod,
    val dailyAverageCents: Long,
    val daysInScope: Int,
    val scope: InsightScope,
) {
    val allExpenses get() = SpendingComparison(period.expenseCents, previousPeriod.expenseCents)

    val withoutOneTimeExpenses: SpendingComparison?
        get() = if (period.oneTimeExpenseCount == 0 && previousPeriod.oneTimeExpenseCount == 0) {
            null
        } else {
            SpendingComparison(
                period.expenseCents - period.oneTimeExpenseCents,
                previousPeriod.expenseCents - previousPeriod.oneTimeExpenseCents,
            )
        }
}

fun insightDaysInScope(month: YearMonth, today: LocalDate): Int =
    if (month == YearMonth.from(today)) today.dayOfMonth else month.lengthOfMonth()

fun dailyAverageCents(expenseCents: Long, days: Int): Long =
    if (days <= 0) 0L else roundedDivide(expenseCents, days.toLong())

fun buildSpendingInsight(
    month: YearMonth,
    today: LocalDate,
    entries: List<EntryRecord>,
    previousEntries: List<EntryRecord>,
): SpendingInsight {
    val previousMonth = month.minusMonths(1)
    val isCurrentMonth = month == YearMonth.from(today)
    val days = insightDaysInScope(month, today)
    val comparableDays = minOf(days, previousMonth.lengthOfMonth())
    val endDay = if (isCurrentMonth) comparableDays else days
    val previousEndDay = if (isCurrentMonth) comparableDays else previousMonth.lengthOfMonth()
    val occurredEntries = entries.filterNot { it.date.isAfter(today) }
    val period = spendingPeriod(month, endDay, occurredEntries)
    val expenseForDailyAverage = if (endDay == days) {
        period.expenseCents
    } else {
        spendingPeriod(month, days, occurredEntries).expenseCents
    }
    return SpendingInsight(
        period = period,
        previousPeriod = spendingPeriod(
            previousMonth, previousEndDay, previousEntries.filterNot { it.date.isAfter(today) },
        ),
        dailyAverageCents = dailyAverageCents(expenseForDailyAverage, days),
        daysInScope = days,
        scope = if (isCurrentMonth) InsightScope.ELAPSED_DAYS else InsightScope.FULL_MONTH,
    )
}

private fun spendingPeriod(
    month: YearMonth,
    endDay: Int,
    entries: List<EntryRecord>,
): SpendingPeriod {
    val start = month.atDay(1)
    val end = month.atDay(endDay)
    val inPeriod = entries.filter { it.refundOf == null && it.date in start..end }
    val expenses = inPeriod.filter { it.type == EntryType.EXPENSE }
    val oneTimeExpenses = expenses.filter { it.isOneTimeExpense }
    return SpendingPeriod(
        start = start,
        end = end,
        hasEntries = inPeriod.isNotEmpty(),
        expenseCents = expenses.sumOf { it.amountCents },
        oneTimeExpenseCents = oneTimeExpenses.sumOf { it.amountCents },
        oneTimeExpenseCount = oneTimeExpenses.size,
    )
}
