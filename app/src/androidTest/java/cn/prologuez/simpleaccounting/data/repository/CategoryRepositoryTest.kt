package cn.prologuez.simpleaccounting.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.local.dao.CategoryDao
import cn.prologuez.simpleaccounting.domain.EntryType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
        repository = RoomCategoryRepository(database)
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

    @Test
    fun `可以新增分类并排在末尾`() = runBlocking {
        repository.ensureSeeded()

        val id = repository.add(EntryType.EXPENSE, "咖啡")

        val categories = repository.categoriesOf(EntryType.EXPENSE)
        assertEquals("咖啡", categories.last().name)
        assertEquals(id, categories.last().id)
    }

    @Test
    fun `同名分类不能重复添加`() = runBlocking {
        repository.ensureSeeded()

        val error = runCatching { repository.add(EntryType.EXPENSE, "吃饭") }

        assertTrue(error.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun `删除分类采用归档并保留历史名称`() = runBlocking {
        repository.ensureSeeded()
        val id = repository.add(EntryType.EXPENSE, "咖啡")

        repository.archive(id)

        assertFalse(repository.categoriesOf(EntryType.EXPENSE).any { it.id == id })
        assertTrue(repository.getAll().first { it.id == id }.isArchived)
    }

    @Test
    fun `每种收支至少保留一个分类`() = runBlocking {
        repository.ensureSeeded()
        val incomeCategoryId = repository.categoriesOf(EntryType.INCOME).single().id

        val error = runCatching { repository.archive(incomeCategoryId) }

        assertTrue(error.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun `并发初始化与同名添加只写入一份`() = runBlocking {
        List(6) { async { RoomCategoryRepository(database).ensureSeeded() } }.awaitAll()
        assertEquals(6, categoryDao.count())
        val attempts = List(6) {
            async { runCatching { RoomCategoryRepository(database).add(EntryType.EXPENSE, "咖啡") } }
        }.awaitAll()
        assertEquals(1, attempts.count { it.isSuccess })
        assertEquals(1, repository.categoriesOf(EntryType.EXPENSE).count { it.name == "咖啡" })
    }

    @Test
    fun `并发归档最后两个分类仍保留一个`() = runBlocking {
        repository.ensureSeeded()
        val first = repository.categoriesOf(EntryType.INCOME).single().id
        val second = repository.add(EntryType.INCOME, "工资")
        val attempts = listOf(first, second).map { id ->
            async { runCatching { RoomCategoryRepository(database).archive(id) } }
        }.awaitAll()
        assertEquals(1, attempts.count { it.isSuccess })
        assertEquals(1, repository.categoriesOf(EntryType.INCOME).size)
    }
}
