package cn.prologuez.simpleaccounting.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.dao.BudgetDao
import cn.prologuez.simpleaccounting.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** B1：`budgets` 表的增删改查。 */
@RunWith(AndroidJUnit4::class)
class BudgetDaoTest {

    private lateinit var database: SimpleAccountingDatabase
    private lateinit var budgetDao: BudgetDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        budgetDao = database.budgetDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `没有记录时查询为null`() = runBlocking {
        assertNull(budgetDao.get("2026-09"))
        assertNull(budgetDao.observe("2026-09").first())
    }

    @Test
    fun `写入后能读到，重复写入同月覆盖旧值`() = runBlocking {
        budgetDao.upsert(BudgetEntity(yearMonth = "2026-09", amountCents = 300_000L))
        assertEquals(300_000L, budgetDao.get("2026-09")?.amountCents)

        budgetDao.upsert(BudgetEntity(yearMonth = "2026-09", amountCents = 250_000L))

        assertEquals(250_000L, budgetDao.get("2026-09")?.amountCents)
        assertEquals(1, budgetDao.count())
    }

    @Test
    fun `各月预算互相独立`() = runBlocking {
        budgetDao.upsert(BudgetEntity(yearMonth = "2026-08", amountCents = 100_000L))
        budgetDao.upsert(BudgetEntity(yearMonth = "2026-09", amountCents = 300_000L))

        assertEquals(100_000L, budgetDao.get("2026-08")?.amountCents)
        assertEquals(300_000L, budgetDao.get("2026-09")?.amountCents)
        assertEquals(2, budgetDao.count())
    }

    @Test
    fun `删除后回到未设置`() = runBlocking {
        budgetDao.upsert(BudgetEntity(yearMonth = "2026-09", amountCents = 300_000L))

        budgetDao.delete("2026-09")

        assertNull(budgetDao.get("2026-09"))
        assertEquals(0, budgetDao.count())
    }

    @Test
    fun `Flow在预算改动后推送新值`() = runBlocking {
        assertNull(budgetDao.observe("2026-09").first())

        budgetDao.upsert(BudgetEntity(yearMonth = "2026-09", amountCents = 300_000L))

        assertEquals(300_000L, budgetDao.observe("2026-09").first()?.amountCents)
    }
}
