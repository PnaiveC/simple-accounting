package cn.prologuez.simpleaccounting.domain

enum class CostKind { DAILY, NON_ROUTINE, FIXED }

data class CostGroup(val kind: CostKind, val entries: List<ReportEntry>) {
    val total = entries.sumOf { it.amountCents }
}

/** 日常和非日常互斥。固定开销按用户的同名标签独立统计，可跨两类。 */
internal fun expenseBreakdown(filtered: List<ReportEntry>, tagNames: Map<Long, String>): List<CostGroup> {
    val expenses = filtered.filter { it.type == EntryType.EXPENSE && it.returnKind == null }
    if (expenses.isEmpty()) return emptyList()
    val (occasional, daily) = expenses.partition { it.nonRoutine }
    val fixedIds = tagNames.filterValues { it == "固定开销" }.keys
    val fixed = expenses.filter { entry -> entry.tagIds.any { it in fixedIds } }
    return listOf(
        CostGroup(CostKind.DAILY, daily.asReversed()),
        CostGroup(CostKind.NON_ROUTINE, occasional.asReversed()),
        CostGroup(CostKind.FIXED, fixed.asReversed()),
    )
}
