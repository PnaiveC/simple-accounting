package cn.prologuez.simpleaccounting.data

import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.domain.EntryRecord
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.MoneyFlow
import cn.prologuez.simpleaccounting.domain.MonthTotals
import cn.prologuez.simpleaccounting.domain.calculateMonthTotals
import java.time.LocalDate

fun EntryEntity.toEntryType(): EntryType = EntryType.fromCode(type)

/** 存储实体 -> 领域记录：把 epochDay 与类型编码还原成界面能直接用的值。 */
fun EntryEntity.toRecord(): EntryRecord = EntryRecord(
    id = id,
    type = toEntryType(),
    amountCents = amountCents,
    categoryId = categoryId,
    note = note,
    date = LocalDate.ofEpochDay(occurredOn),
    createdAtMillis = createdAt,
    updatedAtMillis = updatedAt,
)

fun List<EntryEntity>.toRecords(): List<EntryRecord> = map { it.toRecord() }

fun List<EntryEntity>.toMonthTotals(): MonthTotals =
    calculateMonthTotals(map { MoneyFlow(type = it.toEntryType(), amountCents = it.amountCents) })
