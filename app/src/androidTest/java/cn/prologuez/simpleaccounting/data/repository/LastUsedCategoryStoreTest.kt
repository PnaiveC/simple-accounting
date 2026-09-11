package cn.prologuez.simpleaccounting.data.repository

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.domain.EntryType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 「同一分类重复记账时记住上次选择」的落地：DataStore 按收支类型各记一份，重启后仍在。
 */
@RunWith(AndroidJUnit4::class)
class LastUsedCategoryStoreTest {

    @Test
    fun `收支类型各自记住上次用过的分类`() = runBlocking {
        val store = DataStoreLastUsedCategoryStore(ApplicationProvider.getApplicationContext())

        store.set(EntryType.EXPENSE, 42L)
        store.set(EntryType.INCOME, 7L)

        assertEquals(42L, store.get(EntryType.EXPENSE))
        assertEquals(7L, store.get(EntryType.INCOME))
    }

    @Test
    fun `新建实例仍能读到已写入的值`() = runBlocking {
        DataStoreLastUsedCategoryStore(ApplicationProvider.getApplicationContext())
            .set(EntryType.EXPENSE, 421L)

        val fresh = DataStoreLastUsedCategoryStore(ApplicationProvider.getApplicationContext())

        assertEquals(421L, fresh.get(EntryType.EXPENSE))
    }
}
