package cn.prologuez.simpleaccounting.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

enum class ReportPeriodType {
    MONTH,
    YEAR,
}

enum class ReportDimension {
    CATEGORY,
    TAG,
}

/** 报表的观察范围；月份保留当前锚点，切回月视图时不会丢掉原月份。 */
data class ReportPeriod(
    val type: ReportPeriodType,
    val anchorMonth: YearMonth,
) {
    val startDate: LocalDate
        get() = when (type) {
            ReportPeriodType.MONTH -> anchorMonth.atDay(1)
            ReportPeriodType.YEAR -> anchorMonth.withMonth(1).atDay(1)
        }

    val endDate: LocalDate
        get() = when (type) {
            ReportPeriodType.MONTH -> anchorMonth.atEndOfMonth()
            ReportPeriodType.YEAR -> anchorMonth.withMonth(12).atEndOfMonth()
        }

    val label: String
        get() = when (type) {
            ReportPeriodType.MONTH -> anchorMonth.toString()
            ReportPeriodType.YEAR -> anchorMonth.year.toString()
        }

    fun move(steps: Long): ReportPeriod = when (type) {
        ReportPeriodType.MONTH -> copy(anchorMonth = anchorMonth.plusMonths(steps))
        ReportPeriodType.YEAR -> copy(anchorMonth = anchorMonth.plusYears(steps))
    }

    fun withType(nextType: ReportPeriodType): ReportPeriod = copy(type = nextType)
}

/** 顶部筛选条件；多个条件同时生效时取交集。 */
data class ReportFilters(
    val minimumAmountCents: Long? = null,
    val categoryIds: Set<Long> = emptySet(),
    val type: EntryType? = null,
    val nonRoutine: Boolean? = null,
    val planId: Long? = null,
) {
    init { require(nonRoutine == null || type == EntryType.EXPENSE) }

    val isActive: Boolean
        get() = planId != null || minimumAmountCents != null || categoryIds.isNotEmpty() || type != null

    val activeCount: Int
        get() = listOf(
            minimumAmountCents != null,
            categoryIds.isNotEmpty(),
            type != null,
            planId != null,
        ).count { it }

    fun matches(entry: ReportEntry): Boolean {
        if (planId != null && (entry.type != EntryType.EXPENSE || entry.planId != planId)) return false
        if (minimumAmountCents != null && entry.amountCents <= minimumAmountCents) return false
        if (categoryIds.isNotEmpty() && entry.categoryId !in categoryIds) return false
        if (type != null && entry.type != type) return false
        if (nonRoutine != null && (entry.type != EntryType.EXPENSE || entry.nonRoutine != nonRoutine)) return false
        return true
    }
}

data class ReportEntry(
    val id: Long,
    val type: EntryType,
    val amountCents: Long,
    val categoryId: Long,
    val date: LocalDate,
    val tagIds: Set<Long>,
    val nonRoutine: Boolean = false,
    val returnKind: ReturnKind? = null,
    val planId: Long = 0,
    val note: String = "",
)

data class ReportOverview(
    val expenseCents: Long = 0L,
    val incomeCents: Long = 0L,
    val elapsedDays: Int = 0,
    val largestCents: Long = 0,
    val count: Int = 0,
    val nonRoutineCents: Long = 0,
    val nonRoutineCount: Int = 0,
    val refundCents: Long = 0,
    val returnedCents: Long = 0,
) {
    val balanceCents: Long get() = incomeCents - expenseCents + returnedCents
    val dailyAverageCents: Long
        get() = if (elapsedDays <= 0) 0L else roundedDivide(expenseCents, elapsedDays.toLong())
}

data class ReportTrendPoint(
    val label: String,
    val incomeCents: Long,
    val expenseCents: Long,
)

data class ReportShare(
    val id: Long,
    val name: String,
    val amountCents: Long,
    /** 万分之一，即 500 表示 5%；用整数避免金额与比例走浮点。 */
    val basisPoints: Int,
)

data class ReportDailyRow(
    val date: LocalDate,
    val incomeCents: Long,
    val expenseCents: Long,
    val returnedCents: Long = 0,
) {
    val balanceCents: Long get() = incomeCents - expenseCents + returnedCents
}

data class ReportAggregate(
    val overview: ReportOverview = ReportOverview(),
    val trend: List<ReportTrendPoint> = emptyList(),
    val shares: List<ReportShare> = emptyList(),
    val dailyRows: List<ReportDailyRow> = emptyList(),
    val matchingEntryCount: Int = 0,
    val budgetComparable: Boolean = false,
    val costs: List<CostGroup> = emptyList(),
)

/**
 * 报表计算：
 * - 总览、趋势和日报表使用全部已筛选账目；
 * - 分类/标签环形图只取当前选择的收支类型；
 * - 标签维度按每条账目的每个标签分别累计，因此标签金额总和允许大于账目总额；
 * - 百分比统一以当前环形图展示项的总金额为分母。
 */
fun buildReport(
    period: ReportPeriod,
    today: LocalDate,
    entries: List<ReportEntry>,
    categoryNames: Map<Long, String>,
    tagNames: Map<Long, String>,
    filters: ReportFilters,
    dimension: ReportDimension,
    shareType: EntryType,
): ReportAggregate {
    val range = period.startDate..minOf(period.endDate, today)
    val matched = entries
        .asSequence()
        .filter { it.date in range }
        .filter(filters::matches)
        .sortedBy { it.date }
        .toList()

    val filtered = matched.filter { it.returnKind == null }
    fun List<ReportEntry>.totals() = calculateMonthTotals(map { MoneyFlow(it.type, it.amountCents, it.returnKind) })
    val totals = matched.totals()
    val dailyRows = matched.groupBy { it.date }.map { (date, dayEntries) ->
        val day = dayEntries.totals()
        ReportDailyRow(date, day.incomeCents, day.expenseCents, day.returnedCents)
    }.sortedByDescending { it.date }

    val special = filtered.filter { it.type == EntryType.EXPENSE && it.nonRoutine }
    val overview = ReportOverview(
        returnedCents = totals.returnedCents,
        refundCents = totals.refundCents,
        largestCents = filtered.maxOfOrNull { it.amountCents } ?: 0,
        count = filtered.size,
        nonRoutineCents = special.sumOf { it.amountCents },
        nonRoutineCount = special.size,
        expenseCents = totals.expenseCents,
        incomeCents = totals.incomeCents,
        elapsedDays = elapsedDays(period, today),
    )

    val trend = when (period.type) {
        ReportPeriodType.MONTH -> {
            val byDay = filtered.groupBy { it.date.dayOfMonth }
            (1..period.anchorMonth.lengthOfMonth()).map { day ->
                val dayEntries = byDay[day].orEmpty()
                ReportTrendPoint(
                    label = "%02d".format(day),
                    incomeCents = dayEntries.sumOf { if (it.type == EntryType.INCOME) it.amountCents else 0L },
                    expenseCents = dayEntries.sumOf { if (it.type == EntryType.EXPENSE) it.amountCents else 0L },
                )
            }
        }

        ReportPeriodType.YEAR -> {
            val byMonth = filtered.groupBy { it.date.monthValue }
            (1..12).map { month ->
                val monthEntries = byMonth[month].orEmpty()
                ReportTrendPoint(
                    label = "${month}月",
                    incomeCents = monthEntries.sumOf { if (it.type == EntryType.INCOME) it.amountCents else 0L },
                    expenseCents = monthEntries.sumOf { if (it.type == EntryType.EXPENSE) it.amountCents else 0L },
                )
            }
        }
    }

    val shares = buildShares(
        entries = filtered,
        dimension = dimension,
        shareType = shareType,
        categoryNames = categoryNames,
        tagNames = tagNames,
    )

    return ReportAggregate(
        overview = overview,
        trend = trend,
        shares = shares,
        dailyRows = dailyRows,
        matchingEntryCount = matched.size,
        costs = expenseBreakdown(filtered, tagNames),
        // 生活费按净额扣减，原始消费趋势只在两者范围相同时与预算比较。
        budgetComparable = matched.none { it.returnKind != null || (it.type == EntryType.EXPENSE && it.planId != 0L) },
    )
}

private fun buildShares(
    entries: List<ReportEntry>,
    dimension: ReportDimension,
    shareType: EntryType,
    categoryNames: Map<Long, String>,
    tagNames: Map<Long, String>,
): List<ReportShare> {
    val amounts = linkedMapOf<Long, Long>()
    entries.asSequence()
        .filter { it.type == shareType }
        .forEach { entry ->
            when (dimension) {
                ReportDimension.CATEGORY -> {
                    amounts[entry.categoryId] = (amounts[entry.categoryId] ?: 0L) + entry.amountCents
                }

                ReportDimension.TAG -> entry.tagIds.forEach { tagId ->
                    amounts[tagId] = (amounts[tagId] ?: 0L) + entry.amountCents
                }
            }
        }

    val total = amounts.values.sum()
    if (total <= 0L) return emptyList()

    return amounts.map { (id, amount) ->
        ReportShare(
            id = id,
            name = when (dimension) {
                ReportDimension.CATEGORY -> categoryNames[id] ?: "未知分类"
                ReportDimension.TAG -> tagNames[id] ?: "未知标签"
            },
            amountCents = amount,
            basisPoints = ((amount * BASIS_POINTS) / total).toInt(),
        )
    }.sortedWith(compareByDescending<ReportShare> { it.amountCents }.thenBy { it.name })
}

private fun elapsedDays(period: ReportPeriod, today: LocalDate): Int = when {
    today.isBefore(period.startDate) -> 0
    today.isAfter(period.endDate) -> period.endDate.toEpochDay().minus(period.startDate.toEpochDay())
        .plus(1)
        .toInt()

    else -> today.toEpochDay().minus(period.startDate.toEpochDay()).plus(1).toInt()
}

/** 500 -> 5%，125 -> 1.25%，50 -> 0.5%。 */
fun formatBasisPoints(basisPoints: Int): String {
    val sign = if (basisPoints < 0) "−" else ""
    val magnitude = abs(basisPoints)
    val whole = magnitude / 100
    val decimals = magnitude % 100
    return when {
        decimals == 0 -> "$sign$whole%"
        decimals % 10 == 0 -> "$sign$whole.${decimals / 10}%"
        else -> "$sign$whole.${decimals.toString().padStart(2, '0')}%"
    }
}

/** 纵轴上限同时容纳柱状图和参考线，向上取整到整元。 */
fun reportReferenceLineCents(maxAmountCents: Long): Long {
    if (maxAmountCents <= 0L) return 0L
    return ((maxAmountCents + 99L) / 100L) * 100L
}

private const val BASIS_POINTS = 10_000L

data class TrendGuides(
    val average: Long = 0,
    val median: Long = 0,
    val budget: Long? = null,
    val previous: List<Long> = emptyList(),
    val budgetInapplicable: Boolean = false,
)

fun trendGuides(
    period: ReportPeriod, today: LocalDate, points: List<ReportTrendPoint>,
    previous: List<ReportEntry>, filters: ReportFilters, monthlyBudget: Long,
    budgetComparable: Boolean = true,
): TrendGuides {
    val monthly = period.type == ReportPeriodType.MONTH
    val income = filters.type == EntryType.INCOME
    val end = minOf(today, period.endDate)
    if (end < period.startDate) return TrendGuides()
    val count = if (monthly) end.dayOfMonth else end.monthValue
    val amounts = points.take(count).map { if (income) it.incomeCents else it.expenseCents }.sorted()
    if (amounts.isEmpty()) return TrendGuides()
    val low = amounts[amounts.lastIndex / 2]
    val high = amounts[amounts.size / 2]
    val prior = period.move(-1)
    val values = LongArray(minOf(count, if (monthly) prior.anchorMonth.lengthOfMonth() else 12))
    for (entry in previous) {
        if (entry.returnKind != null) continue
        if (entry.date < prior.startDate || entry.date > prior.endDate) continue
        if (entry.type != (filters.type ?: EntryType.EXPENSE) || !filters.matches(entry)) continue
        val index = (if (monthly) entry.date.dayOfMonth else entry.date.monthValue) - 1
        if (index in values.indices) values[index] += entry.amountCents
    }
    val canCompareBudget = monthly && !income && budgetComparable && (filters.planId ?: 0L) == 0L &&
        filters.categoryIds.isEmpty() && filters.minimumAmountCents == null && filters.nonRoutine == null
    return TrendGuides(
        budgetInapplicable = !canCompareBudget,
        average = roundedDivide(amounts.sum(), amounts.size.toLong()),
        median = low + roundedDivide(high - low, 2L),
        budget = if (canCompareBudget && monthlyBudget > 0)
            roundedDivide(monthlyBudget, period.anchorMonth.lengthOfMonth().toLong()) else null,
        previous = values.toList(),
    )
}
