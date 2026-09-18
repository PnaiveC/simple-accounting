package cn.prologuez.simpleaccounting.data.repository

import cn.prologuez.simpleaccounting.data.local.dao.BudgetDao
import cn.prologuez.simpleaccounting.data.local.entity.BudgetEntity
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 预算仓库：界面只跟它打交道。
 *
 * 金额对外统一是「分」，未设置用 0 表示，界面上「0」与「没有记录」不再区分
 * （plan.md：无预算或预算为 0 都视为未设置）。
 */
class BudgetRepository(
    private val budgetDao: BudgetDao,
) {

    /** 观察某月预算，未设置时发出 0。 */
    fun observeAmount(month: YearMonth): Flow<Long> =
        budgetDao.observe(month.toStorageKey()).map { it.readableAmount() }

    /** 读取某月预算，未设置时返回 0。 */
    suspend fun amount(month: YearMonth): Long =
        budgetDao.get(month.toStorageKey()).readableAmount()

    /**
     * 设置某月预算。金额必须为正数（单位：分）；
     * 想回到「未设置」用 [clear]，不要写 0。
     */
    suspend fun set(month: YearMonth, amountCents: Long) {
        require(amountCents > 0L) { "预算必须大于 0：$amountCents" }
        budgetDao.upsert(BudgetEntity(yearMonth = month.toStorageKey(), amountCents = amountCents))
    }

    /** 清除某月预算，回到「未设置」。 */
    suspend fun clear(month: YearMonth) = budgetDao.delete(month.toStorageKey())
}

/** 存储键与界面显示、CSV 统一用 `2026-09`，`YearMonth.toString()` 正好是这个格式。 */
private fun YearMonth.toStorageKey(): String = toString()

private fun BudgetEntity?.readableAmount(): Long =
    this?.amountCents?.coerceAtLeast(0L) ?: 0L
