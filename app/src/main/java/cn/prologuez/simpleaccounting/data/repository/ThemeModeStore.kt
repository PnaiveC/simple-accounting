package cn.prologuez.simpleaccounting.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import cn.prologuez.simpleaccounting.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 主题选择的持久化入口；复用与「上次分类」相同的偏好文件。 */
interface ThemeModeStore {

    val themeMode: Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)
}

class DataStoreThemeModeStore(context: Context) : ThemeModeStore {

    private val preferences = context.applicationContext.accountingPreferences

    override val themeMode: Flow<ThemeMode> =
        preferences.data.map { ThemeMode.fromStored(it[THEME_MODE_KEY]) }

    override suspend fun setThemeMode(mode: ThemeMode) {
        preferences.edit { it[THEME_MODE_KEY] = mode.name }
    }

    private companion object {
        val THEME_MODE_KEY = stringPreferencesKey("themeMode")
    }
}
