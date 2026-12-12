package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.EntryRecord
import cn.prologuez.simpleaccounting.domain.MoneyFlow
import cn.prologuez.simpleaccounting.domain.MonthTotals
import cn.prologuez.simpleaccounting.domain.buildSpendingInsight
import cn.prologuez.simpleaccounting.domain.calculateMonthTotals
import java.time.LocalDate
import java.time.YearMonth

/**
 * 月度总览：把一个月的账目、分类名与本月 / 上月预算组装成一屏界面状态。
 *
 * 月度列表和预算使用整月合计，觉察使用自己的取数区间。
 * Flow 只负责喂数据，界面只负责渲染。
 */
fun buildMonthOverview(
    month: YearMonth,
    today: LocalDate,
    entries: List<EntryRecord>,
    previousMonthEntries: List<EntryRecord> = emptyList(),
    categoryNames: Map<Long, String> = emptyMap(),
    budgetCents: Long = 0L,
    previousBudgetCents: Long = 0L,
): HomeUiState {
    val totals = entries.filterNot { it.date.isAfter(today) }.toMonthTotals()

    return HomeUiState(
        month = month,
        asOfDate = today,
        totals = totals,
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
        budgetCents = budgetCents,
        previousBudgetCents = previousBudgetCents,
        insight = buildSpendingInsight(
            month = month,
            today = today,
            entries = entries,
            previousEntries = previousMonthEntries,
        ),
    )
}

private fun List<EntryRecord>.toMonthTotals(): MonthTotals =
    calculateMonthTotals(map { MoneyFlow(type = it.type, amountCents = it.amountCents) })
