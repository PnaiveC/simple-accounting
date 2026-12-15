package cn.prologuez.simpleaccounting.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cn.prologuez.simpleaccounting.data.repository.BudgetRepository
import cn.prologuez.simpleaccounting.data.repository.CategoryCatalog
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.toRecords
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 首页状态：当前月份的列表与收支合计都直接来自数据库，
 * 数据一变（T4/T5 的新增、修改、删除）Flow 会自动推送，界面不需要手动刷新。
 */
class HomeViewModel(
    private val entryRepository: EntryRepository,
    private val categoryCatalog: CategoryCatalog,
    private val budgetRepository: BudgetRepository,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    private data class MonthSelection(val month: YearMonth, val date: LocalDate)

    private val selection = MutableStateFlow(today().let { MonthSelection(YearMonth.from(it), it) })
    private val writes = Mutex()
    private val writeFailures = Channel<String>(Channel.BUFFERED)
    val writeErrors = writeFailures.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = selection
        .flatMapLatest { (month, date) ->
            val previousMonth = month.minusMonths(1)
            combine(
                entryRepository.observeMonth(month),
                categoryCatalog.observeAllIncludingArchived(),
                combine(budgetRepository.observeAmount(month), budgetRepository.observeLimits(month), ::Pair),
                budgetRepository.observeAmount(previousMonth),
                entryRepository.observeMonth(previousMonth),
            ) { entries, categories, budget, previousBudgetCents, previousEntries ->
                buildMonthOverview(
                    month = month,
                    today = date,
                    entries = entries.toRecords(),
                    previousMonthEntries = previousEntries.toRecords(),
                    categoryNames = categories.associate { it.id to it.name },
                    budgetCents = budget.first,
                    categories = categories,
                    limits = budget.second,
                    previousBudgetCents = previousBudgetCents,
                )
            }
                // 切换月份时先把标题改成新月，数据到了再填列表，避免标题滞后
                .onStart { emit(HomeUiState.loading(month, date)) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = selection.value.let { HomeUiState.loading(it.month, it.date) },
        )

    /** 长按多选后的批量删除；左滑单条删除也走这里。 */
    fun deleteEntries(entryIds: List<Long>) {
        if (entryIds.isEmpty()) return
        write("删除账目失败，请重试") { entryRepository.delete(entryIds) }
    }

    /** 切换月份（T6）。列表与合计由上面的 Flow 自动跟着变。 */
    fun showMonth(month: YearMonth) {
        selection.value = MonthSelection(month, today())
    }

    fun refreshDate() {
        val selected = selection.value
        val date = today()
        if (selected.date == date) return
        val month = if (selected.month == YearMonth.from(selected.date)) {
            YearMonth.from(date)
        } else {
            selected.month
        }
        selection.value = MonthSelection(month, date)
    }

    /**
     * 设置当前查看月份的预算（B4）。金额单位「分」，必须为正；
     * 想取消设置走 [clearBudget]，界面上的「0」不写库。
     */
    fun setBudget(amountCents: Long) {
        if (amountCents <= 0L) return
        val month = selection.value.month
        write("保存预算失败，请重试") { budgetRepository.set(month, amountCents) }
    }

    /** 清除当前查看月份的预算，回到「未设置」。 */
    fun clearBudget() {
        val month = selection.value.month
        write("清除预算失败，请重试") { budgetRepository.clear(month) }
    }

    /** 「沿用上月预算」：把上月金额原样复制到当前月份；上月没设过就不动。 */
    fun usePreviousMonthBudget() {
        val month = selection.value.month
        write("沿用上月预算失败，请重试") {
            val previous = budgetRepository.amount(month.minusMonths(1))
            if (previous > 0L) budgetRepository.set(month, previous)
        }
    }

    fun updateCategoryLimit(id: Long, cents: Long?) {
        val month = selection.value.month
        write("更新分类预算失败，请重试") {
            if (cents == null) budgetRepository.clearLimit(month, id)
            else budgetRepository.setLimit(month, id, cents)
        }
    }

    private fun write(failureMessage: String, operation: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                writes.withLock { operation() }
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                writeFailures.send(if (error.message == "请先删除关联回款") "请先删除关联回款，本次未删除任何账目" else error.message?.takeIf { it.startsWith("请在专项") || it.startsWith("已结算") } ?: failureMessage)
            } catch (_: Exception) {
                writeFailures.send(failureMessage)
            }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(
            entryRepository: EntryRepository,
            categoryCatalog: CategoryCatalog,
            budgetRepository: BudgetRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(entryRepository, categoryCatalog, budgetRepository) }
        }
    }
}
