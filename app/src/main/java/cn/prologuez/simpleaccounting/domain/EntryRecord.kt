package cn.prologuez.simpleaccounting.domain

import java.time.LocalDate

/**
 * 仓库与界面之间传递的一条账目，已把存储细节（epochDay、类型编码）还原成领域概念。
 *
 * [amountCents] 恒为正数，收支方向由 [type] 决定；[date] 是纯本地日期，
 * 不含时间与时区，避免深夜记账被算到前一天或上一个月。
 */
data class EntryRecord(
    val id: Long,
    val type: EntryType,
    val amountCents: Long,
    val categoryId: Long,
    val note: String,
    val date: LocalDate,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val isOneTimeExpense: Boolean = false,
)
