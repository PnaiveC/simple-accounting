package cn.prologuez.simpleaccounting.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.local.dao.CategoryDao
import cn.prologuez.simpleaccounting.domain.EntryType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryRepositoryTest {

    private lateinit var database: SimpleAccountingDatabase
    private lateinit var categoryDao: CategoryDao
    private lateinit var repository: CategoryRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        categoryDao = database.categoryDao()
        repository = CategoryRepository(categoryDao)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `首次初始化写入默认分类且顺序固定`() = runBlocking {
        repository.ensureSeeded()

        val expenseCategories = repository.categoriesOf(EntryType.EXPENSE).map { it.name }
        val incomeCategories = repository.categoriesOf(EntryType.INCOME).map { it.name }

        assertEquals(listOf("吃饭", "娱乐", "交通", "生活", "其它"), expenseCategories)
        assertEquals(listOf("其它"), incomeCategories)
    }

    @Test
    fun `重复初始化不会重复写入`() = runBlocking {
        repository.ensureSeeded()
        repository.ensureSeeded()

        assertEquals(6, categoryDao.count())
    }

    @Test
    fun `默认分类为其它`() = runBlocking {
        repository.ensureSeeded()

        assertEquals("其它", repository.defaultCategoryOf(EntryType.EXPENSE)?.name)
        assertEquals("其它", repository.defaultCategoryOf(EntryType.INCOME)?.name)
    }
}
