package cn.prologuez.simpleaccounting.data.repository

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.domain.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemeModeStoreTest {

    @Test
    fun `主题三态都能写入并读回`() = runBlocking {
        val store = DataStoreThemeModeStore(ApplicationProvider.getApplicationContext())

        store.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, store.themeMode.first())

        store.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, store.themeMode.first())

        store.setThemeMode(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, store.themeMode.first())
    }

    @Test
    fun `新建实例仍能读到已保存的主题`() = runBlocking {
        DataStoreThemeModeStore(ApplicationProvider.getApplicationContext())
            .setThemeMode(ThemeMode.DARK)

        val fresh = DataStoreThemeModeStore(ApplicationProvider.getApplicationContext())

        assertEquals(ThemeMode.DARK, fresh.themeMode.first())
    }
}
