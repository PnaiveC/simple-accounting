package cn.prologuez.simpleaccounting.ui

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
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
        categoryRepository.ensureSeeded()
        viewModel = HomeViewModel(
            entryRepository = entryRepository,
            categoryRepository = categoryRepository,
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
