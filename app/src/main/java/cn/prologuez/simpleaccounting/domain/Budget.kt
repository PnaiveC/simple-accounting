package cn.prologuez.simpleaccounting.domain

/**
 * 预算余量的分档（plan.md / v1.1-tasks.md）。
 *
 * 剩余 ≥30% 正常；<30% 预警；<10% 告警；已经超支单独一档。
 * 颜色只是辅助，界面必须同时给出百分比文字或进度条，不能只靠颜色传达状态。
 */
enum class BudgetLevel {
    NORMAL,
    WARNING,
    DANGER,
    OVERSPENT,
}

/** 本月还能花多少（单位：分）；超支时为负数。 */
fun budgetRemainingCents(totalCents: Long, spentCents: Long): Long = totalCents - spentCents

/**
 * 判定预算分档。[totalCents] 必须为正数——预算为 0 或没有预算时
 * 界面走「未设置」分支，不该调用这里。
 */
fun budgetLevelOf(totalCents: Long, spentCents: Long): BudgetLevel {
    require(totalCents > 0L) { "预算必须大于 0 才能分档：$totalCents" }
    val remaining = budgetRemainingCents(totalCents, spentCents)
    return when {
        remaining < 0L -> BudgetLevel.OVERSPENT
        // 用整数比较代替浮点比例：remaining / total < 1/10、< 3/10
        remaining * 10L < totalCents -> BudgetLevel.DANGER
        remaining * 10L < totalCents * 3L -> BudgetLevel.WARNING
        else -> BudgetLevel.NORMAL
    }
}

/**
 * 剩余百分比（四舍五入取整）。超支时为负数，
 * 例如预算 100 元已花 120 元返回 -20。
 */
fun budgetRemainingPercent(totalCents: Long, spentCents: Long): Int {
    require(totalCents > 0L) { "预算必须大于 0 才能算百分比：$totalCents" }
    return roundedDivide(budgetRemainingCents(totalCents, spentCents) * 100L, totalCents).toInt()
}

/**
 * 进度条填充比例，0.0~1.0（超支时满格）。
 *
 * 只用于画进度条宽度，不参与任何金额计算。
 */
fun budgetUsedFraction(totalCents: Long, spentCents: Long): Float {
    require(totalCents > 0L) { "预算必须大于 0 才能算进度：$totalCents" }
    if (spentCents <= 0L) return 0f
    val used = spentCents.toDouble() / totalCents.toDouble()
    return used.coerceIn(0.0, 1.0).toFloat()
}
