package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Category
import cn.prologuez.simpleaccounting.domain.budgetPace
import cn.prologuez.simpleaccounting.domain.InsightScope
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.MonthTotals
import cn.prologuez.simpleaccounting.domain.SpendingInsight
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** 列表里的一行账目。 */
data class EntryRow(
    val id: Long,
    val date: LocalDate,
    val categoryName: String,
    val note: String,
    val type: EntryType,
    val amountCents: Long,
    val categoryId: Long = 0,
    val refundOf: Long? = null,
    val planId: Long = 0,
)

data class CategoryLimit(
    val category: Category,
    val limit: Long,
    val expenses: List<EntryRow>,
) {
    val netCents = expenses.sumOf { if (it.refundOf == null) it.amountCents else -it.amountCents }
    val spent = netCents.coerceAtLeast(0)
}

/** 首页（月度账目）界面状态。 */
data class HomeUiState(
    val month: YearMonth,
    val totals: MonthTotals = MonthTotals.EMPTY,
    val rows: List<EntryRow> = emptyList(),
    /** 首次数据还没读出来时为 true，避免先闪一下空态再出列表 */
    val isLoading: Boolean = false,
    /** 本月预算（分）：0 表示未设置 */
    val budgetCents: Long = 0L,
    /** 上个月预算（分）：0 表示上月也没设过，用于「沿用上月预算」 */
    val previousBudgetCents: Long = 0L,
    /** 觉察视图数据；首次加载期间为 null，界面不显示这一行 */
    val insight: SpendingInsight? = null,
    val asOfDate: LocalDate = LocalDate.now(),
    val categoryLimits: List<CategoryLimit> = emptyList(),
    val living: MonthTotals = totals,
) {
    val pace = budgetPace(month, asOfDate, budgetCents, living.budgetSpent)
    val isEmpty: Boolean get() = !isLoading && rows.isEmpty()

    /** 预算已设置才画总额/剩余/进度条，否则走虚线加号入口 */
    val hasBudget: Boolean get() = budgetCents > 0L

    /** 可以沿用的上月预算 */
    val canUsePreviousBudget: Boolean get() = previousBudgetCents > 0L

    /** 没有账目的月份不显示觉察行，避免「空白 + 一堆 0」的噪音 */
    val visibleInsight: SpendingInsight? get() = if (isEmpty) null else insight

    companion object {
        fun loading(month: YearMonth, date: LocalDate = LocalDate.now()) =
            HomeUiState(month = month, isLoading = true, asOfDate = date)
    }
}

/** 分类被归档删除或查询不到时的兜底名称。 */
const val UNKNOWN_CATEGORY_NAME = "未分类"

private val MONTH_LABEL_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM")

fun formatMonthLabel(month: YearMonth): String = month.format(MONTH_LABEL_FORMAT)

/**
 * 金额带方向符号。符号与收支配色同时给出，不依赖颜色区分收支。
 */
fun EntryRow.signedAmountText(): String = when (type) {
    EntryType.INCOME -> "+${Money.formatCents(amountCents)}"
    EntryType.EXPENSE -> if (refundOf != null) "+${Money.formatCents(amountCents)}" else "−${Money.formatCents(amountCents)}"
}

fun MonthTotals.incomeText(): String = "+${Money.formatCents(incomeCents)}"

fun MonthTotals.expenseText(): String = "−${Money.formatCents(expenseCents)}"

fun SpendingInsight.monthOverMonthText(): String {
    if (!previousPeriod.hasEntries && period.hasEntries) return "上月同期无匹配记录"
    val comparison = "较上月同期"
    val difference = allExpenses.differenceCents
    return when {
        difference > 0L -> "${comparison}多花 ¥${Money.formatCents(difference)}"
        difference < 0L -> "${comparison}少花 ¥${Money.formatCents(-difference)}"
        !previousPeriod.hasEntries && !period.hasEntries -> "同期无账目"
        else -> "${comparison}持平"
    }
}

fun SpendingInsight.dailyAverageText(): String = "日均支出 ¥${Money.formatCents(dailyAverageCents)}"

fun SpendingInsight.daysScopeText(): String = when (scope) {
    InsightScope.ELAPSED_DAYS -> "按已过 $daysInScope 天"
    InsightScope.FULL_MONTH -> "按整月 $daysInScope 天"
}

/** 环比百分比带符号显示：+12% / −8% / 0%。 */
fun signedPercentText(percent: Long): String = when {
    percent > 0 -> "+$percent%"
    percent < 0 -> "−${-percent}%"
    else -> "0%"
}

fun budgetStatusText(remainingCents: Long): String = when {
    remainingCents < 0L -> "已超支 ¥${Money.formatCents(-remainingCents)}"
    remainingCents == 0L -> "预算已用完"
    else -> "预算还剩 ¥${Money.formatCents(remainingCents)}"
}

/**
 * 新增账目时的默认日期。
 *
 * 看当月就用今天；看历史月份时落回该月的「同一天」，
 * 该月没有这一天（例如 31 号看 2 月）就退到月末，避免报错或跳到别的月份。
 */
fun defaultEntryDate(month: YearMonth, today: LocalDate): LocalDate =
    if (YearMonth.from(today) == month) {
        today
    } else {
        month.atDay(minOf(today.dayOfMonth, month.lengthOfMonth()))
    }

fun netText(cents: Long) = (if (cents < 0) "−" else "") + "¥" + Money.formatCents(cents)

fun MonthTotals.returnBreakdown() = buildString {
    append("原支出 ¥${Money.formatCents(expenseCents)} · 退款 ¥${Money.formatCents(refundCents)}")
    if (returnedCents > refundCents) append(" · 报销及垫付收回 ¥${Money.formatCents(returnedCents - refundCents)}")
}
