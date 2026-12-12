package cn.prologuez.simpleaccounting.data.export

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
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LedgerBackupTest {
    @Test
    fun `备份恢复后六张表与账目属性一致`() = runBlocking {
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
            json.put("version", 1)
            backup.restore(json.toString().byteInputStream())
            assertTrue(db.ledgerBackupDao().limits().isEmpty())
            assertEquals(80000L, db.ledgerBackupDao().budgets().single().amountCents)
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
