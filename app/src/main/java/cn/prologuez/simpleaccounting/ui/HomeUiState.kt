package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.EntryRecord
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.MoneyFlow
import cn.prologuez.simpleaccounting.domain.MonthTotals
import cn.prologuez.simpleaccounting.domain.calculateMonthTotals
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
)

/** 首页（月度账目）界面状态。 */
data class HomeUiState(
    val month: YearMonth,
    val totals: MonthTotals = MonthTotals.EMPTY,
    val rows: List<EntryRow> = emptyList(),
    /** 首次数据还没读出来时为 true，避免先闪一下空态再出列表 */
    val isLoading: Boolean = false,
) {
    val isEmpty: Boolean get() = !isLoading && rows.isEmpty()

    companion object {
        fun loading(month: YearMonth): HomeUiState = HomeUiState(month = month, isLoading = true)
    }
}

/** 分类被归档删除或查询不到时的兜底名称。 */
const val UNKNOWN_CATEGORY_NAME = "未分类"

private val MONTH_LABEL_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM")
private val DATE_LABEL_FORMAT = DateTimeFormatter.ofPattern("MM-dd")

fun formatMonthLabel(month: YearMonth): String = month.format(MONTH_LABEL_FORMAT)

fun formatDateLabel(date: LocalDate): String = date.format(DATE_LABEL_FORMAT)

/**
 * 金额带方向符号。符号与收支配色同时给出，不依赖颜色区分收支。
 */
fun EntryRow.signedAmountText(): String = when (type) {
    EntryType.INCOME -> "+${Money.formatCents(amountCents)}"
    EntryType.EXPENSE -> "−${Money.formatCents(amountCents)}"
}

fun MonthTotals.incomeText(): String = "+${Money.formatCents(incomeCents)}"

fun MonthTotals.expenseText(): String = "−${Money.formatCents(expenseCents)}"

/** 选择态下的勾选/取消勾选。 */
fun toggleSelection(selected: Set<Long>, id: Long): Set<Long> =
    if (id in selected) selected - id else selected + id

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

/**
 * 把某个月的账目与分类名映射成界面状态。纯函数，便于单测。
 *
 * 排序：日期倒序；同一天按 id 倒序（后录入的排在上面）。
 */
fun buildHomeUiState(
    month: YearMonth,
    entries: List<EntryRecord>,
    categoryNames: Map<Long, String>,
): HomeUiState = HomeUiState(
    month = month,
    totals = calculateMonthTotals(entries.map { MoneyFlow(type = it.type, amountCents = it.amountCents) }),
    rows = entries
        .sortedWith(compareByDescending<EntryRecord> { it.date }.thenByDescending { it.id })
        .map { entry ->
            EntryRow(
                id = entry.id,
                date = entry.date,
                categoryName = categoryNames[entry.categoryId] ?: UNKNOWN_CATEGORY_NAME,
                note = entry.note,
                type = entry.type,
                amountCents = entry.amountCents,
            )
        },
    isLoading = false,
)
