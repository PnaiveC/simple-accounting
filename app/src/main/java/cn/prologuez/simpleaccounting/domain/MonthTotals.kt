package cn.prologuez.simpleaccounting.domain

/** 计算月度合计所需的最小信息。 */
data class MoneyFlow(
    val type: EntryType,
    /** 恒为正数，单位「分」 */
    val amountCents: Long,
    val returnKind: ReturnKind? = null,
    val isReturn: Boolean = returnKind != null,
)

/** 某个月的收支合计（单位：分）。 */
data class MonthTotals(
    val incomeCents: Long = 0L,
    val expenseCents: Long = 0L,
    val returnedCents: Long = 0,
    val refundCents: Long = 0,
) {
    val netCents get() = expenseCents - returnedCents
    val budgetSpent get() = netCents.coerceAtLeast(0)
    /** 结余 = 收入 − 净支出 */
    val balanceCents: Long get() = incomeCents - netCents

    companion object {
        val EMPTY = MonthTotals()
    }
}

/**
 * 统计月度合计。金额一律为正数，收支方向由 [MoneyFlow.type] 决定。
 */
fun calculateMonthTotals(flows: List<MoneyFlow>): MonthTotals {
    var income = 0L
    var expense = 0L
    var returned = 0L
    var refunded = 0L
    for (flow in flows) {
        require(flow.amountCents >= 0L) { "金额不能为负：${flow.amountCents}" }
        if (flow.isReturn) {
            returned += flow.amountCents
            if (flow.returnKind == ReturnKind.REFUND) refunded += flow.amountCents
            continue
        }
        when (flow.type) {
            EntryType.INCOME -> income += flow.amountCents
            EntryType.EXPENSE -> expense += flow.amountCents
        }
    }
    return MonthTotals(income, expense, returned, refunded)
}
