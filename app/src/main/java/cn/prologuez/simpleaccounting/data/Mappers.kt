package cn.prologuez.simpleaccounting.data

import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.domain.Category
import cn.prologuez.simpleaccounting.domain.EntryRecord
import cn.prologuez.simpleaccounting.domain.EntryType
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
    isOneTimeExpense = isOneTimeExpense,
    refundOf = refundOf,
    planId = planId,
    returnKind = returnKind?.let { cn.prologuez.simpleaccounting.domain.ReturnKind.fromCode(it) },
)

fun List<EntryEntity>.toRecords(): List<EntryRecord> = map { it.toRecord() }

/** 存储实体 → 领域分类：让分类规则与 ViewModel 不再 import Room 实体。 */
fun CategoryEntity.toCategory(): Category = Category(
    id = id,
    name = name,
    type = EntryType.fromCode(type),
    isArchived = isArchived,
    sortOrder = sortOrder,
)

fun List<CategoryEntity>.toCategories(): List<Category> = map { it.toCategory() }
