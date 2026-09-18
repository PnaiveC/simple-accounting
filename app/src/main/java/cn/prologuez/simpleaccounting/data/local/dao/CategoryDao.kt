package cn.prologuez.simpleaccounting.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories WHERE isArchived = 0 ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    /** 首页显示历史账目时需要包含已归档分类，避免删除分类后旧记录变成「未分类」。 */
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeAllIncludingArchived(): Flow<List<CategoryEntity>>

    /** 导出历史账目时也要能查到已归档分类的名称。 */
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query(
        """
        SELECT * FROM categories
        WHERE isArchived = 0 AND type = :type
        ORDER BY sortOrder ASC, id ASC
        """,
    )
    suspend fun getByType(type: Int): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE name = :name AND type = :type LIMIT 1")
    suspend fun findByName(name: String, type: Int): CategoryEntity?

    @Query("SELECT * FROM categories WHERE isArchived = 0 AND name = :name AND type = :type LIMIT 1")
    suspend fun findActiveByName(name: String, type: Int): CategoryEntity?

    @Query("SELECT MAX(sortOrder) FROM categories WHERE type = :type")
    suspend fun maxSortOrder(type: Int): Int?

    @Query("SELECT COUNT(*) FROM categories WHERE isArchived = 0 AND type = :type")
    suspend fun countActiveByType(type: Int): Int

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Insert
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Query("UPDATE categories SET isArchived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE categories SET isArchived = 0, sortOrder = :sortOrder WHERE id = :id")
    suspend fun restore(id: Long, sortOrder: Int)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int
}
