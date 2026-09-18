package cn.prologuez.simpleaccounting.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.toRecords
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
    today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    /** 当前查看的月份，由界面顶部的月份选择器切换。 */
    private val currentMonth = MutableStateFlow(YearMonth.from(today()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = currentMonth
        .flatMapLatest { month ->
            combine(
                entryRepository.observeMonth(month),
                categoryRepository.observeAllIncludingArchived(),
            ) { entries, categories ->
                buildHomeUiState(
                    month = month,
                    entries = entries.toRecords(),
                    categoryNames = categories.associate { it.id to it.name },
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

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(
            entryRepository: EntryRepository,
            categoryRepository: CategoryRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(entryRepository, categoryRepository) }
        }
    }
}
