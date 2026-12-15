package cn.prologuez.simpleaccounting.di

import android.content.Context
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.export.CsvExporter
import cn.prologuez.simpleaccounting.data.export.LedgerBackup
import cn.prologuez.simpleaccounting.data.repository.BudgetRepository
import cn.prologuez.simpleaccounting.data.repository.CategoryCatalog
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.DataStoreLastUsedCategoryStore
import cn.prologuez.simpleaccounting.data.repository.DataStoreThemeModeStore
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.LastUsedCategoryStore
import cn.prologuez.simpleaccounting.data.repository.RoomBudgetRepository
import cn.prologuez.simpleaccounting.data.repository.ThemeModeStore
import cn.prologuez.simpleaccounting.data.repository.RoomCategoryRepository
import cn.prologuez.simpleaccounting.data.repository.RoomEntryRepository
import cn.prologuez.simpleaccounting.data.repository.RoomEntryFormSaver
import cn.prologuez.simpleaccounting.data.repository.RoomTagRepository
import cn.prologuez.simpleaccounting.data.repository.TagRepository

/**
 * 手工依赖装配：v1 规模小，不引入 Hilt。
 */
class AppContainer(context: Context) {

    private val database: SimpleAccountingDatabase by lazy {
        SimpleAccountingDatabase.build(context)
    }

    val entryRepository: EntryRepository by lazy {
        RoomEntryRepository(database.entryDao())
    }

    val planDao by lazy { database.entryDao() }
    val entryFormSaver by lazy { RoomEntryFormSaver(database, entryRepository, tagRepository) }

    val returns by lazy { cn.prologuez.simpleaccounting.data.repository.Returns(database) }
    val ledgerBackup by lazy { LedgerBackup(database) }

    val categoryRepository: CategoryRepository by lazy {
        RoomCategoryRepository(database)
    }

    val budgetRepository: BudgetRepository by lazy {
        RoomBudgetRepository(database.budgetDao())
    }

    val tagRepository: TagRepository by lazy {
        RoomTagRepository(
            tagDao = database.tagDao(),
            entryTagDao = database.entryTagDao(),
        )
    }

    /** 分类模块：可选项、默认选中与种子都由它保证，界面不再直接读分类仓库。 */
    val categoryCatalog: CategoryCatalog by lazy {
        CategoryCatalog(categoryRepository, lastUsedCategoryStore)
    }

    val lastUsedCategoryStore: LastUsedCategoryStore by lazy {
        DataStoreLastUsedCategoryStore(context.applicationContext)
    }

    val themeModeStore: ThemeModeStore by lazy {
        DataStoreThemeModeStore(context.applicationContext)
    }

    val csvExporter: CsvExporter by lazy {
        CsvExporter(context.applicationContext)
    }
}
