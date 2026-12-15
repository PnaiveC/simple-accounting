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
    @Query("SELECT EXISTS(SELECT 1 FROM scenes WHERE month = :month AND confirmed > 0)")
    suspend fun adjusted(month: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM settlements WHERE planId = 0 AND start = :first)")
    suspend fun settled(first: Long): Boolean

    @androidx.room.Transaction
    suspend fun change(month: String, amount: Long?) {
        require(!adjusted(month)) { "请在专项场景中修改已调整的生活费" }
        require(amount != null || !settled(java.time.YearMonth.parse(month).atDay(1).toEpochDay())) {
            "已结算月份请保留生活费预算"
        }
        if (amount == null) delete(month) else upsert(BudgetEntity(month, amount))
    }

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
