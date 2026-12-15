package cn.prologuez.simpleaccounting.data.export

import cn.prologuez.simpleaccounting.domain.Plan
import cn.prologuez.simpleaccounting.domain.review
import cn.prologuez.simpleaccounting.domain.poolBalance
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.data.repository.EntryDraft
import cn.prologuez.simpleaccounting.data.repository.RoomEntryFormSaver
import cn.prologuez.simpleaccounting.data.repository.RoomTagRepository
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.local.entity.BudgetEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryBudgetEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryTagCrossRef
import cn.prologuez.simpleaccounting.data.local.entity.TagEntity
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import cn.prologuez.simpleaccounting.domain.ReturnKind
import cn.prologuez.simpleaccounting.data.repository.Returns
import cn.prologuez.simpleaccounting.data.repository.RoomEntryRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LedgerBackupTest {
    @Test fun tripDoesNotDoubleCountReducedLivingAllowanceOrChildReserve() = runBlocking {
        withDatabase { db ->
            val dao = db.entryDao()
            val month = java.time.YearMonth.of(2024, 6)
            val first = month.atDay(11).toEpochDay()
            val year = Plan(1, "年度", 1000000, month.atDay(1).withDayOfYear(1).toEpochDay(),
                month.atDay(1).withDayOfYear(366).toEpochDay(), true)
            val trip = Plan(2, "旅行", 300000, first, first + 4, false, parent = 1)
            dao.insertPlan(year)
            dao.insertPlan(trip)
            db.budgetDao().change(month.toString(), 180000)
            dao.changeScene(null, cn.prologuez.simpleaccounting.domain.Scene(
                month.toString(), 2, first, first + 4, true, true, 180000, 150000, 150000,
            ))
            dao.insert(EntryEntity(1, 3500, 0, 1, "午餐", first, 1, 1, planId = 2))
            assertTrue(runCatching { dao.settle(month.review(180000, 0), null) }.isFailure)
            dao.settle(month.review(150000, 0).copy(pooled = true), null)
            assertTrue(runCatching { dao.settle(trip.review(3500).copy(pooled = true), null) }.isFailure)
            dao.settle(year.review(3500).copy(pooled = true), null)
            assertTrue(runCatching { dao.savePlan(trip.copy(parent = 0)) }.isFailure)
            assertTrue(runCatching { dao.savePlan(trip.copy(id = 0)) }.isFailure)
            assertEquals(1146500L, dao.settlements().poolBalance())
            assertEquals(1, dao.count())
        }
    }

    @Test fun settlementChecksSnapshotAndRevisionWithoutCreatingEntries() = runBlocking {
        withDatabase { db ->
            val dao = db.entryDao()
            val month = java.time.YearMonth.now().minusMonths(2)
            db.budgetDao().change(month.toString(), 200000)
            val request = month.review(200000, 0).copy(pooled = true)
            dao.settle(request, null)
            assertTrue(runCatching { dao.settle(request, null) }.isFailure)
            assertTrue(runCatching { db.budgetDao().change(month.toString(), null) }.isFailure)
            assertEquals(0, dao.count())
            val first = dao.settlements().single()
            db.budgetDao().change(month.toString(), 150000)
            assertTrue(runCatching { dao.settle(request.copy(pooled = false), first.id) }.isFailure)
            dao.settle(request.copy(amount = 150000), first.id)
            assertEquals(150000L, dao.settlements().poolBalance())
            dao.settle(request.copy(amount = 150000, pooled = false), dao.settlements().first().id)
            assertEquals(0L, dao.settlements().poolBalance())
            val backup = LedgerBackup(db)
            val bytes = backup.export()
            backup.restore(bytes.inputStream())
            assertEquals(3, dao.settlements().size)
            val invalid = JSONObject(bytes.toString(Charsets.UTF_8))
            invalid.getJSONArray("settlements").getJSONArray(0).put(1, 99)
            assertTrue(runCatching { backup.restore(invalid.toString().byteInputStream()) }.isFailure)
            assertArrayEquals(bytes, backup.export())
            val future = month.plusMonths(3)
            db.budgetDao().change(future.toString(), 500)
            assertTrue(runCatching { dao.settle(future.review(500, 0), null) }.isFailure)
        }
    }

    @Test fun sceneAdjustmentsAreAtomicAndRestorable() = runBlocking {
        withDatabase { db ->
            val dao = db.entryDao()
            val first = LocalDate.of(2026, 6, 11).toEpochDay()
            dao.insertPlan(Plan(1, "旅行", 50000, first, first + 4, false))
            db.budgetDao().change("2026-06", 180000)
            val scene = cn.prologuez.simpleaccounting.domain.Scene(
                "2026-06", 1, first, first + 4, true, true, 180000, 150000, 150000,
            )
            dao.changeScene(null, scene)
            val backup = LedgerBackup(db)
            val bytes = backup.export()
            assertTrue(runCatching { db.budgetDao().change(scene.month, null) }.isFailure)
            dao.changeScene(scene, scene.copy(end = first + 2, suggested = 162000, confirmed = 160000))
            assertEquals(160000L, dao.budget(scene.month))
            backup.restore(bytes.inputStream())
            assertEquals(listOf(scene), dao.defaults())
            assertEquals(150000L, dao.budget(scene.month))
            dao.changeScene(scene, null)
            assertEquals(180000L, dao.budget(scene.month))
        }
    }

    @Test
    fun `备份恢复后七张表与账目属性一致`() = runBlocking {
        withDatabase { original ->
            seed(original)
            val bytes = LedgerBackup(original).export()
            withDatabase { restored ->
                LedgerBackup(restored).restore(bytes.inputStream())
                assertArrayEquals(bytes, LedgerBackup(restored).export())
                assertEquals("游戏", restored.ledgerBackupDao().entries().single().note)
                assertEquals(listOf(EntryTagCrossRef(2, 3)), restored.ledgerBackupDao().links())
                assertTrue(restored.ledgerBackupDao().entries().single().isOneTimeExpense)
            }
        }
    }

    @Test
    fun `非法关联和中途写入失败均保留本机账本`() = runBlocking {
        withDatabase { existing ->
            seed(existing)
            val backup = LedgerBackup(existing)
            val original = backup.export()
            val broken = JSONObject(original.toString(Charsets.UTF_8))
                .put("entryTags", JSONArray().put(JSONArray().put(2).put(999)))
            assertTrue(runCatching { backup.restore(broken.toString().byteInputStream()) }.isFailure)
            assertArrayEquals(original, backup.export())

            existing.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER reject_backup_entry BEFORE INSERT ON entries " +
                    "BEGIN SELECT RAISE(ABORT, 'forced restore failure'); END",
            )
            assertTrue(runCatching { backup.restore(original.inputStream()) }.isFailure)
            assertArrayEquals(original, backup.export())
        }
    }

    @Test fun restoresV1AndRejectsInvalidLimitsAtomically() = runBlocking {
        withDatabase { db ->
            seed(db)
            val backup = LedgerBackup(db)
            val original = backup.export()
            val json = JSONObject(original.toString(Charsets.UTF_8))
            val limits = json.getJSONArray("categoryBudgets")
            assertEquals(35000L, limits.getJSONArray(0).getLong(2))
            limits.getJSONArray(0).put(1, 999)
            assertTrue(runCatching { backup.restore(json.toString().byteInputStream()) }.isFailure)
            assertArrayEquals(original, backup.export())
            json.remove("categoryBudgets")
            json.getJSONArray("entries").getJSONArray(0).apply { remove(11); remove(10); remove(9) }
            json.put("version", 1)
            backup.restore(json.toString().byteInputStream())
            assertTrue(db.ledgerBackupDao().limits().isEmpty())
            assertEquals(80000L, db.ledgerBackupDao().budgets().single().amountCents)
        }
    }

    @Test fun linkedReturnsAreAtomicAndSurviveBackup() = runBlocking {
        withDatabase { db ->
            seed(db)
            val dao = db.entryDao()
            val store = Returns(db)
            val day = LocalDate.now()
            val original = requireNotNull(dao.getById(2)).copy(occurredOn = day.minusMonths(1).toEpochDay())
            dao.update(original)
            val backup = LedgerBackup(db)
            val legacy = JSONObject(backup.export().toString(Charsets.UTF_8)).put("version", 2)
            legacy.getJSONArray("entries").getJSONArray(0).apply { remove(11); remove(10); remove(9) }
            backup.restore(legacy.toString().byteInputStream())
            assertTrue(runCatching { store.add(original, 10, day.plusDays(1), ReturnKind.REFUND) }.isFailure)
            assertTrue(runCatching { store.add(original, 10, day.minusMonths(2), ReturnKind.REFUND) }.isFailure)
            val first = store.add(original, 12000, day, ReturnKind.REFUND)
            store.add(original, 10000, day, ReturnKind.REIMBURSE)
            val accepted = coroutineScope {
                List(2) { async { runCatching { store.add(original, 10000, day, ReturnKind.ADVANCE) }.isSuccess } }
                    .count { it.await() }
            }
            assertEquals(1, accepted)
            assertEquals(0L, store.history(2).remaining)
            assertTrue(runCatching { store.add(original, 1, day, ReturnKind.REFUND) }.isFailure)
            val repo = RoomEntryRepository(dao)
            assertTrue(runCatching { repo.delete(listOf(2L, first)) }.isFailure)
            assertTrue(runCatching { dao.guardedUpdate(original) }.isFailure)
            val bytes = backup.export()
            backup.restore(bytes.inputStream())
            assertEquals(setOf(1, 2, 3), store.history(2).items.map { it.returnKind }.toSet())
            val bad = JSONObject(bytes.toString(Charsets.UTF_8))
            val row = bad.getJSONArray("entries").getJSONArray(1)
            row.put(9, 999)
            assertTrue(runCatching { backup.restore(bad.toString().byteInputStream()) }.isFailure)
            row.put(9, 2).put(10, 99)
            assertTrue(runCatching { backup.restore(bad.toString().byteInputStream()) }.isFailure)
            row.put(10, 1).put(1, 12001)
            assertTrue(runCatching { backup.restore(bad.toString().byteInputStream()) }.isFailure)
            assertArrayEquals(bytes, backup.export())
            repo.delete(store.history(2).items.map { it.id })
            repo.delete(2L)
            assertEquals(0, dao.count())
        }
    }

    @Test fun plansSurviveEditsLateReturnsAndFailedRestore() = runBlocking {
        withDatabase { db ->
            seed(db)
            val dao = db.entryDao()
            val backup = LedgerBackup(db)
            val legacy = JSONObject(backup.export().toString(Charsets.UTF_8)).put("version", 3)
            legacy.remove("plans")
            legacy.getJSONArray("entries").getJSONArray(0).remove(11)
            backup.restore(legacy.toString().byteInputStream())
            assertEquals(0L, dao.getById(2)?.planId)
            val date = LocalDate.now().minusDays(2)
            val day = date.toEpochDay()
            val trip = Plan(1, "旅行", 10000, day, day, false)
            dao.insertPlan(trip)
            val repo = RoomEntryRepository(dao)
            val saver = RoomEntryFormSaver(db, repo, RoomTagRepository(db.tagDao(), db.entryTagDao()))
            val draft = EntryDraft(2, EntryType.EXPENSE, 32000, 1, date, "游戏", true, setOf(3), -1)
            saver.save(draft)
            assertEquals(-1L, dao.getById(2)?.planId)
            saver.save(draft.copy(planId = 1))
            assertTrue(runCatching { saver.save(draft.copy(planId = 1, date = date.plusDays(1))) }.isFailure)
            assertTrue(runCatching { dao.savePlan(trip.copy(start = day + 1, end = day + 2)) }.isFailure)
            dao.savePlan(trip.copy(archived = true))
            dao.settle(trip.review(32000).copy(pooled = true), null)
            assertEquals(-22000L, dao.settlements().poolBalance())
            val id = Returns(db).add(requireNotNull(dao.getById(2)), 500, LocalDate.now(), ReturnKind.REFUND)
            assertEquals(1L, dao.getById(id)?.planId)
            val previous = dao.settlements().single()
            assertTrue(runCatching { dao.settle(previous.copy(pooled = false), previous.id) }.isFailure)
            dao.settle(trip.review(31500).copy(pooled = true), previous.id)
            assertEquals(-21500L, dao.settlements().poolBalance())
            val bytes = backup.export()
            backup.restore(bytes.inputStream())
            assertArrayEquals(bytes, backup.export())
            val bad = JSONObject(bytes.toString(Charsets.UTF_8))
            val row = bad.getJSONArray("entries").getJSONArray(1)
            for (invalid in listOf(-1, 999)) {
                row.put(11, invalid)
                assertTrue(runCatching { backup.restore(bad.toString().byteInputStream()) }.isFailure)
            }
            row.put(11, 1)
            bad.getJSONArray("plans").getJSONArray(0).put(6, 1)
            assertTrue(runCatching { backup.restore(bad.toString().byteInputStream()) }.isFailure)
            assertArrayEquals(bytes, backup.export())
            repo.delete(id)
            repo.delete(2L)
            assertEquals(0, dao.count())
        }
    }

    private suspend fun withDatabase(block: suspend (SimpleAccountingDatabase) -> Unit) {
        val database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        try {
            block(database)
        } finally {
            database.close()
        }
    }

    private suspend fun seed(database: SimpleAccountingDatabase) {
        val dao = database.ledgerBackupDao()
        dao.insertCategories(listOf(CategoryEntity(1, "娱乐", 0, isArchived = true)))
        dao.insertEntries(listOf(EntryEntity(
            id = 2, amountCents = 32000, type = 0, categoryId = 1, note = "游戏",
            occurredOn = LocalDate.of(2026, 11, 1).toEpochDay(),
            createdAt = 1234, updatedAt = 5678, isOneTimeExpense = true,
        )))
        dao.insertBudgets(listOf(BudgetEntity("2026-11", 80000)))
        dao.insertLimits(listOf(CategoryBudgetEntity("2026-11", 1, 35000)))
        dao.insertTags(listOf(TagEntity(3, "一次采购", isArchived = true)))
        dao.insertLinks(listOf(EntryTagCrossRef(2, 3)))
    }
}
