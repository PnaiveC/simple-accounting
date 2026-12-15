package cn.prologuez.simpleaccounting.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B1 的关键验收：v1 -> v2 用迁移建 `budgets` 表，**旧账目一条都不能丢**。
 *
 * 用 `app/schemas/1.json` 建 v1 库（androidTest 的 assets 里已有），
 * 升级到 v2 后校验数据仍在，并且新表可用。
 */
@RunWith(AndroidJUnit4::class)
class BudgetMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SimpleAccountingDatabase::class.java,
    )

    @Test
    fun `从v1升级到v2后旧账目与分类都还在`() {
        helper.createDatabase(TEST_DATABASE, 1).use { db ->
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
            2,
            true,
            SimpleAccountingDatabase.MIGRATION_1_2,
        )
        migrated.use { db ->
            db.query("SELECT amountCents, note FROM entries WHERE id = 1").use { cursor ->
                cursor.moveToFirst()
                assertEquals(3_200L, cursor.getLong(0))
                assertEquals("午饭", cursor.getString(1))
            }
            db.query("SELECT name FROM categories WHERE id = 1").use { cursor ->
                cursor.moveToFirst()
                assertEquals("吃饭", cursor.getString(0))
            }
            // 新表建好了，并且可以直接写入读取
            db.execSQL("INSERT INTO budgets (yearMonth, amountCents) VALUES ('2026-09', 300000)")
            db.query("SELECT amountCents FROM budgets WHERE yearMonth = '2026-09'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(300_000L, cursor.getLong(0))
            }
        }
    }

    @Test
    fun `升级后Room校验通过，迁移SQL与实体定义一致`() {
        helper.createDatabase(TEST_DATABASE, 1).close()

        // runMigrationsAndValidate 会按 Room 编译出的 v2 schema 校验迁移结果
        val migrated = helper.runMigrationsAndValidate(
            TEST_DATABASE,
            2,
            true,
            SimpleAccountingDatabase.MIGRATION_1_2,
        )
        migrated.use { db ->
            db.query("SELECT COUNT(*) FROM budgets").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun upgradePreservesMonthlyLimitAndStartsWithNoCategoryLimits() {
        val name = "category-budget-upgrade.db"
        helper.createDatabase(name, 4).use {
            it.execSQL("INSERT INTO budgets VALUES ('2026-12', 300000)")
        }
        helper.runMigrationsAndValidate(name, 5, true, SimpleAccountingDatabase.MIGRATION_4_5).use { db ->
            db.query("SELECT amountCents, (SELECT COUNT(*) FROM category_budgets) FROM budgets").use {
                check(it.moveToFirst())
                assertEquals(300000L, it.getLong(0))
                assertEquals(0, it.getInt(1))
            }
        }
    }

    private companion object {
        /** 迁移测试用的库名，与正式库区分开 */
        const val TEST_DATABASE = "budget-migration-test.db"
    }

    @Test
    fun `首个发布数据库可以沿完整迁移链升级到现版本`() {
        val name = "complete-migration-test.db"
        helper.createDatabase(name, 1).use {
            it.execSQL("INSERT INTO categories VALUES (1, '吃饭', 0, 0, 0)")
            it.execSQL("INSERT INTO entries VALUES (2, 3200, 0, 1, '午饭', 20333, 1000, 1000)")
        }
        helper.runMigrationsAndValidate(
            name, 9, true,
            SimpleAccountingDatabase.MIGRATION_1_2,
            SimpleAccountingDatabase.MIGRATION_2_3,
            SimpleAccountingDatabase.MIGRATION_3_4,
            SimpleAccountingDatabase.MIGRATION_4_5,
            SimpleAccountingDatabase.MIGRATION_5_6,
            SimpleAccountingDatabase.MIGRATION_6_7,
            SimpleAccountingDatabase.MIGRATION_7_8,
            SimpleAccountingDatabase.MIGRATION_8_9,
        ).use { database ->
            database.query("SELECT amountCents, isOneTimeExpense FROM entries WHERE id = 2 AND refundOf IS NULL AND planId = 0").use {
                check(it.moveToFirst())
                assertEquals(3200L, it.getLong(0))
                assertEquals(0, it.getInt(1))
            }
        }
    }
}
