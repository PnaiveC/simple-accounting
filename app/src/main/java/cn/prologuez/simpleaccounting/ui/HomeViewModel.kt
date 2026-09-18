package cn.prologuez.simpleaccounting.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cn.prologuez.simpleaccounting.data.repository.BudgetRepository
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.toMonthTotals
import cn.prologuez.simpleaccounting.data.toRecords
import cn.prologuez.simpleaccounting.domain.buildSpendingInsight
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 首页状态：当前月份的列表与收支合计都直接来自数据库，
 * 数据一变（T4/T5 的新增、修改、删除）Flow 会自动推送，界面不需要手动刷新。
 */
class HomeViewModel(
    private val entryRepository: EntryRepository,
    private val categoryRepository: CategoryRepository,
    private val budgetRepository: BudgetRepository,
    today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    /** 当前查看的月份，由界面顶部的月份选择器切换。 */
    private val currentMonth = MutableStateFlow(YearMonth.from(today()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = currentMonth
        .flatMapLatest { month ->
            val previousMonth = month.minusMonths(1)
            combine(
                entryRepository.observeMonth(month),
                categoryRepository.observeAllIncludingArchived(),
                budgetRepository.observeAmount(month),
                budgetRepository.observeAmount(previousMonth),
                entryRepository.observeMonth(previousMonth),
            ) { entries, categories, budgetCents, previousBudgetCents, previousEntries ->
                buildHomeUiState(
                    month = month,
                    entries = entries.toRecords(),
                    categoryNames = categories.associate { it.id to it.name },
                    budgetCents = budgetCents,
                    previousBudgetCents = previousBudgetCents,
                    // 上月一条账目都没有时不编造百分比，交给界面显示「上月无数据」
                    insight = buildSpendingInsight(
                        month = month,
                        today = today(),
                        monthExpenseCents = entries.toMonthTotals().expenseCents,
                        previousMonthExpenseCents = previousEntries
                            .takeIf { it.isNotEmpty() }
                            ?.toMonthTotals()
                            ?.expenseCents,
                    ),
                )
            }
                // 切换月份时先把标题改成新月，数据到了再填列表，避免标题滞后
                .onStart { emit(HomeUiState.loading(month)) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = HomeUiState.loading(YearMonth.from(today())),
        )

    init {
        // 首次启动写入默认分类；已有分类时不做任何事，可重复调用
        viewModelScope.launch { categoryRepository.ensureSeeded() }
    }

    /** 长按多选后的批量删除；左滑单条删除也走这里。 */
    fun deleteEntries(entryIds: List<Long>) {
        if (entryIds.isEmpty()) return
        viewModelScope.launch { entryRepository.delete(entryIds) }
    }

    /** 切换月份（T6）。列表与合计由上面的 Flow 自动跟着变。 */
    fun showMonth(month: YearMonth) {
        currentMonth.value = month
    }

    /**
     * 设置当前查看月份的预算（B4）。金额单位「分」，必须为正；
     * 想取消设置走 [clearBudget]，界面上的「0」不写库。
     */
    fun setBudget(amountCents: Long) {
        if (amountCents <= 0L) return
        val month = currentMonth.value
        viewModelScope.launch { budgetRepository.set(month, amountCents) }
    }

    /** 清除当前查看月份的预算，回到「未设置」。 */
    fun clearBudget() {
        val month = currentMonth.value
        viewModelScope.launch { budgetRepository.clear(month) }
    }

    /** 「沿用上月预算」：把上月金额原样复制到当前月份；上月没设过就不动。 */
    fun usePreviousMonthBudget() {
        val month = currentMonth.value
        viewModelScope.launch {
            val previous = budgetRepository.amount(month.minusMonths(1))
            if (previous > 0L) budgetRepository.set(month, previous)
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(
            entryRepository: EntryRepository,
            categoryRepository: CategoryRepository,
            budgetRepository: BudgetRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(entryRepository, categoryRepository, budgetRepository) }
        }
    }
}
