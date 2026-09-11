package cn.prologuez.simpleaccounting.di

import android.content.Context
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.DataStoreLastUsedCategoryStore
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.LastUsedCategoryStore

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

    val lastUsedCategoryStore: LastUsedCategoryStore by lazy {
        DataStoreLastUsedCategoryStore(context.applicationContext)
    }
}
