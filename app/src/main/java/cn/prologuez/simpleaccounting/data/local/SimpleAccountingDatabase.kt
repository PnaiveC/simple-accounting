package cn.prologuez.simpleaccounting.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import cn.prologuez.simpleaccounting.data.local.dao.CategoryDao
import cn.prologuez.simpleaccounting.data.local.dao.EntryDao
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity

@Database(
    entities = [EntryEntity::class, CategoryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class SimpleAccountingDatabase : RoomDatabase() {

    abstract fun entryDao(): EntryDao

    abstract fun categoryDao(): CategoryDao

    companion object {
        private const val DATABASE_NAME = "simple-accounting.db"

        fun build(context: Context): SimpleAccountingDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SimpleAccountingDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
