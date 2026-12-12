package cn.prologuez.simpleaccounting.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import cn.prologuez.simpleaccounting.data.local.entity.BudgetEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryBudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM category_budgets WHERE yearMonth = :month")
    fun observeLimits(month: String): Flow<List<CategoryBudgetEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM categories WHERE id = :id AND type = 0 AND isArchived = 0)")
    suspend fun activeExpenseCategory(id: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLimit(limit: CategoryBudgetEntity)

    @androidx.room.Transaction
    suspend fun setLimit(limit: CategoryBudgetEntity) {
        require(activeExpenseCategory(limit.categoryId))
        upsertLimit(limit)
    }

    @Query("DELETE FROM category_budgets WHERE yearMonth = :month AND categoryId = :id")
    suspend fun deleteLimit(month: String, id: Long)


    /** 观察某月预算；没有记录时发出 null。 */
    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth")
    fun observe(yearMonth: String): Flow<BudgetEntity?>

    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth")
    suspend fun get(yearMonth: String): BudgetEntity?

    /** 设置或覆盖某月预算（一个月只有一条记录）。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE yearMonth = :yearMonth")
    suspend fun delete(yearMonth: String)

    @Query("SELECT COUNT(*) FROM budgets")
    suspend fun count(): Int
}
