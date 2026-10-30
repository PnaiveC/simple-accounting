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

    private companion object {
        const val TEST_DATABASE = "tag-migration-test.db"
    }
}
