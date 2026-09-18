package cn.prologuez.simpleaccounting.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 某个月的总预算。
 *
 * - [yearMonth] 主键，固定 `2026-09` 格式（两处补零），月与月之间互相独立、不自动继承
 * - [amountCents] 单位「分」，恒为正数；不存记录或金额为 0 都表示「未设置」
 */
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val yearMonth: String,
    val amountCents: Long,
)
