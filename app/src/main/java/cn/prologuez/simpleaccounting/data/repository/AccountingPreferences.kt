package cn.prologuez.simpleaccounting.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * 应用内共享的 DataStore。
 *
 * 主题选择（T7）与「记住上次分类」（T4）写同一个偏好文件；同一个文件只能有一个
 * DataStore 实例，所以这里用顶层属性共享给多个 Store 实现。
 */
internal val Context.accountingPreferences: DataStore<Preferences> by preferencesDataStore(
    name = "simple-accounting-preferences",
)
