package cn.prologuez.simpleaccounting.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TagMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SimpleAccountingDatabase::class.java,
    )

    @Test
    fun `从v2升级到v3后旧账目保留且标签关系可用`() {
        helper.createDatabase(TEST_DATABASE, 2).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, sortOrder, isArchived) " +
                    "VALUES (1, '吃饭', 0, 0, 0)",
            )
            db.execSQL(
                "INSERT INTO entries " +
                    "(id, amountCents, type, categoryId, note, occurredOn, createdAt, updatedAt) " +
                    "VALUES (1, 3200, 0, 1, '午饭', 20333, 1000, 1000)",
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DATABASE,
            3,
            true,
            SimpleAccountingDatabase.MIGRATION_2_3,
        )
        migrated.use { db ->
            db.query("SELECT note FROM entries WHERE id = 1").use { cursor ->
                cursor.moveToFirst()
                assertEquals("午饭", cursor.getString(0))
            }
            db.execSQL("INSERT INTO tags (id, name, isArchived) VALUES (1, '出差', 0)")
            db.execSQL("INSERT INTO entry_tags (entryId, tagId) VALUES (1, 1)")
            db.query("SELECT COUNT(*) FROM entry_tags").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
        }
    }

    @Test
    fun `从v3升级保留账目预算标签关联并默认未标记`() {
        helper.createDatabase(ONE_TIME_EXPENSE_DATABASE, 3).use { db ->
            db.execSQL("INSERT INTO categories VALUES (1, '娱乐', 0, 0, 0)")
            db.execSQL(
                "INSERT INTO entries " +
                    "(id, amountCents, type, categoryId, note, occurredOn, createdAt, updatedAt) " +
                    "VALUES (1, 32000, 0, 1, '游戏', 20333, 1000, 1000)",
            )
            db.execSQL("INSERT INTO tags (id, name, isArchived) VALUES (1, '娱乐', 0)")
            db.execSQL("INSERT INTO entry_tags (entryId, tagId) VALUES (1, 1)")
            db.execSQL("INSERT INTO budgets (yearMonth, amountCents) VALUES ('2026-09', 60000)")
        }

        helper.runMigrationsAndValidate(
            ONE_TIME_EXPENSE_DATABASE, 4, true, SimpleAccountingDatabase.MIGRATION_3_4,
        ).use { db ->
            db.query(
                "SELECT e.note, e.amountCents, e.isOneTimeExpense, c.name, et.tagId, t.name, b.amountCents " +
                    "FROM entries e JOIN categories c ON e.categoryId = c.id " +
                    "JOIN entry_tags et ON e.id = et.entryId JOIN tags t ON et.tagId = t.id " +
                    "JOIN budgets b ON b.yearMonth = '2026-09' WHERE e.id = 1",
            ).use { cursor ->
                check(cursor.moveToFirst())
                assertEquals("游戏", cursor.getString(0))
                assertEquals(32000L, cursor.getLong(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals("娱乐", cursor.getString(3))
                assertEquals(1L, cursor.getLong(4))
                assertEquals("娱乐", cursor.getString(5))
                assertEquals(60000L, cursor.getLong(6))
            }
        }
    }

    private companion object {
        const val TEST_DATABASE = "tag-migration-test.db"
        const val ONE_TIME_EXPENSE_DATABASE = "one-time-expense-migration-test.db"
    }
}
