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

    /** 导出历史账目时也要能查到已归档分类的名称。 */
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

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

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Insert
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int
}
