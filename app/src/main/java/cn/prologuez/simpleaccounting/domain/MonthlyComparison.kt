package cn.prologuez.simpleaccounting.domain

import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/** 只含可比较日期内的原始消费，每笔在一个分类内只计算一次。 */
data class PurchaseGroup(val entries: List<EntryRecord>) {
    val count = entries.size
    val total = entries.sumOf { it.amountCents }
    val average = if (count == 0) null else roundedDivide(total, count.toLong())
    val small = entries.filter { it.amountCents <= 2000L }
    val nonRoutine = entries.filter { it.isOneTimeExpense }
}

data class CategoryChange(val categoryId: Long, val current: PurchaseGroup, val previous: PurchaseGroup) {
    val delta = current.total - previous.total

    // 先固定上期笔均，只改变笔数。避免先舍入笔均或先用 Long 乘笔数导致的误差。
    val frequencyEffect = if (previous.count == 0 || current.count == 0) null else
        previous.total.toBigDecimal().multiply((current.count - previous.count).toBigDecimal())
            .divide(previous.count.toBigDecimal(), 0, RoundingMode.HALF_UP).longValueExact()
    val averageEffect = frequencyEffect?.let { delta - it }
}

data class MonthlyComparison(
    val insight: SpendingInsight,
    val current: List<Long>,
    val previous: List<Long>,
    val categories: List<CategoryChange>,
) {
    val comparable get() = insight.previousPeriod.hasEntries
    val changes = categories.filter { it.delta != 0L }.map { it.categoryId to it.delta }
}

internal fun monthlyComparison(month: YearMonth, today: LocalDate, rows: List<EntryRecord>): MonthlyComparison? {
    if (month > YearMonth.from(today) || rows.isEmpty()) return null
    val (current, previous) = rows.partition { it.date >= month.atDay(1) }
    val insight = buildSpendingInsight(month, today, current, previous)
    if (insight.period.expenseCents == 0L && insight.previousPeriod.expenseCents == 0L) return null

    fun purchases(entries: List<EntryRecord>, period: SpendingPeriod) = entries.filter {
        it.type == EntryType.EXPENSE && it.refundOf == null && it.date in period.start..period.end
    }.sortedWith(compareByDescending<EntryRecord> { it.date }.thenByDescending { it.id })

    fun cumulative(entries: List<EntryRecord>, period: SpendingPeriod): List<Long> {
        val daily = LongArray(period.end.dayOfMonth)
        for (entry in entries) daily[entry.date.dayOfMonth - 1] += entry.amountCents
        return daily.runningFold(0L, Long::plus)
    }

    val now = purchases(current, insight.period)
    val prior = purchases(previous, insight.previousPeriod)
    val byCategory = now.groupBy { it.categoryId }
    val priorByCategory = prior.groupBy { it.categoryId }
    val categories = (byCategory.keys + priorByCategory.keys).map { id ->
        CategoryChange(id, PurchaseGroup(byCategory[id].orEmpty()), PurchaseGroup(priorByCategory[id].orEmpty()))
    }.sortedByDescending { abs(it.delta) }
    return MonthlyComparison(insight, cumulative(now, insight.period), cumulative(prior, insight.previousPeriod), categories)
}
