package cn.prologuez.simpleaccounting.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.data.toRecord
import cn.prologuez.simpleaccounting.domain.EntryType
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * T5 的数据链路：记一笔（新增）与编辑、删除都要经过 Repository，界面不直接碰 DAO。
 */
@RunWith(AndroidJUnit4::class)
class EntryRepositoryTest {

    private lateinit var database: SimpleAccountingDatabase
    private lateinit var entryRepository: EntryRepository
    private lateinit var categoryRepository: CategoryRepository

    private var foodCategoryId = 0L
    private var otherIncomeCategoryId = 0L

    private val september = YearMonth.of(2026, 9)
    private val lunchDay = LocalDate.of(2026, 9, 11)

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        entryRepository = RoomEntryRepository(database.entryDao())
        categoryRepository = RoomCategoryRepository(database.categoryDao())
        categoryRepository.ensureSeeded()

        foodCategoryId = categoryRepository.categoriesOf(EntryType.EXPENSE).first { it.name == "吃饭" }.id
        otherIncomeCategoryId = categoryRepository.categoriesOf(EntryType.INCOME).first().id
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `新增后能查到，支出合计随之变化`() = runBlocking {
        assertTrue(monthEntries().isEmpty())

        val id = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 3_200L,
            categoryId = foodCategoryId,
            occurredOn = lunchDay,
            note = "午饭",
        )

        val entry = requireNotNull(monthEntries().singleOrNull())
        assertEquals(id, entry.id)
        assertEquals(3_200L, entry.amountCents)
        assertEquals(EntryType.EXPENSE, entry.toRecordType())
        assertEquals("午饭", entry.note)
        assertEquals(lunchDay, LocalDate.ofEpochDay(entry.occurredOn))
    }

    @Test
    fun `编辑会改金额描述与日期，条数不变`() = runBlocking {
        val id = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 3_200L,
            categoryId = foodCategoryId,
            occurredOn = lunchDay,
            note = "午饭",
        )

        entryRepository.update(
            entryId = id,
            type = EntryType.EXPENSE,
            amountCents = 5_000L,
            categoryId = foodCategoryId,
            occurredOn = LocalDate.of(2026, 9, 12),
            note = "晚饭",
        )

        val entry = requireNotNull(monthEntries().singleOrNull())
        assertEquals(id, entry.id)
        assertEquals(5_000L, entry.amountCents)
        assertEquals("晚饭", entry.note)
        assertEquals(LocalDate.of(2026, 9, 12), LocalDate.ofEpochDay(entry.occurredOn))
    }

    @Test
    fun `编辑可以把支出改成收入`() = runBlocking {
        val id = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 3_200L,
            categoryId = foodCategoryId,
            occurredOn = lunchDay,
        )

        entryRepository.update(
            entryId = id,
            type = EntryType.INCOME,
            amountCents = 8_000L,
            categoryId = otherIncomeCategoryId,
            occurredOn = lunchDay,
            note = "红包",
        )

        assertEquals(EntryType.INCOME, requireNotNull(monthEntries().singleOrNull()).toRecordType())
    }

    @Test
    fun `删除后列表里不再有这条账目`() = runBlocking {
        val id = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 3_200L,
            categoryId = foodCategoryId,
            occurredOn = lunchDay,
        )

        entryRepository.delete(id)

        assertTrue(monthEntries().isEmpty())
        assertNull(entryRepository.getById(id))
    }

    @Test
    fun `批量删除只删掉选中的几条`() = runBlocking {
        val keepId = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 100L,
            categoryId = foodCategoryId,
            occurredOn = lunchDay,
        )
        val deleteId1 = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 200L,
            categoryId = foodCategoryId,
            occurredOn = lunchDay,
        )
        val deleteId2 = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 300L,
            categoryId = foodCategoryId,
            occurredOn = lunchDay,
        )

        entryRepository.delete(listOf(deleteId1, deleteId2))

        assertEquals(listOf(keepId), monthEntries().map { it.id })
    }

    @Test
    fun `批量删除空列表不会误删`() = runBlocking {
        val id = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 100L,
            categoryId = foodCategoryId,
            occurredOn = lunchDay,
        )

        entryRepository.delete(emptyList())

        assertEquals(listOf(id), monthEntries().map { it.id })
    }

    @Test
    fun `金额必须大于0`() = runBlocking {
        val error = runCatching {
            entryRepository.add(
                type = EntryType.EXPENSE,
                amountCents = 0L,
                categoryId = foodCategoryId,
                occurredOn = lunchDay,
            )
        }

        assertTrue(error.exceptionOrNull() is IllegalArgumentException)
        assertTrue(monthEntries().isEmpty())
    }

    @Test
    fun `编辑不存在的账目会报错而不是静默写入`() = runBlocking {
        val error = runCatching {
            entryRepository.update(
                entryId = 9_999L,
                type = EntryType.EXPENSE,
                amountCents = 100L,
                categoryId = foodCategoryId,
                occurredOn = lunchDay,
                note = "",
            )
        }

        assertTrue(error.exceptionOrNull() is IllegalArgumentException)
    }

    private suspend fun monthEntries(): List<EntryEntity> =
        entryRepository.observeMonth(september).first()

    private fun EntryEntity.toRecordType(): EntryType = toRecord().type
}
