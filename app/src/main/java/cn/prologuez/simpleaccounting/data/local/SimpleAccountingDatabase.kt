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
import cn.prologuez.simpleaccounting.data.local.entity.BudgetEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity

@Database(
    entities = [EntryEntity::class, CategoryEntity::class, BudgetEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class SimpleAccountingDatabase : RoomDatabase() {

    abstract fun entryDao(): EntryDao

    abstract fun categoryDao(): CategoryDao

    abstract fun budgetDao(): BudgetDao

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

        fun build(context: Context): SimpleAccountingDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SimpleAccountingDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
