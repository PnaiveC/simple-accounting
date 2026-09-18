package cn.prologuez.simpleaccounting.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import cn.prologuez.simpleaccounting.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {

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
