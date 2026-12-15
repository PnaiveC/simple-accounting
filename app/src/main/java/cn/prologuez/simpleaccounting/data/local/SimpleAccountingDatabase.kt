package cn.prologuez.simpleaccounting.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import cn.prologuez.simpleaccounting.data.local.dao.BudgetDao
import cn.prologuez.simpleaccounting.data.local.dao.CategoryDao
import cn.prologuez.simpleaccounting.data.local.dao.EntryDao
import cn.prologuez.simpleaccounting.data.local.dao.EntryTagDao
import cn.prologuez.simpleaccounting.data.local.dao.LedgerBackupDao
import cn.prologuez.simpleaccounting.data.local.dao.TagDao
import cn.prologuez.simpleaccounting.data.local.entity.BudgetEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryBudgetEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryTagCrossRef
import cn.prologuez.simpleaccounting.data.local.entity.TagEntity

@Database(
    entities = [
        cn.prologuez.simpleaccounting.domain.Settlement::class,
        cn.prologuez.simpleaccounting.domain.Scene::class,
        EntryEntity::class,
        cn.prologuez.simpleaccounting.domain.Plan::class,
        CategoryEntity::class,
        BudgetEntity::class,
        CategoryBudgetEntity::class,
        TagEntity::class,
        EntryTagCrossRef::class,
    ],
    version = 9,
    exportSchema = true,
)
abstract class SimpleAccountingDatabase : RoomDatabase() {

    abstract fun entryDao(): EntryDao

    abstract fun categoryDao(): CategoryDao

    abstract fun budgetDao(): BudgetDao

    abstract fun tagDao(): TagDao

    abstract fun entryTagDao(): EntryTagDao

    abstract fun ledgerBackupDao(): LedgerBackupDao

    companion object {
        private const val DATABASE_NAME = "simple-accounting.db"

        /**
         * v1 -> v2：只新增 `budgets` 表。
         *
         * 用迁移而不是 `fallbackToDestructiveMigration`：账目是用户唯一的资产，
         * 升级绝不能把 `entries` / `categories` 清掉。
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `budgets` (" +
                        "`yearMonth` TEXT NOT NULL, " +
                        "`amountCents` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`yearMonth`))",
                )
            }
        }

        /** v2 -> v3：新增标签表和账目—标签多对多关联，不改动已有账目与分类。 */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tags` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`isArchived` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `entry_tags` (" +
                        "`entryId` INTEGER NOT NULL, " +
                        "`tagId` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`entryId`, `tagId`), " +
                        "FOREIGN KEY(`entryId`) REFERENCES `entries`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_entry_tags_tagId` " +
                        "ON `entry_tags` (`tagId`)",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `entries` ADD COLUMN `isOneTimeExpense` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE settlements (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, planId INTEGER NOT NULL, label TEXT NOT NULL, start INTEGER NOT NULL, end INTEGER NOT NULL, amount INTEGER NOT NULL, spent INTEGER NOT NULL, pooled INTEGER NOT NULL, created INTEGER NOT NULL)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE scenes (month TEXT NOT NULL, planId INTEGER NOT NULL, start INTEGER NOT NULL, end INTEGER NOT NULL, preselect INTEGER NOT NULL, exclude INTEGER NOT NULL, original INTEGER NOT NULL, suggested INTEGER NOT NULL, confirmed INTEGER NOT NULL, PRIMARY KEY(month, planId))")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN planId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE plans (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "name TEXT NOT NULL, cents INTEGER NOT NULL, start INTEGER NOT NULL, end INTEGER NOT NULL, " +
                    "annual INTEGER NOT NULL, parent INTEGER NOT NULL, archived INTEGER NOT NULL)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN refundOf INTEGER")
                db.execSQL("ALTER TABLE entries ADD COLUMN returnKind INTEGER")
                db.execSQL("CREATE INDEX index_entries_refundOf ON entries(refundOf)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE category_budgets (yearMonth TEXT NOT NULL, categoryId INTEGER NOT NULL, " +
                        "amountCents INTEGER NOT NULL, PRIMARY KEY(yearMonth, categoryId), " +
                        "FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE NO ACTION)",
                )
                db.execSQL("CREATE INDEX index_category_budgets_categoryId ON category_budgets(categoryId)")
            }
        }

        fun build(context: Context): SimpleAccountingDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SimpleAccountingDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                .build()
    }
}
