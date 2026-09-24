package cn.prologuez.simpleaccounting.data

import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.FALLBACK_CATEGORY_NAME

/**
 * 首次启动写入的默认分类。不选择分类时用「其它」。
 */
object DefaultCategories {

    /** 未选择分类时的兜底分类名 */
    const val FALLBACK_NAME = FALLBACK_CATEGORY_NAME

    private val EXPENSE_NAMES = listOf("吃饭", "娱乐", "交通", "生活", "其它")
    private val INCOME_NAMES = listOf("其它")

    fun all(): List<CategoryEntity> = buildList {
        EXPENSE_NAMES.forEachIndexed { index, name ->
            add(CategoryEntity(name = name, type = EntryType.EXPENSE.code, sortOrder = index))
        }
        INCOME_NAMES.forEachIndexed { index, name ->
            add(CategoryEntity(name = name, type = EntryType.INCOME.code, sortOrder = index))
        }
    }
}
