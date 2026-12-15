package cn.prologuez.simpleaccounting.data.local.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 一条账目。
 *
 * 约定：
 * - [amountCents] 恒为正数，单位「分」（方案 A），收支方向由 [type] 决定
 * - [occurredOn] 存 `LocalDate.toEpochDay()`，避免时间戳的时区问题把记录算错月份
 */
@Entity(
    tableName = "entries",
    indices = [Index("occurredOn"), Index("categoryId"), Index("refundOf")],
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amountCents: Long,
    /** 0=支出，1=收入，见 EntryType */
    val type: Int,
    val categoryId: Long,
    val note: String = "",
    val occurredOn: Long,
    val createdAt: Long,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0") val isOneTimeExpense: Boolean = false,
    val refundOf: Long? = null,
    val returnKind: Int? = null,
    @ColumnInfo(defaultValue = "0") val planId: Long = 0,
)
