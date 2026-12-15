package cn.prologuez.simpleaccounting.data.local.dao

import cn.prologuez.simpleaccounting.domain.Plan
import cn.prologuez.simpleaccounting.domain.Settlement
import cn.prologuez.simpleaccounting.domain.Scene
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import cn.prologuez.simpleaccounting.data.local.entity.BudgetEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryBudgetEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryTagCrossRef
import cn.prologuez.simpleaccounting.data.local.entity.TagEntity

@Dao
interface LedgerBackupDao {
    @Query("SELECT * FROM settlements ORDER BY 1, 2") suspend fun settlements(): List<Settlement>
    @Query("DELETE FROM settlements") suspend fun clearSettlements()
    @Insert suspend fun insertSettlements(rows: List<Settlement>)

    @Query("SELECT * FROM scenes ORDER BY 1, 2") suspend fun scenes(): List<Scene>
    @Query("DELETE FROM scenes") suspend fun clearScenes()
    @Insert suspend fun insertScenes(rows: List<Scene>)

    @Query("SELECT * FROM plans ORDER BY id") suspend fun plans(): List<Plan>
    @Query("DELETE FROM plans") suspend fun clearPlans()
    @Insert suspend fun insertPlans(plans: List<Plan>)

    @Query("SELECT * FROM category_budgets ORDER BY yearMonth, categoryId")
    suspend fun limits(): List<CategoryBudgetEntity>
    @Query("DELETE FROM category_budgets") suspend fun clearLimits()
    @Insert suspend fun insertLimits(limits: List<CategoryBudgetEntity>)

    @Query("SELECT * FROM entries ORDER BY id") suspend fun entries(): List<EntryEntity>
    @Query("SELECT * FROM categories ORDER BY id") suspend fun categories(): List<CategoryEntity>
    @Query("SELECT * FROM budgets ORDER BY yearMonth") suspend fun budgets(): List<BudgetEntity>
    @Query("SELECT * FROM tags ORDER BY id") suspend fun tags(): List<TagEntity>
    @Query("SELECT * FROM entry_tags ORDER BY entryId, tagId") suspend fun links(): List<EntryTagCrossRef>

    @Query("DELETE FROM entries") suspend fun clearEntries()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM budgets") suspend fun clearBudgets()
    @Query("DELETE FROM tags") suspend fun clearTags()

    @Insert suspend fun insertEntries(entries: List<EntryEntity>)
    @Insert suspend fun insertCategories(categories: List<CategoryEntity>)
    @Insert suspend fun insertBudgets(budgets: List<BudgetEntity>)
    @Insert suspend fun insertTags(tags: List<TagEntity>)
    @Insert suspend fun insertLinks(links: List<EntryTagCrossRef>)
}
