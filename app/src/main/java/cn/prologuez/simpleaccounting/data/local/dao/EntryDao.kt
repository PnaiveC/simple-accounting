package cn.prologuez.simpleaccounting.data.local.dao

import cn.prologuez.simpleaccounting.domain.Plan
import cn.prologuez.simpleaccounting.domain.Settlement
import cn.prologuez.simpleaccounting.domain.Scene
import cn.prologuez.simpleaccounting.domain.validatePlans
import cn.prologuez.simpleaccounting.data.toRecords
import cn.prologuez.simpleaccounting.domain.review
import cn.prologuez.simpleaccounting.domain.netExpense
import cn.prologuez.simpleaccounting.domain.balance
import cn.prologuez.simpleaccounting.domain.poolBalance
import java.time.LocalDate
import java.time.YearMonth
import androidx.room.Transaction
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    @Query("SELECT MAX(occurredOn) FROM entries WHERE occurredOn <= :today")
    fun latestDay(today: Long): Flow<Long?>


    @Query("SELECT * FROM settlements ORDER BY id DESC")
    fun observeSettlements(): Flow<List<Settlement>>

    @Query("SELECT * FROM settlements ORDER BY id DESC")
    suspend fun settlements(): List<Settlement>

    @Insert suspend fun appendSettlement(row: Settlement)

    @Query("SELECT * FROM entries WHERE planId = :root OR planId IN (SELECT id FROM plans WHERE parent = :root)")
    suspend fun familyEntries(root: Long): List<EntryEntity>

    // Recheck both the snapshot and its prior revision inside the same write transaction.
    @Transaction
    suspend fun settle(request: Settlement, previousId: Long?) {
        val today = LocalDate.now().toEpochDay()
        require(request.end < today)
        val history = settlements()
        val previous = history.firstOrNull { it.key == request.key }
        require(previous?.id == previousId)
        require(previous == null || !previous.matches(request) || previous.pooled != request.pooled)
        val current = if (request.planId == 0L) {
            val month = YearMonth.from(LocalDate.ofEpochDay(request.start))
            val limit = requireNotNull(budget(month.toString()))
            require(limit > 0)
            val rows = getBetween(request.start, request.end).toRecords().filter { it.planId == 0L }
            month.review(limit, rows.netExpense().coerceAtLeast(0))
        } else {
            val plans = plans()
            val plan = plans.single { it.id == request.planId && it.parent == 0L }
            plan.review(plan.balance(plans, familyEntries(plan.id).toRecords(), today).spent)
        }
        require(current.matches(request))
        appendSettlement(current.copy(pooled = request.pooled, created = System.currentTimeMillis()))
        settlements().poolBalance()
    }

    @Query("SELECT * FROM scenes WHERE month = :month")
    fun observeScenes(month: String): Flow<List<Scene>>

    @Query("SELECT scenes.* FROM scenes JOIN plans ON plans.id = scenes.planId WHERE plans.archived = 0 AND preselect = 1")
    suspend fun defaults(): List<Scene>

    @Query("SELECT * FROM scenes")
    suspend fun scenes(): List<Scene>

    @Query("SELECT amountCents FROM budgets WHERE yearMonth = :month")
    suspend fun budget(month: String): Long?

    @Query("UPDATE budgets SET amountCents = :amount WHERE yearMonth = :month")
    suspend fun adjust(month: String, amount: Long): Int

    @Insert suspend fun insertScene(scene: Scene)

    @Query("DELETE FROM scenes WHERE month = :month AND planId = :id")
    suspend fun removeScene(month: String, id: Long)

    @Transaction
    suspend fun changeScene(old: Scene?, next: Scene?) {
        val key = next ?: requireNotNull(old)
        val others = scenes().filter { it.month == key.month }
        require(others.singleOrNull { it.planId == key.planId } == old)
        val current = budget(key.month) ?: 0L
        val base = old?.takeIf { it.confirmed > 0 }?.original ?: current
        if (next != null) require(next.original == base)
        removeScene(key.month, key.planId)
        if (next != null) insertScene(next)
        val amount = next?.confirmed?.takeIf { it > 0 } ?: base
        if (current != amount) require(adjust(key.month, amount) == 1)
        cn.prologuez.simpleaccounting.domain.validateScenes(
            scenes().filter { it.month == key.month }, plans(), mapOf(key.month to amount),
        )
    }

    @Query("SELECT * FROM plans ORDER BY start DESC, id")
    fun observePlans(): Flow<List<Plan>>

    @Query("SELECT * FROM entries WHERE planId > 0 ORDER BY occurredOn DESC, id DESC")
    fun observePlanned(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM plans")
    suspend fun plans(): List<Plan>

    @Insert suspend fun insertPlan(plan: Plan): Long
    @Update suspend fun updatePlan(plan: Plan): Int

    @Query("SELECT EXISTS(SELECT 1 FROM entries WHERE planId = :id AND refundOf IS NULL AND occurredOn NOT BETWEEN :first AND :last)")
    suspend fun outside(id: Long, first: Long, last: Long): Boolean

    @Transaction
    suspend fun savePlan(plan: Plan) {
        if (plan.id == 0L) {
            require(plan.parent == 0L || settlements().none { it.planId == plan.parent }) {
                "已结算预算不能新增下级"
            }
            insertPlan(plan)
        } else {
            val before = plans().single { it.id == plan.id }
            val settled = settlements().map { it.planId }.filter { it > 0 }.toSet()
            require(plan.id !in settled || (plan.parent == 0L && plan.start == before.start && plan.end == before.end)) {
                "已结算预算不能修改周期或上级"
            }
            require(before.parent == plan.parent || (before.parent !in settled && plan.parent !in settled)) {
                "已结算预算不能转移下级"
            }
            require(!outside(plan.id, plan.start, plan.end)) { "已有支出超出新周期，请先调整归属" }
            require(updatePlan(plan) == 1)
        }
        validatePlans(plans())
        require(scenes().filter { it.planId == plan.id }.all { plan.covers(it.start) && plan.covers(it.end) }) {
            "请先修改场景日期"
        }
    }

    @Query("UPDATE entries SET planId = :planId WHERE id = :id")
    suspend fun assign(id: Long, planId: Long)

    @Query("SELECT * FROM entries WHERE refundOf = :id ORDER BY occurredOn DESC, id DESC")
    suspend fun returnsFor(id: Long): List<EntryEntity>

    @Transaction
    suspend fun guardedUpdate(entry: EntryEntity) {
        val original = requireNotNull(getById(entry.id))
        require(original.refundOf == null && entry.refundOf == null && !hasReturns(listOf(entry.id))) {
            "请先删除关联回款"
        }
        update(entry)
    }

    @Query("SELECT EXISTS(SELECT 1 FROM entries WHERE refundOf IN (:ids))")
    suspend fun hasReturns(ids: List<Long>): Boolean

    @Transaction
    suspend fun guardedDelete(ids: List<Long>) {
        require(!hasReturns(ids)) { "请先删除关联回款" }
        deleteByIds(ids)
    }


    /** 按月查询：排序规则为「账目日期倒序 + 录入时间倒序」，最新的在最上面。 */
    @Query(
        """
        SELECT * FROM entries
        WHERE occurredOn BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY occurredOn DESC, createdAt DESC, id DESC
        """,
    )
    fun observeBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<EntryEntity>>

    @Query(
        """
        SELECT * FROM entries
        WHERE occurredOn BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY occurredOn ASC, createdAt ASC, id ASC
        """,
    )
    fun observeBetweenAscending(
        startEpochDay: Long,
        endEpochDay: Long,
    ): Flow<List<EntryEntity>>

    @Query(
        """
        SELECT * FROM entries
        WHERE occurredOn BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY occurredOn DESC, createdAt DESC, id DESC
        """,
    )
    suspend fun getBetween(startEpochDay: Long, endEpochDay: Long): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun getById(id: Long): EntryEntity?

    /** CSV 导出（T8）要按时间顺序备份全部账目。 */
    @Query("SELECT * FROM entries ORDER BY occurredOn ASC, createdAt ASC, id ASC")
    suspend fun getAll(): List<EntryEntity>

    @Insert
    suspend fun insert(entry: EntryEntity): Long

    @Update
    suspend fun update(entry: EntryEntity)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM entries WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM entries")
    suspend fun count(): Int
}
