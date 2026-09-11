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
 * [entryId] 为 null 表示新增；否则是编辑已有账目（T5 的编辑与删除）。
 */
class EntryFormViewModel(
    private val entryRepository: EntryRepository,
    private val categoryRepository: CategoryRepository,
    private val lastUsedCategoryStore: LastUsedCategoryStore,
    private val entryId: Long?,
    today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    private val _state = MutableStateFlow(
        EntryFormUiState(
            isEditing = entryId != null,
            isLoading = true,
            date = today(),
        ),
    )
    val state: StateFlow<EntryFormUiState> = _state.asStateFlow()

    private var allCategories: List<CategoryEntity> = emptyList()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        categoryRepository.ensureSeeded()
        allCategories = categoryRepository.observeAll().first()

        if (entryId == null) {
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

        val entry = entryRepository.getById(entryId)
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

    fun onSave() {
        val current = _state.value
        val amountCents = current.amountCents ?: return
        val categoryId = current.selectedCategoryId ?: return
        viewModelScope.launch {
            runCatching {
                if (entryId == null) {
                    entryRepository.add(
                        type = current.type,
                        amountCents = amountCents,
                        categoryId = categoryId,
                        occurredOn = current.date,
                        note = current.note.trim(),
                    )
                } else {
                    entryRepository.update(
                        entryId = entryId,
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

    /** 仅编辑模式可用；删除前由界面做二次确认。 */
    fun onDelete() {
        if (entryId == null) return
        viewModelScope.launch {
            runCatching { entryRepository.delete(entryId) }
                .onSuccess { _state.update { it.copy(isFinished = true) } }
                .onFailure { error ->
                    _state.update { it.copy(errorMessage = error.message ?: "删除失败") }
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
            entryId: Long?,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                EntryFormViewModel(
                    entryRepository = entryRepository,
                    categoryRepository = categoryRepository,
                    lastUsedCategoryStore = lastUsedCategoryStore,
                    entryId = entryId,
                )
            }
        }
    }
}
