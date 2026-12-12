package cn.prologuez.simpleaccounting.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "category_budgets",
    primaryKeys = ["yearMonth", "categoryId"],
    foreignKeys = [ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"])],
    indices = [Index("categoryId")],
)
data class CategoryBudgetEntity(val yearMonth: String, val categoryId: Long, val amountCents: Long)
