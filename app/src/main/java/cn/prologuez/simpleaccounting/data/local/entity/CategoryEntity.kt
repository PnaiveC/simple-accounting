package cn.prologuez.simpleaccounting.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 分类（标签）。默认分类见 DefaultCategories。
 */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    /** 0=支出，1=收入，见 EntryType */
    val type: Int,
    val sortOrder: Int = 0,
    /** 归档而不是删除，避免历史账目失去分类信息 */
    val isArchived: Boolean = false,
)
