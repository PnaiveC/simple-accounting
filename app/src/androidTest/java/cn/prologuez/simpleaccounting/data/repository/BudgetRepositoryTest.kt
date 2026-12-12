package cn.prologuez.simpleaccounting.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** B1：仓库把「没有记录」与「0」统一成同一件事：未设置。 */
@RunWith(AndroidJUnit4::class)
class BudgetRepositoryTest {

    private lateinit var database: SimpleAccountingDatabase
    private lateinit var repository: BudgetRepository

    private val september = YearMonth.of(2026, 9)
    private val august = YearMonth.of(2026, 8)

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        repository = RoomBudgetRepository(database.budgetDao())
    }

    @Test fun categoryLimitsAreIndependentAndExpenseOnly() = runBlocking {
        database.ledgerBackupDao().insertCategories(listOf(
            cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity(1, "吃饭", 0),
            cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity(2, "工资", 1),
        ))
        repository.set(september, 1200)
        repository.setLimit(september, 1, 350)
        repository.setLimit(september, 1, 450)
        assertTrue(runCatching { repository.setLimit(september, 2, 500) }.isFailure)
        assertEquals(mapOf(1L to 450L), repository.observeLimits(september).first())
        assertTrue(repository.observeLimits(august).first().isEmpty())
        repository.clearLimit(september, 1)
        assertTrue(repository.observeLimits(september).first().isEmpty())
        assertEquals(1200L, repository.amount(september))
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `未设置时读到0`() = runBlocking {
        assertEquals(0L, repository.amount(september))
        assertEquals(0L, repository.observeAmount(september).first())
    }

    @Test
    fun `设置后能读到，且只影响本月`() = runBlocking {
        repository.set(september, 300_000L)

        assertEquals(300_000L, repository.amount(september))
        assertEquals(300_000L, repository.observeAmount(september).first())
        assertEquals(0L, repository.amount(august))
    }

    @Test
    fun `重复设置覆盖旧值，清除后回到未设置`() = runBlocking {
        repository.set(september, 300_000L)
        repository.set(september, 250_000L)
        assertEquals(250_000L, repository.amount(september))

        repository.clear(september)

        assertEquals(0L, repository.amount(september))
    }

    @Test
    fun `金额必须为正，0不能写库`() = runBlocking {
        val failure = runCatching { repository.set(september, 0L) }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertEquals(0L, repository.amount(september))
    }
}
