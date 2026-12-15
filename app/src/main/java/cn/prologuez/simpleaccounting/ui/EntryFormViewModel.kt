package cn.prologuez.simpleaccounting.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.viewModelFactory
import cn.prologuez.simpleaccounting.data.repository.CategoryCatalog
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryDraft
import cn.prologuez.simpleaccounting.data.repository.EntryFormSaver
import cn.prologuez.simpleaccounting.data.repository.TagRepository
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.tagOptions
import java.io.Serializable
import cn.prologuez.simpleaccounting.domain.Scene
import cn.prologuez.simpleaccounting.domain.defaultPlan
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
    private val loadScenes: suspend () -> List<Scene> = { emptyList() },
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    private val _state = MutableStateFlow(EntryFormUiState())
    val state: StateFlow<EntryFormUiState> = _state.asStateFlow()

    /** 「保存完成了」一次性事件：界面收到就关表单，消费掉不再重复。 */
    private val _finished = Channel<Unit>(Channel.CONFLATED)
    val finished = _finished.receiveAsFlow()

    private var entryId: Long? = null
    private var defaults = emptyList<Scene>()
    private var manual = false
    private var sessionOpen = false
    private var loadingJob: Job? = null
    private var typeJob: Job? = null

    private data class SavedDraft(
        val entryId: Long?,
        val type: Int,
        val amount: String,
        val note: String?,
        val date: Long,
        val categoryId: Long?,
        val tagIds: LongArray,
        val oneTime: Boolean,
        val planId: Long,
        val manual: Boolean,
    ) : Serializable

    /**
     * 打开表单。
     *
     * @param targetEntryId null 表示新增，否则编辑对应账目
     * @param defaultDate 新增时的默认日期；查看历史月份时由首页传入该月日期，
     *        编辑已有账目时忽略（以账目本身的日期为准）
     */
    fun open(targetEntryId: Long?, defaultDate: LocalDate = today()) {
        start(targetEntryId, defaultDate, null)
    }

    fun restore(targetEntryId: Long?, defaultDate: LocalDate) {
        if (sessionOpen) return
        val snapshot = savedState.get<SavedDraft>(DRAFT_KEY)?.takeIf { it.entryId == targetEntryId }
        start(targetEntryId, defaultDate, snapshot)
    }

    fun close() {
        sessionOpen = false
        loadingJob?.cancel()
        typeJob?.cancel()
        savedState.remove<SavedDraft>(DRAFT_KEY)
    }

    private fun start(targetEntryId: Long?, defaultDate: LocalDate, snapshot: SavedDraft?) {
        close()
        sessionOpen = true
        entryId = targetEntryId
        val now = today()
        _state.value = EntryFormUiState(
            isEditing = targetEntryId != null,
            editingId = targetEntryId,
            isLoading = true,
            date = if (targetEntryId == null) minOf(defaultDate, now) else now,
            today = now,
        )
        if (snapshot != null) savedState[DRAFT_KEY] = snapshot
        loadingJob = viewModelScope.launch {
            try {
                load(snapshot)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = "读取账目失败，请重新打开") }
            }
        }
    }

    private suspend fun load(snapshot: SavedDraft?) {
        val currentEntryId = entryId
        defaults = if (currentEntryId == null) loadScenes() else emptyList()
        manual = currentEntryId != null || snapshot?.manual == true
        val entry = currentEntryId?.let { entryRepository.getById(it) }
        if (currentEntryId != null && entry == null) {
            _state.update { it.copy(isLoading = false, errorMessage = "账目不存在，可能已被删除") }
            return
        }
        val type = EntryType.fromCode(snapshot?.type ?: entry?.type ?: EntryType.EXPENSE.code)
        val requestedCategory = if (snapshot != null) snapshot.categoryId else entry?.categoryId
        val categories = categoryCatalog.optionsFor(type, requestedCategory)
        val selectedCategory = requestedCategory?.takeIf { id -> categories.any { it.id == id } }
            ?: categoryCatalog.defaultCategoryId(type)
        val tags = tagRepository.getAllIncludingArchived()
        val selectedTagIds = (
            snapshot?.tagIds?.toSet()
                ?: entry?.let { tagRepository.tagIdsForEntry(it.id) }.orEmpty()
            ).intersect(tags.map { it.id }.toSet())
        val date = snapshot?.date ?: entry?.occurredOn
        _state.update {
            it.copy(
                isLoading = false,
                type = type,
                amountInput = snapshot?.amount
                    ?: entry?.let { record -> Money.formatCentsForInput(record.amountCents) }.orEmpty(),
                note = snapshot?.note ?: entry?.note.orEmpty(),
                planId = snapshot?.planId ?: entry?.planId ?: defaults.defaultPlan(it.date),
                isOneTimeExpense = type == EntryType.EXPENSE &&
                    (snapshot?.oneTime ?: entry?.isOneTimeExpense ?: false),
                date = date?.let(LocalDate::ofEpochDay) ?: it.date,
                categories = categories,
                selectedCategoryId = selectedCategory,
                tags = tagOptions(tags, selectedTagIds),
                selectedTagIds = selectedTagIds,
                createdAtMillis = entry?.createdAt,
                updatedAtMillis = entry?.updatedAt,
            )
        }
        saveDraft()
    }

    fun onTypeChange(type: EntryType) {
        if (type == _state.value.type || _state.value.isLoading || _state.value.isSaving) return
        typeJob?.cancel()
        edit {
            it.copy(type = type, isOneTimeExpense = false, categories = emptyList(),
                selectedCategoryId = null, categoryError = null)
        }
        typeJob = viewModelScope.launch {
            try {
                val categories = categoryCatalog.optionsFor(type)
                val category = categoryCatalog.defaultCategoryId(type)
                edit { it.copy(categories = categories, selectedCategoryId = category, errorMessage = null) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                edit { it.copy(errorMessage = "读取分类失败，请重新打开") }
            }
        }
    }

    fun onKey(key: KeypadKey) {
        edit { it.copy(amountInput = AmountInput.applyKey(it.amountInput, key)) }
    }

    fun onCategorySelect(categoryId: Long) {
        edit { it.copy(selectedCategoryId = categoryId) }
    }

    fun onTagToggle(tagId: Long) {
        edit {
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
                    edit {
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
                    edit {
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
        edit { it.copy(note = note) }
    }

    fun selectPlan(id: Long) = edit { manual = true; it.copy(planId = id) }

    fun onOneTimeExpenseChange(marked: Boolean) {
        edit { it.copy(isOneTimeExpense = it.type == EntryType.EXPENSE && marked) }
    }

    fun onDateChange(date: LocalDate) {
        val now = today()
        if (date.isAfter(now)) return
        edit { it.copy(date = date, today = now, planId = if (manual) it.planId else defaults.defaultPlan(date)) }
    }

    /** 用户在分类管理里新增当前收支类型的分类。 */
    fun onAddCategory(name: String) {
        val type = _state.value.type
        viewModelScope.launch {
            runCatching { categoryCatalog.add(type, name) }
                .onSuccess { newCategoryId ->
                    val currentType = _state.value.type
                    edit {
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
                    edit {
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
        onDateChange(today())
    }

    private inline fun edit(transform: (EntryFormUiState) -> EntryFormUiState) {
        if (!sessionOpen || _state.value.isLoading || _state.value.isSaving) return
        _state.update(transform)
        saveDraft()
    }

    private fun saveDraft() {
        val state = _state.value
        savedState[DRAFT_KEY] = SavedDraft(
            entryId, state.type.code, state.amountInput, state.note,
            state.date.toEpochDay(), state.selectedCategoryId, state.selectedTagIds.toLongArray(),
            state.isOneTimeExpense, state.planId, manual,
        )
    }

    fun onSave() {
        val current = _state.value
        if (!sessionOpen || !current.canSave) return
        if (current.date.isAfter(today())) {
            edit { it.copy(today = today(), errorMessage = "账目日期不能晚于今天") }
            return
        }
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
            planId = if (current.type == EntryType.EXPENSE) current.planId else 0L,
        )
        _state.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                entryFormSaver.save(draft)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val message = when (error.message) {
                    "请先删除关联回款" -> "原单已有回款，请先删除关联回款再编辑"
                    "预算已归档或日期越界，请重新选择" -> error.message
                    else -> "保存失败，请重试"
                }
                _state.update { it.copy(isSaving = false, errorMessage = message) }
                return@launch
            }
            savedState.remove<SavedDraft>(DRAFT_KEY)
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
        private const val DRAFT_KEY = "entryFormDraft"

        fun factory(
            entryRepository: EntryRepository,
            categoryCatalog: CategoryCatalog,
            tagRepository: TagRepository,
            entryFormSaver: EntryFormSaver,
            loadScenes: suspend () -> List<Scene>,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                EntryFormViewModel(
                    entryRepository = entryRepository,
                    categoryCatalog = categoryCatalog,
                    tagRepository = tagRepository,
                    entryFormSaver = entryFormSaver,
                    loadScenes = loadScenes,
                    savedState = createSavedStateHandle(),
                )
            }
        }
    }
}
