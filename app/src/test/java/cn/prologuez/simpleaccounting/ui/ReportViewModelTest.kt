package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.data.repository.CategoryCatalog
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.ReportDimension
import cn.prologuez.simpleaccounting.domain.ReportFilters
import cn.prologuez.simpleaccounting.testing.InMemoryLastUsedCategoryStore
import cn.prologuez.simpleaccounting.testing.InMemoryLedger
import cn.prologuez.simpleaccounting.testing.MainDispatcherRule
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReportViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val today = LocalDate.of(2026, 10, 30)
    private val ledger = InMemoryLedger()
    private val catalog = CategoryCatalog(ledger.categories, InMemoryLastUsedCategoryStore())

    @Test
    fun `报表读取账目标签并响应标签维度与金额筛选`() = runBlocking {
        val categoryId = requireNotNull(catalog.defaultCategoryId(EntryType.EXPENSE))
        val tripId = ledger.tags.add("出差")
        val mealId = ledger.tags.add("聚餐")
        val first = ledger.entries.add(
            type = EntryType.EXPENSE,
            amountCents = 10_000L,
            isOneTimeExpense = true,
            categoryId = categoryId,
            occurredOn = LocalDate.of(2026, 10, 30),
        )
        ledger.tags.replaceEntryTags(first, setOf(tripId, mealId))
        val second = ledger.entries.add(
            type = EntryType.EXPENSE,
            amountCents = 5_000L,
            categoryId = categoryId,
            occurredOn = LocalDate.of(2026, 10, 29),
        )
        ledger.tags.replaceEntryTags(second, setOf(tripId))

        ledger.entries.add(
            type = EntryType.EXPENSE, amountCents = 3000L, categoryId = categoryId,
            occurredOn = LocalDate.of(2026, 9, 18),
        )
        val viewModel = ReportViewModel(
            entryRepository = ledger.entries,
            categoryCatalog = catalog,
            tagRepository = ledger.tags,
            today = { today },
        )
        val emittedStates = mutableListOf<ReportUiState>()
        val collector = launch { viewModel.uiState.collect { emittedStates += it } }
        awaitState(viewModel) { !it.isLoading && it.aggregate.matchingEntryCount == 2 }

        val comparison = requireNotNull(viewModel.uiState.value.comparison)
        assertEquals(15000L, comparison.current.last())
        assertEquals(3000L, comparison.previous.last())
        assertEquals(categoryId to 12000L, comparison.changes.single())
        assertEquals(15000L, viewModel.uiState.value.aggregate.overview.expenseCents)
        emittedStates.clear()
        viewModel.setDimension(ReportDimension.TAG)
        val tagState = awaitState(viewModel) {
            it.dimension == ReportDimension.TAG && it.aggregate.shares.size == 2
        }
        assertFalse(tagState.isLoading)
        assertTrue("切换分类/标签不应重新进入加载态", emittedStates.none { it.isLoading })
        assertEquals(25_000L, tagState.aggregate.shares.sumOf { it.amountCents })

        viewModel.setFilters(ReportFilters(minimumAmountCents = 9_000L))
        val filtered = awaitState(viewModel) {
            it.filters.minimumAmountCents == 9_000L &&
                it.aggregate.matchingEntryCount == 1
        }
        assertEquals(10_000L, filtered.aggregate.overview.expenseCents)
        assertTrue(filtered.comparison == null)
        viewModel.setFilters(ReportFilters(type = EntryType.EXPENSE, nonRoutine = true))
        val special = awaitState(viewModel) { !it.isLoading && it.filters.nonRoutine == true }
        assertEquals(10000L, special.aggregate.overview.nonRoutineCents)
        assertEquals(1, special.aggregate.overview.count)
        assertEquals(10000L, special.aggregate.dailyRows.single().expenseCents)
        assertEquals(0L, requireNotNull(special.comparison).previous.last())
        viewModel.setFilters(ReportFilters(type = EntryType.EXPENSE, nonRoutine = false))
        val regular = awaitState(viewModel) { !it.isLoading && it.filters.nonRoutine == false }
        assertEquals(5000L, regular.aggregate.overview.largestCents)
        assertEquals(3000L, regular.guides.previous[17])
        assertEquals(5000L, regular.aggregate.shares.single().amountCents)
        val detail = requireNotNull(regular.comparison).categories.single()
        assertEquals(second, detail.current.entries.single().id)
        assertEquals(3000L, detail.previous.total)
        assertEquals(2000L, detail.averageEffect)
        collector.cancel()
    }

    private suspend fun awaitState(
        viewModel: ReportViewModel,
        predicate: (ReportUiState) -> Boolean,
    ): ReportUiState {
        repeat(WAIT_ATTEMPTS) {
            val state = viewModel.uiState.value
            if (predicate(state)) return state
            delay(WAIT_STEP_MS)
        }
        error("等待报表状态超时：${viewModel.uiState.value}")
    }

    private companion object {
        const val WAIT_ATTEMPTS = 100
        const val WAIT_STEP_MS = 50L
    }
}
