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
 * 这里是「某个月 → [HomeUiState]」的唯一入口：合计只算一次，列表排序、分类名兜底、
 * 觉察口径（当月按已过天数 / 历史月按整月 / 上月无数据不编造百分比）都在这里定。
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
    val totals = entries.toMonthTotals()

    return HomeUiState(
        month = month,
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
            monthExpenseCents = totals.expenseCents,
            // 上月一条账目都没有时不编造百分比，交给界面显示「上月无数据」
            previousMonthExpenseCents = previousMonthEntries
                .takeIf { it.isNotEmpty() }
                ?.toMonthTotals()
                ?.expenseCents,
        ),
    )
}

/** 账目记录 → 月度合计。一次算好，列表与觉察共用同一份结果。 */
private fun List<EntryRecord>.toMonthTotals(): MonthTotals =
    calculateMonthTotals(map { MoneyFlow(type = it.type, amountCents = it.amountCents) })
