package cn.prologuez.simpleaccounting.ui

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.repository.BudgetRepository
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.domain.EntryType
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * T6：月份切换后列表与合计跟着变，且不同月份的账目不互相串。
 */
@RunWith(AndroidJUnit4::class)
class HomeViewModelTest {

    private lateinit var database: SimpleAccountingDatabase
    private lateinit var entryRepository: EntryRepository
    private lateinit var categoryRepository: CategoryRepository
    private lateinit var budgetRepository: BudgetRepository
    private lateinit var viewModel: HomeViewModel

    private val today = LocalDate.of(2026, 9, 11)
    private val september = YearMonth.of(2026, 9)
    private val august = YearMonth.of(2026, 8)

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        entryRepository = EntryRepository(database.entryDao())
        categoryRepository = CategoryRepository(database.categoryDao())
        budgetRepository = BudgetRepository(database.budgetDao())
        categoryRepository.ensureSeeded()
        viewModel = HomeViewModel(
            entryRepository = entryRepository,
            categoryRepository = categoryRepository,
            budgetRepository = budgetRepository,
            today = { today },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `默认显示当月，合计只算当月`() = runBlocking {
        addExpense(september, day = 3, cents = 3_200L)
        addExpense(august, day = 31, cents = 999L)

        val collector = launch { viewModel.uiState.collect {} }
        val state = awaitState { !it.isLoading && it.rows.isNotEmpty() }
        collector.cancel()

        assertEquals(september, state.month)
        assertEquals(1, state.rows.size)
        assertEquals(LocalDate.of(2026, 9, 3), state.rows.first().date)
        assertEquals(3_200L, state.totals.expenseCents)
    }

    @Test
    fun `切换到上个月后列表与合计跟着变`() = runBlocking {
        addExpense(september, day = 3, cents = 3_200L)
        addExpense(august, day = 31, cents = 999L)

        val collector = launch { viewModel.uiState.collect {} }
        awaitState { !it.isLoading }

        viewModel.showMonth(august)
        val state = awaitState { it.month == august && !it.isLoading && it.rows.isNotEmpty() }
        collector.cancel()

        assertEquals(1, state.rows.size)
        assertEquals(LocalDate.of(2026, 8, 31), state.rows.first().date)
        assertEquals(999L, state.totals.expenseCents)
    }

    @Test
    fun `切换到的月份没有账目时是空态`() = runBlocking {
        addExpense(september, day = 3, cents = 3_200L)

        val collector = launch { viewModel.uiState.collect {} }
        awaitState { !it.isLoading && it.rows.isNotEmpty() }

        viewModel.showMonth(YearMonth.of(2026, 7))
        val state = awaitState { it.month == YearMonth.of(2026, 7) && !it.isLoading }
        collector.cancel()

        assertEquals(0, state.rows.size)
        assertEquals(0L, state.totals.expenseCents)
    }

    @Test
    fun `预算与觉察数据随月份一起联动`() = runBlocking {
        addExpense(august, day = 31, cents = 10_000L)
        addExpense(september, day = 3, cents = 12_000L)
        budgetRepository.set(september, 300_000L)
        budgetRepository.set(august, 200_000L)

        val collector = launch { viewModel.uiState.collect {} }
        val septemberState = awaitState { !it.isLoading && it.rows.isNotEmpty() }

        assertEquals(300_000L, septemberState.budgetCents)
        assertEquals(200_000L, septemberState.previousBudgetCents)
        val insight = requireNotNull(septemberState.insight) { "觉察数据不该为空" }
        assertEquals(10_000L, insight.previousMonthExpenseCents)
        assertEquals(20, insight.monthOverMonthPercent)
        assertEquals(11, insight.daysInScope)
        assertEquals(1_091L, insight.dailyAverageCents)

        viewModel.showMonth(august)
        val augustState = awaitState { it.month == august && !it.isLoading && it.rows.isNotEmpty() }
        collector.cancel()

        assertEquals(200_000L, augustState.budgetCents)
        // 8 月的上月（7 月）没有账目，也不该有预算
        assertEquals(0L, augustState.previousBudgetCents)
        assertEquals(0L, augustState.totals.incomeCents)
        val augustInsight = requireNotNull(augustState.insight)
        assertNull(augustInsight.previousMonthExpenseCents)
        assertEquals(31, augustInsight.daysInScope)
    }

    @Test
    fun `设置与清除预算立刻反映到界面状态`() = runBlocking {
        val collector = launch { viewModel.uiState.collect {} }
        awaitState { !it.isLoading }

        viewModel.setBudget(300_000L)
        val withBudget = awaitState { it.budgetCents == 300_000L }
        assertTrue(withBudget.hasBudget)

        viewModel.clearBudget()
        val cleared = awaitState { it.budgetCents == 0L }
        collector.cancel()

        assertFalse(cleared.hasBudget)
    }

    @Test
    fun `沿用上月预算把上月金额复制到本月`() = runBlocking {
        budgetRepository.set(august, 250_000L)

        val collector = launch { viewModel.uiState.collect {} }
        awaitState { it.previousBudgetCents == 250_000L }

        viewModel.usePreviousMonthBudget()
        val state = awaitState { it.budgetCents == 250_000L }
        collector.cancel()

        assertEquals(250_000L, state.budgetCents)
    }

    @Test
    fun `上月没设过预算时沿用不生效`() = runBlocking {
        val collector = launch { viewModel.uiState.collect {} }
        awaitState { !it.isLoading }

        viewModel.usePreviousMonthBudget()
        delay(WAIT_STEP_MS * 4)
        val state = viewModel.uiState.value
        collector.cancel()

        assertEquals(0L, state.budgetCents)
        assertFalse(state.canUsePreviousBudget)
    }

    private suspend fun addExpense(month: YearMonth, day: Int, cents: Long) {
        val categoryId = requireNotNull(categoryRepository.defaultCategoryOf(EntryType.EXPENSE)).id
        entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = cents,
            categoryId = categoryId,
            occurredOn = month.atDay(day),
        )
    }

    private suspend fun awaitState(
        predicate: (HomeUiState) -> Boolean,
    ): HomeUiState {
        repeat(WAIT_ATTEMPTS) {
            val state = viewModel.uiState.value
            if (predicate(state)) return state
            delay(WAIT_STEP_MS)
        }
        error("等待首页状态超时：${viewModel.uiState.value}")
    }

    private companion object {
        const val WAIT_ATTEMPTS = 100
        const val WAIT_STEP_MS = 50L
    }
}
