package cn.prologuez.simpleaccounting.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cn.prologuez.simpleaccounting.domain.EntryType
import kotlinx.coroutines.flow.first

/**
 * 记住「上次用过的分类」，收支类型各记一份。
 *
 * 对应 plan.md 的验收标准：「同一分类重复记账时记住上次选择」。
 */
interface LastUsedCategoryStore {

    suspend fun get(type: EntryType): Long?

    suspend fun set(type: EntryType, categoryId: Long)
}

private val Context.accountingPreferences: DataStore<Preferences> by preferencesDataStore(
    name = "simple-accounting-preferences",
)

/** DataStore 实现；T7 的主题选择会复用同一个 DataStore。 */
class DataStoreLastUsedCategoryStore(context: Context) : LastUsedCategoryStore {

    private val preferences = context.applicationContext.accountingPreferences

    override suspend fun get(type: EntryType): Long? = preferences.data.first()[keyOf(type)]

    override suspend fun set(type: EntryType, categoryId: Long) {
        preferences.edit { it[keyOf(type)] = categoryId }
    }

    private fun keyOf(type: EntryType) = longPreferencesKey("lastUsedCategoryId.${type.code}")
}
