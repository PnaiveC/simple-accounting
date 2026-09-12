package cn.prologuez.simpleaccounting.data.repository

import cn.prologuez.simpleaccounting.data.DefaultCategories
import cn.prologuez.simpleaccounting.data.local.dao.CategoryDao
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.domain.EntryType
import kotlinx.coroutines.flow.Flow

class CategoryRepository(
    private val categoryDao: CategoryDao,
) {

    fun observeAll(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    /** 含已归档分类，供 CSV 导出还原历史账目的分类名。 */
    suspend fun getAll(): List<CategoryEntity> = categoryDao.getAll()

    suspend fun categoriesOf(type: EntryType): List<CategoryEntity> = categoryDao.getByType(type.code)

    /**
     * 首次启动写入默认分类；已有分类时直接跳过，可重复调用。
     */
    suspend fun ensureSeeded() {
        if (categoryDao.count() == 0) {
            categoryDao.insertAll(DefaultCategories.all())
        }
    }

    /**
     * 记一笔时默认选中的分类：优先「其它」，没有则退回该类型的第一个分类。
     */
    suspend fun defaultCategoryOf(type: EntryType): CategoryEntity? =
        categoryDao.findByName(DefaultCategories.FALLBACK_NAME, type.code)
            ?: categoryDao.getByType(type.code).firstOrNull()
}
