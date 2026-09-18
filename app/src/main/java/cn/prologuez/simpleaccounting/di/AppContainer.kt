package cn.prologuez.simpleaccounting.di

import android.content.Context
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.export.CsvExporter
import cn.prologuez.simpleaccounting.data.repository.BudgetRepository
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.DataStoreLastUsedCategoryStore
import cn.prologuez.simpleaccounting.data.repository.DataStoreThemeModeStore
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.LastUsedCategoryStore
import cn.prologuez.simpleaccounting.data.repository.ThemeModeStore

/**
 * 手工依赖装配：v1 规模小，不引入 Hilt。
 */
class AppContainer(context: Context) {

    private val database: SimpleAccountingDatabase by lazy {
        SimpleAccountingDatabase.build(context)
    }

    val entryRepository: EntryRepository by lazy {
        EntryRepository(database.entryDao())
    }

    val categoryRepository: CategoryRepository by lazy {
        CategoryRepository(database.categoryDao())
    }

    val budgetRepository: BudgetRepository by lazy {
        BudgetRepository(database.budgetDao())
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
