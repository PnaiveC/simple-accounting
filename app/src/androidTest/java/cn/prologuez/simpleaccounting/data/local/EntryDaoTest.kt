package cn.prologuez.simpleaccounting.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.dao.EntryDao
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.firstEpochDay
import cn.prologuez.simpleaccounting.domain.lastEpochDay
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EntryDaoTest {

    private lateinit var database: SimpleAccountingDatabase
    private lateinit var entryDao: EntryDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        entryDao = database.entryDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `按月查询只返回所选月份的账目并按日期倒序`() = runBlocking {
        val september = YearMonth.of(2026, 9)
        entryDao.insert(sample(occurredOn = LocalDate.of(2026, 9, 1), createdAt = 100L))
        entryDao.insert(sample(occurredOn = LocalDate.of(2026, 9, 15), createdAt = 200L))
        entryDao.insert(sample(occurredOn = LocalDate.of(2026, 8, 31), createdAt = 300L))

        val result = entryDao.getBetween(september.firstEpochDay(), september.lastEpochDay())

        assertEquals(2, result.size)
        assertEquals(LocalDate.of(2026, 9, 15).toEpochDay(), result.first().occurredOn)
        assertEquals(LocalDate.of(2026, 9, 1).toEpochDay(), result.last().occurredOn)
    }

    @Test
    fun `同一天的账目后录入的排在上面`() = runBlocking {
        val september = YearMonth.of(2026, 9)
        val day = LocalDate.of(2026, 9, 10)
        entryDao.insert(sample(occurredOn = day, createdAt = 100L))
        entryDao.insert(sample(occurredOn = day, createdAt = 200L))

        val result = entryDao.getBetween(september.firstEpochDay(), september.lastEpochDay())

        assertEquals(listOf(200L, 100L), result.map { it.createdAt })
    }

    @Test
    fun `新增的账目会推送给订阅者`() = runBlocking {
        val september = YearMonth.of(2026, 9)
        val flow = entryDao.observeBetween(september.firstEpochDay(), september.lastEpochDay())

        assertEquals(0, flow.first().size)
        entryDao.insert(sample(occurredOn = LocalDate.of(2026, 9, 2), createdAt = 1L))
        assertEquals(1, flow.first().size)
    }

    @Test
    fun `可以更新与删除账目`() = runBlocking {
        val id = entryDao.insert(
            sample(occurredOn = LocalDate.of(2026, 9, 5), createdAt = 1L, amountCents = 100L),
        )
        val stored = requireNotNull(entryDao.getById(id))

        entryDao.update(stored.copy(amountCents = 999L, updatedAt = 2L))
        assertEquals(999L, requireNotNull(entryDao.getById(id)).amountCents)

        entryDao.deleteById(id)
        assertNull(entryDao.getById(id))
        assertEquals(0, entryDao.count())
    }

    private fun sample(
        occurredOn: LocalDate,
        createdAt: Long,
        amountCents: Long = 500L,
    ) = EntryEntity(
        amountCents = amountCents,
        type = EntryType.EXPENSE.code,
        categoryId = 1L,
        note = "",
        occurredOn = occurredOn.toEpochDay(),
        createdAt = createdAt,
        updatedAt = createdAt,
    )
}
