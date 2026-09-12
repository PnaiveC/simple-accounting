package cn.prologuez.simpleaccounting.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.LastUsedCategoryStore
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 「记一笔 / 编辑」表单。
 *
 * 每次打开表单都调用 [open] 重置状态：ViewModel 会跟着 Activity 存活，
 * 如果不在打开时重置，上一次的金额、输入和「已完成」标记会被下一次打开继承
 * （表现为保存后再点「＋」表单一闪而过）。
 */
class EntryFormViewModel(
    private val entryRepository: EntryRepository,
    private val categoryRepository: CategoryRepository,
    private val lastUsedCategoryStore: LastUsedCategoryStore,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    private val _state = MutableStateFlow(EntryFormUiState())
    val state: StateFlow<EntryFormUiState> = _state.asStateFlow()

    private var allCategories: List<CategoryEntity> = emptyList()
    private var entryId: Long? = null

    /**
     * 打开表单。
     *
     * @param targetEntryId null 表示新增，否则编辑对应账目
     * @param defaultDate 新增时的默认日期；查看历史月份时由首页传入该月日期，
     *        编辑已有账目时忽略（以账目本身的日期为准）
     */
    fun open(targetEntryId: Long?, defaultDate: LocalDate = today()) {
        entryId = targetEntryId
        val now = today()
        _state.value = EntryFormUiState(
            isEditing = targetEntryId != null,
            isLoading = true,
            date = if (targetEntryId == null) defaultDate else now,
            today = now,
        )
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        categoryRepository.ensureSeeded()
        allCategories = categoryRepository.observeAll().first()

        val currentEntryId = entryId
        if (currentEntryId == null) {
            val type = EntryType.EXPENSE
            _state.update {
                it.copy(
                    isLoading = false,
                    type = type,
                    categories = categoriesOf(type),
                    selectedCategoryId = defaultCategoryId(type),
                )
            }
            return
        }

        val entry = entryRepository.getById(currentEntryId)
        if (entry == null) {
            _state.update { it.copy(isLoading = false, errorMessage = "账目不存在，可能已被删除") }
            return
        }
        val type = EntryType.fromCode(entry.type)
        _state.update {
            it.copy(
                isLoading = false,
                type = type,
                amountInput = Money.formatCentsForInput(entry.amountCents),
                note = entry.note,
                date = LocalDate.ofEpochDay(entry.occurredOn),
                categories = categoriesOf(type),
                selectedCategoryId = entry.categoryId,
            )
        }
    }

    fun onTypeChange(type: EntryType) {
        if (type == _state.value.type) return
        viewModelScope.launch {
            _state.update { it.copy(type = type, categories = categoriesOf(type)) }
            _state.update { it.copy(selectedCategoryId = defaultCategoryId(type)) }
        }
    }

    fun onKey(key: KeypadKey) {
        _state.update { it.copy(amountInput = AmountInput.applyKey(it.amountInput, key)) }
    }

    fun onCategorySelect(categoryId: Long) {
        _state.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun onNoteChange(note: String) {
        _state.update { it.copy(note = note) }
    }

    fun onDateChange(date: LocalDate) {
        _state.update { it.copy(date = date) }
    }

    /** 「今天」快捷切换。 */
    fun onToday() {
        _state.update { it.copy(date = it.today) }
    }

    fun onSave() {
        val current = _state.value
        val amountCents = current.amountCents ?: return
        val categoryId = current.selectedCategoryId ?: return
        val savedEntryId = entryId
        viewModelScope.launch {
            runCatching {
                if (savedEntryId == null) {
                    entryRepository.add(
                        type = current.type,
                        amountCents = amountCents,
                        categoryId = categoryId,
                        occurredOn = current.date,
                        note = current.note.trim(),
                    )
                } else {
                    entryRepository.update(
                        entryId = savedEntryId,
                        type = current.type,
                        amountCents = amountCents,
                        categoryId = categoryId,
                        occurredOn = current.date,
                        note = current.note.trim(),
                    )
                }
            }.onSuccess {
                // 记住这次的分类，下次记同一类型时默认选中（plan.md 的验收标准）
                lastUsedCategoryStore.set(current.type, categoryId)
                _state.update { it.copy(isFinished = true) }
            }.onFailure { error ->
                _state.update { it.copy(errorMessage = error.message ?: "保存失败") }
            }
        }
    }

    private fun categoriesOf(type: EntryType): List<CategoryOption> =
        allCategories.filter { it.type == type.code }.map { CategoryOption(id = it.id, name = it.name) }

    /** 默认分类：优先「上次用过的」，没有再用兜底的「其它」。 */
    private suspend fun defaultCategoryId(type: EntryType): Long? {
        val lastUsed = lastUsedCategoryStore.get(type)
        if (lastUsed != null && allCategories.any { it.id == lastUsed && it.type == type.code }) {
            return lastUsed
        }
        return categoryRepository.defaultCategoryOf(type)?.id
    }

    companion object {
        fun factory(
            entryRepository: EntryRepository,
            categoryRepository: CategoryRepository,
            lastUsedCategoryStore: LastUsedCategoryStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                EntryFormViewModel(
                    entryRepository = entryRepository,
                    categoryRepository = categoryRepository,
                    lastUsedCategoryStore = lastUsedCategoryStore,
                )
            }
        }
    }
}
