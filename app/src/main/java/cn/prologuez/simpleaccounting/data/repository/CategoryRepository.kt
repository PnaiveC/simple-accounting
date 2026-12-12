package cn.prologuez.simpleaccounting.data.repository

import androidx.room.withTransaction
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase

import cn.prologuez.simpleaccounting.data.DefaultCategories
import cn.prologuez.simpleaccounting.data.local.dao.CategoryDao
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.domain.EntryType
import kotlinx.coroutines.flow.Flow

/**
 * 分类仓库：界面只跟它打交道。
 *
 * 生产实现是 [RoomCategoryRepository]；测试用 `app/src/test` 里的内存实现。
 * 分类的可选项与默认选中规则在 S4 会收进一个纯规则 module，这里只负责存取。
 */
interface CategoryRepository {

    fun observeAll(): Flow<List<CategoryEntity>>

    fun observeAllIncludingArchived(): Flow<List<CategoryEntity>>

    /** 含已归档分类，供 CSV 导出还原历史账目的分类名。 */
    suspend fun getAll(): List<CategoryEntity>

    suspend fun categoriesOf(type: EntryType): List<CategoryEntity>

    /**
     * 首次启动写入默认分类；已有分类时直接跳过，可重复调用。
     */
    suspend fun ensureSeeded()

    /**
     * 记一笔时默认选中的分类：优先「其它」，没有则退回该类型的第一个分类。
     */
    suspend fun defaultCategoryOf(type: EntryType): CategoryEntity?

    /**
     * 新增分类；同名已归档分类会恢复，避免用户删除后重新添加时出现两个同名项。
     *
     * @return 分类 id
     */
    suspend fun add(type: EntryType, name: String): Long

    /**
     * 删除分类。采用归档而不是物理删除，历史账目仍能显示原分类名。
     * 每种收支类型至少保留一个分类，否则表单会无法保存。
     */
    suspend fun archive(categoryId: Long)
}

/** Room 实现：唯一的生产 adapter。 */
class RoomCategoryRepository(
    private val database: SimpleAccountingDatabase,
) : CategoryRepository {
    private val categoryDao: CategoryDao = database.categoryDao()

    override fun observeAll(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    override fun observeAllIncludingArchived(): Flow<List<CategoryEntity>> =
        categoryDao.observeAllIncludingArchived()

    override suspend fun getAll(): List<CategoryEntity> = categoryDao.getAll()

    override suspend fun categoriesOf(type: EntryType): List<CategoryEntity> =
        categoryDao.getByType(type.code)

    override suspend fun ensureSeeded(): Unit = database.withTransaction {
        if (categoryDao.count() == 0) {
            categoryDao.insertAll(DefaultCategories.all())
        }
    }

    override suspend fun defaultCategoryOf(type: EntryType): CategoryEntity? =
        categoryDao.findByName(DefaultCategories.FALLBACK_NAME, type.code)
            ?.takeUnless { it.isArchived }
            ?: categoryDao.getByType(type.code).firstOrNull()

    override suspend fun add(type: EntryType, name: String): Long = database.withTransaction {
        val normalized = name.trim()
        require(normalized.isNotEmpty()) { "分类名称不能为空" }
        require(normalized.length <= MAX_CATEGORY_NAME_LENGTH) {
            "分类名称最多 $MAX_CATEGORY_NAME_LENGTH 个字"
        }
        require(categoryDao.findActiveByName(normalized, type.code) == null) { "分类已存在" }

        val nextSortOrder = (categoryDao.maxSortOrder(type.code) ?: -1) + 1
        val archived = categoryDao.findByName(normalized, type.code)?.takeIf { it.isArchived }
        if (archived != null) {
            categoryDao.restore(archived.id, nextSortOrder)
            return@withTransaction archived.id
        }
        categoryDao.insert(
            CategoryEntity(
                name = normalized,
                type = type.code,
                sortOrder = nextSortOrder,
            ),
        )
    }

    override suspend fun archive(categoryId: Long) = database.withTransaction {
        val category = requireNotNull(categoryDao.getById(categoryId)) { "分类不存在：$categoryId" }
        require(!category.isArchived) { "分类已删除" }
        require(categoryDao.countActiveByType(category.type) > 1) { "每种收支至少保留一个分类" }
        categoryDao.archive(categoryId)
    }

    private companion object {
        const val MAX_CATEGORY_NAME_LENGTH = 12
    }
}
