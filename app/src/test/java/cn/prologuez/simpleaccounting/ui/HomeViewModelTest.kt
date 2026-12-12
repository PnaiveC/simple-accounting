package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.data.repository.CategoryCatalog
import cn.prologuez.simpleaccounting.data.repository.BudgetRepository
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.testing.InMemoryLastUsedCategoryStore
import cn.prologuez.simpleaccounting.testing.InMemoryLedger
import cn.prologuez.simpleaccounting.testing.MainDispatcherRule
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Rule

/**
 * 首页状态：月份切换后列表与合计跟着变、预算与觉察联动、不同月份不互相串。
 *
 * S1 之后跑在 JVM 上（用 [InMemoryLedger] 当第二个 adapter），不必起模拟器；
 * Room 那条真链路由 androidTest 的 `HomeMonthDataTest` / `*RepositoryTest` 守着。
 */
class HomeViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private var today = LocalDate.of(2026, 9, 11)
    private val september = YearMonth.of(2026, 9)
    private val august = YearMonth.of(2026, 8)

    private val ledger = InMemoryLedger()
    private val catalog = CategoryCatalog(ledger.categories, InMemoryLastUsedCategoryStore())

    private fun homeViewModel() = HomeViewModel(
        entryRepository = ledger.entries,
        categoryCatalog = catalog,
        budgetRepository = ledger.budgets,
        today = { today },
    )

    @Test
    fun `默认显示当月，合计只算当月`() = runBlocking {
        seed()
        addExpense(september, day = 3, cents = 3_200L)
        addExpense(august, day = 31, cents = 999L)

        val viewModel = homeViewModel()
        val collector = launch { viewModel.uiState.collect {} }
        val state = awaitState(viewModel) { !it.isLoading && it.rows.isNotEmpty() }
        collector.cancel()

        assertEquals(september, state.month)
        assertEquals(1, state.rows.size)
        assertEquals(LocalDate.of(2026, 9, 3), state.rows.first().date)
        assertEquals(3_200L, state.totals.expenseCents)
    }

    @Test
    fun `切换到上个月后列表与合计跟着变`() = runBlocking {
        seed()
        addExpense(september, day = 3, cents = 3_200L)
        addExpense(august, day = 31, cents = 999L)

        val viewModel = homeViewModel()
        val collector = launch { viewModel.uiState.collect {} }
        awaitState(viewModel) { !it.isLoading }

        viewModel.showMonth(august)
        val state = awaitState(viewModel) { it.month == august && !it.isLoading && it.rows.isNotEmpty() }
        collector.cancel()

        assertEquals(1, state.rows.size)
        assertEquals(LocalDate.of(2026, 8, 31), state.rows.first().date)
        assertEquals(999L, state.totals.expenseCents)
    }

    @Test
    fun `切换到的月份没有账目时是空态`() = runBlocking {
        seed()
        addExpense(september, day = 3, cents = 3_200L)

        val viewModel = homeViewModel()
        val collector = launch { viewModel.uiState.collect {} }
        awaitState(viewModel) { !it.isLoading && it.rows.isNotEmpty() }

        viewModel.showMonth(YearMonth.of(2026, 7))
        val state = awaitState(viewModel) { it.month == YearMonth.of(2026, 7) && !it.isLoading }
        collector.cancel()

        assertEquals(0, state.rows.size)
        assertEquals(0L, state.totals.expenseCents)
    }

    @Test
    fun `预算与觉察数据随月份一起联动`() = runBlocking {
        seed()
        addExpense(august, day = 11, cents = 10_000L)
        addExpense(september, day = 3, cents = 12_000L)
        ledger.budgets.set(september, 300_000L)
        ledger.budgets.set(august, 200_000L)

        val viewModel = homeViewModel()
        val collector = launch { viewModel.uiState.collect {} }
        val septemberState = awaitState(viewModel) { !it.isLoading && it.rows.isNotEmpty() }

        assertEquals(300_000L, septemberState.budgetCents)
        assertEquals(200_000L, septemberState.previousBudgetCents)
        val insight = requireNotNull(septemberState.insight) { "觉察数据不该为空" }
        assertEquals(10_000L, insight.previousPeriod.expenseCents)
        assertEquals(20L, insight.allExpenses.percentChange)
        assertEquals(11, insight.daysInScope)
        assertEquals(1_091L, insight.dailyAverageCents)

        viewModel.showMonth(august)
        val augustState = awaitState(viewModel) { it.month == august && !it.isLoading && it.rows.isNotEmpty() }
        collector.cancel()

        assertEquals(200_000L, augustState.budgetCents)
        // 8 月的上月（7 月）没有账目，也不该有预算
        assertEquals(0L, augustState.previousBudgetCents)
        assertEquals(0L, augustState.totals.incomeCents)
        val augustInsight = requireNotNull(augustState.insight)
        assertFalse(augustInsight.previousPeriod.hasEntries)
        assertEquals(31, augustInsight.daysInScope)
    }

    @Test
    fun `跨天推进同期截止日，跨月跟随当前月`() = runBlocking {
        seed()
        addExpense(august, day = 12, cents = 3_200L)
        addExpense(september, day = 1, cents = 100L)
        val viewModel = homeViewModel()
        val collector = launch { viewModel.uiState.collect {} }
        val first = awaitState(viewModel) { it.insight != null }
        assertEquals(0L, first.insight?.previousPeriod?.expenseCents)

        today = today.plusDays(1)
        viewModel.refreshDate()
        val nextDay = awaitState(viewModel) { it.insight?.daysInScope == 12 }
        assertEquals(3_200L, nextDay.insight?.previousPeriod?.expenseCents)

        today = LocalDate.of(2026, 10, 1)
        viewModel.refreshDate()
        val nextMonth = awaitState(viewModel) { it.month.monthValue == 10 && !it.isLoading }
        assertEquals(100L, nextMonth.insight?.previousPeriod?.expenseCents)
        collector.cancel()
    }

    @Test
    fun `设置与清除预算立刻反映到界面状态`() = runBlocking {
        seed()

        val viewModel = homeViewModel()
        val collector = launch { viewModel.uiState.collect {} }
        awaitState(viewModel) { !it.isLoading }

        viewModel.setBudget(300_000L)
        val withBudget = awaitState(viewModel) { it.budgetCents == 300_000L }
        assertTrue(withBudget.hasBudget)

        viewModel.clearBudget()
        val cleared = awaitState(viewModel) { it.budgetCents == 0L }
        collector.cancel()

        assertFalse(cleared.hasBudget)
    }

    @Test
    fun `沿用上月预算把上月金额复制到本月`() = runBlocking {
        seed()
        ledger.budgets.set(august, 250_000L)

        val viewModel = homeViewModel()
        val collector = launch { viewModel.uiState.collect {} }
        awaitState(viewModel) { it.previousBudgetCents == 250_000L }

        viewModel.usePreviousMonthBudget()
        val state = awaitState(viewModel) { it.budgetCents == 250_000L }
        collector.cancel()

        assertEquals(250_000L, state.budgetCents)
    }

    @Test
    fun `上月没设过预算时沿用不生效`() = runBlocking {
        seed()

        val viewModel = homeViewModel()
        val collector = launch { viewModel.uiState.collect {} }
        awaitState(viewModel) { !it.isLoading }

        viewModel.usePreviousMonthBudget()
        delay(WAIT_STEP_MS * 4)
        val state = viewModel.uiState.value
        collector.cancel()

        assertEquals(0L, state.budgetCents)
        assertFalse(state.canUsePreviousBudget)
    }

    @Test
    fun `删账和预算写入失败时发出反馈且保留账本`() = runBlocking {
        seed()
        addExpense(september, day = 1, cents = 100L)
        ledger.budgets.set(september, 2_000L)
        val originalId = ledger.entries.getAll().single().id
        val viewModel = HomeViewModel(
            entryRepository = object : EntryRepository by ledger.entries {
                override suspend fun delete(entryIds: List<Long>) = error("disk")
            },
            categoryCatalog = catalog,
            budgetRepository = object : BudgetRepository by ledger.budgets {
                override suspend fun set(month: YearMonth, amountCents: Long) = error("disk")
                override suspend fun clear(month: YearMonth) = error("disk")
            },
            today = { today },
        )
        viewModel.deleteEntries(listOf(originalId))
        viewModel.setBudget(300L)
        viewModel.clearBudget()
        val messages = kotlinx.coroutines.withTimeout(3_000) { viewModel.writeErrors.take(3).toList() }
        assertEquals(setOf("删除账目失败，请重试", "保存预算失败，请重试", "清除预算失败，请重试"), messages.toSet())
        assertEquals(originalId, ledger.entries.getAll().single().id)
        assertEquals(2_000L, ledger.budgets.amount(september))
    }

    /**
     * 默认分类不再由界面 / ViewModel 播种：分类模块自己保证「库里有默认分类」。
     * 这里只读一次，顺带把这条不变量钉住。
     */
    private suspend fun seed() {
        assertTrue(catalog.optionsFor(EntryType.EXPENSE).isNotEmpty())
    }

    @Test fun categoryLimitFollowsOnlyItsMonthAndOccurredExpenses() = runBlocking {
        seed()
        val id = requireNotNull(catalog.defaultCategoryId(EntryType.EXPENSE))
        addExpense(september, 1, 2300)
        addExpense(september, 30, 9000)
        val vm = homeViewModel()
        val collector = launch { vm.uiState.collect {} }
        vm.setBudget(10000)
        vm.updateCategoryLimit(id, 2000)
        val state = awaitState(vm) { it.budgetCents == 10000L && it.categoryLimits.any { c -> c.limit == 2000L } }
        assertEquals(2300L, state.categoryLimits.first().spent)
        assertEquals(1, state.categoryLimits.first().expenses.size)
        assertEquals(405L, state.pace.dailyAvailable)
        vm.showMonth(august)
        assertTrue(awaitState(vm) { it.month == august && !it.isLoading }.categoryLimits.all { it.limit == 0L })
        vm.showMonth(september)
        awaitState(vm) { it.categoryLimits.any { c -> c.limit == 2000L } }
        vm.updateCategoryLimit(id, null)
        assertEquals(10000L, awaitState(vm) { it.categoryLimits.all { c -> c.limit == 0L } }.budgetCents)
        collector.cancel()
    }

    @Test fun archivedCategoryKeepsItsBudgetUntilCleared() = runBlocking {
        seed()
        val id = catalog.add(EntryType.EXPENSE, "早餐")
        ledger.entries.add(EntryType.EXPENSE, 800L, id, occurredOn = today)
        val vm = homeViewModel()
        val collector = launch { vm.uiState.collect {} }
        vm.updateCategoryLimit(id, 1000)
        awaitState(vm) { it.categoryLimits.any { c -> c.category.id == id && c.limit == 1000L } }
        catalog.archive(id)
        val state = awaitState(vm) { it.categoryLimits.any { c -> c.category.id == id && c.category.isArchived } }
        assertEquals(800L, state.categoryLimits.single { it.category.id == id }.spent)
        vm.updateCategoryLimit(id, null)
        val cleared = awaitState(vm) { it.categoryLimits.none { c -> c.category.id == id } }
        assertEquals(800L, cleared.totals.expenseCents)
        collector.cancel()
    }

    private suspend fun addExpense(month: YearMonth, day: Int, cents: Long) {
        // 分类模块自己保证「库里有默认分类」，测试不再手动播种
        val categoryId = requireNotNull(catalog.defaultCategoryId(EntryType.EXPENSE))
        ledger.entries.add(
            type = EntryType.EXPENSE,
            amountCents = cents,
            categoryId = categoryId,
            occurredOn = month.atDay(day),
        )
    }

    private suspend fun awaitState(
        viewModel: HomeViewModel,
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
