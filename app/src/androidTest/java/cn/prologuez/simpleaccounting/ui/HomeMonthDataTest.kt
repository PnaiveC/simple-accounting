package cn.prologuez.simpleaccounting.ui

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.RoomCategoryRepository
import cn.prologuez.simpleaccounting.data.repository.RoomEntryRepository
import cn.prologuez.simpleaccounting.data.toRecords
import cn.prologuez.simpleaccounting.domain.EntryType
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * T3 的验收面：列表与合计确实来自数据库，而不是界面里的假数据。
 */
@RunWith(AndroidJUnit4::class)
class HomeMonthDataTest {

    private lateinit var database: SimpleAccountingDatabase
    private lateinit var entryRepository: EntryRepository
    private lateinit var categoryRepository: CategoryRepository

    private val september = YearMonth.of(2026, 9)

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        entryRepository = RoomEntryRepository(database.entryDao())
        categoryRepository = RoomCategoryRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `空库时给出空态而不是假数据`() = runBlocking {
        categoryRepository.ensureSeeded()

        val state = currentState()

        assertTrue(state.isEmpty)
        assertEquals(0L, state.totals.incomeCents)
        assertEquals(0L, state.totals.expenseCents)
    }

    @Test
    fun `新增账目后列表与合计自动刷新`() = runBlocking {
        categoryRepository.ensureSeeded()
        val expenseCategoryId = categoryRepository.categoriesOf(EntryType.EXPENSE).first { it.name == "吃饭" }.id
        val incomeCategoryId = requireNotNull(categoryRepository.defaultCategoryOf(EntryType.INCOME)).id

        entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 3_200L,
            categoryId = expenseCategoryId,
            occurredOn = LocalDate.of(2026, 9, 11),
            note = "午饭",
        )
        entryRepository.add(
            type = EntryType.INCOME,
            amountCents = 800_000L,
            categoryId = incomeCategoryId,
            occurredOn = LocalDate.of(2026, 9, 1),
            note = "工资",
        )

        val state = currentState()

        val dao = database.entryDao()
        val first = september.atDay(1).toEpochDay()
        assertEquals(null, dao.latestDay(first - 1).first())
        assertEquals(first, dao.latestDay(first + 9).first())
        assertEquals(first + 10, dao.latestDay(first + 10).first())
        assertEquals(2, state.rows.size)
        assertEquals(800_000L, state.totals.incomeCents)
        assertEquals(3_200L, state.totals.expenseCents)
        // 日期倒序：9-11 在上面
        assertEquals("吃饭", state.rows.first().categoryName)
        assertEquals("−32.00", state.rows.first().signedAmountText())
        assertEquals("+8000.00", state.rows.last().signedAmountText())
    }

    @Test
    fun `其它月份的账目不会混进本月列表`() = runBlocking {
        categoryRepository.ensureSeeded()
        val categoryId = requireNotNull(categoryRepository.defaultCategoryOf(EntryType.EXPENSE)).id

        entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 500L,
            categoryId = categoryId,
            occurredOn = LocalDate.of(2026, 8, 31),
        )

        assertTrue(currentState().isEmpty)
    }

    @Test
    fun `分类删除后历史账目仍显示原分类名`() = runBlocking {
        categoryRepository.ensureSeeded()
        val food = categoryRepository.categoriesOf(EntryType.EXPENSE).first { it.name == "吃饭" }
        entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 3_200L,
            categoryId = food.id,
            occurredOn = LocalDate.of(2026, 9, 11),
        )

        categoryRepository.archive(food.id)

        assertEquals("吃饭", currentState().rows.single().categoryName)
    }

    /** 走一遍界面会用到的取数链路：数据库 Flow -> 领域记录 -> 界面状态。 */
    private suspend fun currentState(): HomeUiState = buildMonthOverview(
        month = september,
        today = SEPTEMBER_TODAY,
        entries = entryRepository.observeMonth(september).first().toRecords(),
        categoryNames = categoryRepository.observeAllIncludingArchived().first()
            .associate { it.id to it.name },
    )

    private companion object {
        val SEPTEMBER_TODAY = LocalDate.of(2026, 9, 11)
    }
}
