package cn.prologuez.simpleaccounting.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cn.prologuez.simpleaccounting.data.repository.CategoryCatalog
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryDraft
import cn.prologuez.simpleaccounting.data.repository.EntryFormSaver
import cn.prologuez.simpleaccounting.data.repository.TagRepository
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.tagOptions
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 「记一笔 / 编辑」表单。
 *
 * 每次打开表单都调用 [open] 重置草稿（金额 / 描述 / 日期）：ViewModel 会跟着 Activity 存活。
 * 「保存完成了」不是 state 里的标记，而是 [finished] 上的一次性事件——消费一次就关闭表单，
 * 不会残留到下一次打开（S5）。
 */
class EntryFormViewModel(
    private val entryRepository: EntryRepository,
    private val categoryCatalog: CategoryCatalog,
    private val tagRepository: TagRepository,
    private val entryFormSaver: EntryFormSaver,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    private val _state = MutableStateFlow(EntryFormUiState())
    val state: StateFlow<EntryFormUiState> = _state.asStateFlow()

    /** 「保存完成了」一次性事件：界面收到就关表单，消费掉不再重复。 */
    private val _finished = Channel<Unit>(Channel.CONFLATED)
    val finished = _finished.receiveAsFlow()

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
        val currentEntryId = entryId
        if (currentEntryId == null) {
            val type = EntryType.EXPENSE
            val selectedTagIds = emptySet<Long>()
            _state.update {
                it.copy(
                    isLoading = false,
                    type = type,
                    categories = categoryCatalog.optionsFor(type),
                    selectedCategoryId = categoryCatalog.defaultCategoryId(type),
                    tags = tagOptions(tagRepository.getAllIncludingArchived(), selectedTagIds),
                    selectedTagIds = selectedTagIds,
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
        val selectedTagIds = tagRepository.tagIdsForEntry(entry.id)
        _state.update {
            it.copy(
                isLoading = false,
                type = type,
                amountInput = Money.formatCentsForInput(entry.amountCents),
                note = entry.note,
                isOneTimeExpense = type == EntryType.EXPENSE && entry.isOneTimeExpense,
                date = LocalDate.ofEpochDay(entry.occurredOn),
                categories = categoryCatalog.optionsFor(type, entry.categoryId),
                selectedCategoryId = entry.categoryId,
                tags = tagOptions(tagRepository.getAllIncludingArchived(), selectedTagIds),
                selectedTagIds = selectedTagIds,
                createdAtMillis = entry.createdAt,
                updatedAtMillis = entry.updatedAt,
            )
        }
    }

    fun onTypeChange(type: EntryType) {
        if (type == _state.value.type) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    type = type,
                    isOneTimeExpense = type == EntryType.EXPENSE && it.isOneTimeExpense,
                    categories = categoryCatalog.optionsFor(type),
                    selectedCategoryId = categoryCatalog.defaultCategoryId(type),
                    categoryError = null,
                )
            }
        }
    }

    fun onKey(key: KeypadKey) {
        _state.update { it.copy(amountInput = AmountInput.applyKey(it.amountInput, key)) }
    }

    fun onCategorySelect(categoryId: Long) {
        _state.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun onTagToggle(tagId: Long) {
        _state.update {
            val selected = if (tagId in it.selectedTagIds) {
                it.selectedTagIds - tagId
            } else {
                it.selectedTagIds + tagId
            }
            it.copy(selectedTagIds = selected)
        }
    }

    fun onAddTag(name: String) {
        viewModelScope.launch {
            runCatching { tagRepository.add(name) }
                .onSuccess { newTagId ->
                    _state.update {
                        val selected = it.selectedTagIds + newTagId
                        it.copy(
                            tags = tagOptions(tagRepository.getAllIncludingArchived(), selected),
                            selectedTagIds = selected,
                            tagError = null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(tagError = error.message ?: "添加标签失败") }
                }
        }
    }

    fun onArchiveTag(tagId: Long) {
        viewModelScope.launch {
            runCatching { tagRepository.archive(tagId) }
                .onSuccess {
                    _state.update {
                        val selected = it.selectedTagIds - tagId
                        it.copy(
                            tags = tagOptions(tagRepository.getAllIncludingArchived(), selected),
                            selectedTagIds = selected,
                            tagError = null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(tagError = error.message ?: "删除标签失败") }
                }
        }
    }

    fun onTagErrorClear() {
        _state.update { it.copy(tagError = null) }
    }

    fun onNoteChange(note: String) {
        _state.update { it.copy(note = note) }
    }

    fun onOneTimeExpenseChange(marked: Boolean) {
        _state.update { it.copy(isOneTimeExpense = it.type == EntryType.EXPENSE && marked) }
    }

    fun onDateChange(date: LocalDate) {
        _state.update { it.copy(date = date) }
    }

    /** 用户在分类管理里新增当前收支类型的分类。 */
    fun onAddCategory(name: String) {
        val type = _state.value.type
        viewModelScope.launch {
            runCatching { categoryCatalog.add(type, name) }
                .onSuccess { newCategoryId ->
                    val currentType = _state.value.type
                    _state.update {
                        it.copy(
                            categories = categoryCatalog.optionsFor(currentType, newCategoryId),
                            selectedCategoryId = if (currentType == type) {
                                newCategoryId
                            } else {
                                it.selectedCategoryId
                            },
                            categoryError = null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(categoryError = error.message ?: "添加分类失败") }
                }
        }
    }

    /** 删除分类采用归档，历史账目仍能保留原分类名。 */
    fun onDeleteCategory(categoryId: Long) {
        viewModelScope.launch {
            runCatching { categoryCatalog.archive(categoryId) }
                .onSuccess {
                    val currentType = _state.value.type
                    val selectedId = if (_state.value.selectedCategoryId == categoryId) {
                        categoryCatalog.defaultCategoryId(currentType)
                    } else {
                        _state.value.selectedCategoryId
                    }
                    _state.update {
                        it.copy(
                            categories = categoryCatalog.optionsFor(currentType, selectedId),
                            selectedCategoryId = selectedId,
                            categoryError = null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(categoryError = error.message ?: "删除分类失败") }
                }
        }
    }

    fun onCategoryErrorClear() {
        _state.update { it.copy(categoryError = null) }
    }

    /** 「今天」快捷切换。 */
    fun onToday() {
        _state.update { it.copy(date = it.today) }
    }

    fun onSave() {
        val current = _state.value
        if (!current.canSave) return
        val amountCents = current.amountCents ?: return
        val categoryId = current.selectedCategoryId ?: return
        val draft = EntryDraft(
            entryId = entryId,
            type = current.type,
            amountCents = amountCents,
            categoryId = categoryId,
            date = current.date,
            note = current.note.trim(),
            isOneTimeExpense = current.isOneTimeExpense,
            tagIds = current.selectedTagIds,
        )
        _state.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                entryFormSaver.save(draft)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(isSaving = false, errorMessage = "保存失败，请重试") }
                return@launch
            }
            // 分类偏好在账目提交后写入，偏好失败不会要求用户重存账目。
            try {
                categoryCatalog.rememberSelection(draft.type, draft.categoryId)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // 下次记账时继续使用可读的分类偏好。
            }
            _finished.trySend(Unit)
        }
    }

    companion object {
        fun factory(
            entryRepository: EntryRepository,
            categoryCatalog: CategoryCatalog,
            tagRepository: TagRepository,
            entryFormSaver: EntryFormSaver,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                EntryFormViewModel(
                    entryRepository = entryRepository,
                    categoryCatalog = categoryCatalog,
                    tagRepository = tagRepository,
                    entryFormSaver = entryFormSaver,
                )
            }
        }
    }
}
