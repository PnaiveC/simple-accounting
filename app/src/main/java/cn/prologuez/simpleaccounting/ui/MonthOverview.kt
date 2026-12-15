package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.EntryRecord
import cn.prologuez.simpleaccounting.domain.Category
import cn.prologuez.simpleaccounting.domain.EntryType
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
    categories: List<Category> = emptyList(),
    limits: Map<Long, Long> = emptyMap(),
): HomeUiState {
    val totals = entries.filterNot { it.date.isAfter(today) }.toMonthTotals()

    val rows = entries
        .sortedWith(compareByDescending<EntryRecord> { it.date }.thenByDescending { it.id })
        .map { entry ->
            EntryRow(
                id = entry.id,
                planId = entry.planId,
                refundOf = entry.refundOf,
                categoryId = entry.categoryId,
                date = entry.date,
                categoryName = categoryNames[entry.categoryId] ?: UNKNOWN_CATEGORY_NAME,
                note = entry.returnKind?.label ?: entry.note,
                type = entry.type,
                amountCents = entry.amountCents,
            )
        }
    val expenses = rows.filter { it.planId == 0L && it.type == EntryType.EXPENSE && it.date <= today }.groupBy { it.categoryId }

    return HomeUiState(
        month = month,
        asOfDate = today,
        totals = totals,
        living = entries.filter { it.planId == 0L && it.date <= today }.toMonthTotals(),
        rows = rows,
        categoryLimits = categories.asSequence()
            .filter { it.type == EntryType.EXPENSE && (!it.isArchived || it.id in limits || expenses[it.id]?.any { row -> row.refundOf != null } == true) }
            .sortedWith(compareBy<Category> { it.id !in limits }.thenBy { it.sortOrder }.thenBy { it.id })
            .map { CategoryLimit(it, limits[it.id] ?: 0L, expenses[it.id].orEmpty()) }
            .toList(),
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
    calculateMonthTotals(filter { it.refundOf == null }.map { MoneyFlow(it.type, it.amountCents) }).copy(
        returnedCents = filter { it.refundOf != null }.sumOf { it.amountCents },
        refundCents = filter { it.returnKind == cn.prologuez.simpleaccounting.domain.ReturnKind.REFUND }.sumOf { it.amountCents },
    )
