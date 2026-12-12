package cn.prologuez.simpleaccounting.testing

import cn.prologuez.simpleaccounting.data.DefaultCategories
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.data.local.entity.TagEntity
import cn.prologuez.simpleaccounting.data.repository.BudgetRepository
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryTagLink
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryFormSaver
import cn.prologuez.simpleaccounting.data.repository.LastUsedCategoryStore
import cn.prologuez.simpleaccounting.data.repository.ThemeModeStore
import cn.prologuez.simpleaccounting.data.repository.TagRepository
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Tag
import cn.prologuez.simpleaccounting.domain.ThemeMode
import cn.prologuez.simpleaccounting.domain.firstEpochDay
import cn.prologuez.simpleaccounting.domain.lastEpochDay
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

/**
 * 内存账本：S1 的第二个 adapter（生产是 Room）。
 *
 * 三个仓库共享同一份内存状态，跟真库一样互相看得见；区间、排序、归档规则都按 Room
 * 那边 SQL 的口径写，避免测试与生产行为漂移。
 */
class InMemoryLedger(now: () -> Long = { 0L }) {

    private val state = LedgerState(now)

    val entries: EntryRepository = InMemoryEntryRepository(state)

    val categories: CategoryRepository = InMemoryCategoryRepository(state)

    val budgets: BudgetRepository = InMemoryBudgetRepository(state)

    val tags: TagRepository = InMemoryTagRepository(state)

    val entryFormSaver = EntryFormSaver { draft ->
        val id = draft.entryId
        if (id == null) {
            val added = entries.add(
                draft.type, draft.amountCents, draft.categoryId, draft.date, draft.note,
                draft.isOneTimeExpense,
            )
            tags.replaceEntryTags(added, draft.tagIds)
        } else {
            entries.update(
                id, draft.type, draft.amountCents, draft.categoryId, draft.date, draft.note,
                draft.isOneTimeExpense,
            )
            tags.replaceEntryTags(id, draft.tagIds)
        }
    }
}

/** 三个内存仓库共用的那份数据。 */
private class LedgerState(private val now: () -> Long) {
    var nextEntryId = 1L
    var nextCategoryId = 1L
    var nextTagId = 1L

    val entries = MutableStateFlow<List<EntryEntity>>(emptyList())
    val categories = MutableStateFlow<List<CategoryEntity>>(emptyList())
    val budgets = MutableStateFlow<Map<String, Long>>(emptyMap())
    val tags = MutableStateFlow<List<TagEntity>>(emptyList())
    val entryTags = MutableStateFlow<Map<Long, Set<Long>>>(emptyMap())

    fun timestamp(): Long = now()
}

/** 与 Room 的 `ORDER BY occurredOn DESC, createdAt DESC, id DESC` 对齐 */
private val BY_DAY_DESC = compareByDescending<EntryEntity> { it.occurredOn }
    .thenByDescending { it.createdAt }
    .thenByDescending { it.id }

/** 与 Room 的 `ORDER BY occurredOn ASC, createdAt ASC, id ASC` 对齐 */
private val BY_DAY_ASC = compareBy<EntryEntity> { it.occurredOn }
    .thenBy { it.createdAt }
    .thenBy { it.id }

/** 与 Room 的 `ORDER BY sortOrder ASC, id ASC` 对齐 */
private val BY_SORT_ORDER = compareBy<CategoryEntity> { it.sortOrder }.thenBy { it.id }

private const val MAX_CATEGORY_NAME_LENGTH = 12
private const val MAX_TAG_NAME_LENGTH = 12

private fun TagEntity.toTag(): Tag = Tag(id = id, name = name, isArchived = isArchived)

private fun List<EntryEntity>.inMonth(month: YearMonth): List<EntryEntity> =
    filter { it.occurredOn in month.firstEpochDay()..month.lastEpochDay() }

private fun YearMonth.toStorageKey(): String = toString()

private class InMemoryEntryRepository(private val state: LedgerState) : EntryRepository {

    override fun observeMonth(month: YearMonth): Flow<List<EntryEntity>> =
        state.entries.map { list -> list.inMonth(month).sortedWith(BY_DAY_DESC) }

    override fun observeBetween(
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<List<EntryEntity>> = state.entries.map { list ->
        list.filter { it.occurredOn in startDate.toEpochDay()..endDate.toEpochDay() }
            .sortedWith(BY_DAY_ASC)
    }

    override suspend fun getMonth(month: YearMonth): List<EntryEntity> =
        state.entries.value.inMonth(month).sortedWith(BY_DAY_DESC)

    override suspend fun getById(id: Long): EntryEntity? =
        state.entries.value.firstOrNull { it.id == id }

    override suspend fun getAll(): List<EntryEntity> = state.entries.value.sortedWith(BY_DAY_ASC)

    override suspend fun add(
        type: EntryType,
        amountCents: Long,
        categoryId: Long,
        occurredOn: LocalDate,
        note: String,
        isOneTimeExpense: Boolean,
    ): Long {
        require(amountCents > 0L) { "金额必须大于 0：$amountCents" }
        val id = state.nextEntryId++
        val timestamp = state.timestamp()
        state.entries.value = state.entries.value + EntryEntity(
            id = id,
            amountCents = amountCents,
            type = type.code,
            categoryId = categoryId,
            note = note,
            occurredOn = occurredOn.toEpochDay(),
            createdAt = timestamp,
            updatedAt = timestamp,
            isOneTimeExpense = type == EntryType.EXPENSE && isOneTimeExpense,
        )
        return id
    }

    override suspend fun update(
        entryId: Long,
        type: EntryType,
        amountCents: Long,
        categoryId: Long,
        occurredOn: LocalDate,
        note: String,
        isOneTimeExpense: Boolean?,
    ) {
        require(amountCents > 0L) { "金额必须大于 0：$amountCents" }
        requireNotNull(state.entries.value.firstOrNull { it.id == entryId }) { "账目不存在：$entryId" }
        state.entries.value = state.entries.value.map { entry ->
            if (entry.id != entryId) {
                entry
            } else {
                entry.copy(
                    amountCents = amountCents,
                    type = type.code,
                    categoryId = categoryId,
                    note = note,
                    occurredOn = occurredOn.toEpochDay(),
                    updatedAt = state.timestamp(),
                    isOneTimeExpense = type == EntryType.EXPENSE &&
                        (isOneTimeExpense ?: entry.isOneTimeExpense),
                )
            }
        }
    }

    override suspend fun delete(entryId: Long) {
        state.entries.value = state.entries.value.filterNot { it.id == entryId }
        state.entryTags.value = state.entryTags.value - entryId
    }

    override suspend fun delete(entryIds: List<Long>) {
        if (entryIds.isEmpty()) return
        val ids = entryIds.toSet()
        state.entries.value = state.entries.value.filterNot { it.id in ids }
        state.entryTags.value = state.entryTags.value - ids
    }
}

private class InMemoryTagRepository(private val state: LedgerState) : TagRepository {

    override fun observeAllIncludingArchived(): Flow<List<Tag>> =
        state.tags.map { tags -> tags.sortedBy { it.id }.map(TagEntity::toTag) }

    override suspend fun getAllIncludingArchived(): List<Tag> =
        state.tags.value.sortedBy { it.id }.map(TagEntity::toTag)

    override suspend fun tagIdsForEntry(entryId: Long): Set<Long> =
        state.entryTags.value[entryId].orEmpty()

    override fun observeLinksBetween(
        startEpochDay: Long,
        endEpochDay: Long,
    ): Flow<List<EntryTagLink>> =
        kotlinx.coroutines.flow.combine(state.entries, state.entryTags) { entries, assignments ->
            val idsInRange = entries
                .filter { it.occurredOn in startEpochDay..endEpochDay }
                .mapTo(mutableSetOf()) { it.id }
            assignments.flatMap { (entryId, tagIds) ->
                if (entryId !in idsInRange) {
                    emptyList()
                } else {
                    tagIds.sorted().map { EntryTagLink(entryId = entryId, tagId = it) }
                }
            }
        }

    override suspend fun add(name: String): Long {
        val normalized = name.trim()
        require(normalized.isNotEmpty()) { "标签名称不能为空" }
        require(normalized.length <= MAX_TAG_NAME_LENGTH) {
            "标签名称最多 $MAX_TAG_NAME_LENGTH 个字"
        }
        val existing = state.tags.value.firstOrNull { it.name == normalized }
        if (existing != null) {
            require(existing.isArchived) { "标签已存在" }
            state.tags.value = state.tags.value.map {
                if (it.id == existing.id) it.copy(isArchived = false) else it
            }
            return existing.id
        }
        val id = state.nextTagId++
        state.tags.value = state.tags.value + TagEntity(id = id, name = normalized)
        return id
    }

    override suspend fun archive(tagId: Long) {
        val tag = requireNotNull(state.tags.value.firstOrNull { it.id == tagId }) {
            "标签不存在：$tagId"
        }
        require(!tag.isArchived) { "标签已删除" }
        state.tags.value = state.tags.value.map {
            if (it.id == tagId) it.copy(isArchived = true) else it
        }
    }

    override suspend fun replaceEntryTags(entryId: Long, tagIds: Set<Long>) {
        requireNotNull(state.entries.value.firstOrNull { it.id == entryId }) {
            "账目不存在：$entryId"
        }
        state.entryTags.value = state.entryTags.value + (entryId to tagIds)
    }
}

private class InMemoryCategoryRepository(private val state: LedgerState) : CategoryRepository {

    override fun observeAll(): Flow<List<CategoryEntity>> =
        state.categories.map { list -> list.filterNot { it.isArchived }.sortedWith(BY_SORT_ORDER) }

    override fun observeAllIncludingArchived(): Flow<List<CategoryEntity>> =
        state.categories.map { list -> list.sortedWith(BY_SORT_ORDER) }

    override suspend fun getAll(): List<CategoryEntity> = state.categories.value.sortedWith(BY_SORT_ORDER)

    override suspend fun categoriesOf(type: EntryType): List<CategoryEntity> =
        state.categories.value
            .filter { !it.isArchived && it.type == type.code }
            .sortedWith(BY_SORT_ORDER)

    override suspend fun ensureSeeded() {
        if (state.categories.value.isNotEmpty()) return
        state.categories.value = DefaultCategories.all().map { it.copy(id = state.nextCategoryId++) }
    }

    override suspend fun defaultCategoryOf(type: EntryType): CategoryEntity? =
        categoriesOf(type).firstOrNull { it.name == DefaultCategories.FALLBACK_NAME }
            ?: categoriesOf(type).firstOrNull()

    override suspend fun add(type: EntryType, name: String): Long {
        val normalized = name.trim()
        require(normalized.isNotEmpty()) { "分类名称不能为空" }
        require(normalized.length <= MAX_CATEGORY_NAME_LENGTH) {
            "分类名称最多 $MAX_CATEGORY_NAME_LENGTH 个字"
        }
        require(state.categories.value.none { !it.isArchived && it.type == type.code && it.name == normalized }) {
            "分类已存在"
        }

        val sameType = state.categories.value.filter { it.type == type.code }
        val nextSortOrder = (sameType.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val archived = sameType.firstOrNull { it.name == normalized && it.isArchived }
        if (archived != null) {
            state.categories.value = state.categories.value.map {
                if (it.id == archived.id) it.copy(isArchived = false, sortOrder = nextSortOrder) else it
            }
            return archived.id
        }

        val id = state.nextCategoryId++
        state.categories.value = state.categories.value + CategoryEntity(
            id = id,
            name = normalized,
            type = type.code,
            sortOrder = nextSortOrder,
        )
        return id
    }

    override suspend fun archive(categoryId: Long) {
        val category = requireNotNull(state.categories.value.firstOrNull { it.id == categoryId }) {
            "分类不存在：$categoryId"
        }
        require(!category.isArchived) { "分类已删除" }
        require(state.categories.value.count { !it.isArchived && it.type == category.type } > 1) {
            "每种收支至少保留一个分类"
        }
        state.categories.value = state.categories.value.map {
            if (it.id == categoryId) it.copy(isArchived = true) else it
        }
    }
}

private class InMemoryBudgetRepository(private val state: LedgerState) : BudgetRepository {

    private val limits = MutableStateFlow<Map<Pair<YearMonth, Long>, Long>>(emptyMap())
    override fun observeLimits(month: YearMonth) = limits.map { all ->
        all.filterKeys { it.first == month }.mapKeys { it.key.second }
    }

    override suspend fun setLimit(month: YearMonth, id: Long, cents: Long) {
        limits.value = limits.value + ((month to id) to cents)
    }

    override suspend fun clearLimit(month: YearMonth, id: Long) {
        limits.value = limits.value - (month to id)
    }

    override fun observeAmount(month: YearMonth): Flow<Long> =
        state.budgets.map { it[month.toStorageKey()] ?: 0L }

    override suspend fun amount(month: YearMonth): Long =
        state.budgets.value[month.toStorageKey()] ?: 0L

    override suspend fun set(month: YearMonth, amountCents: Long) {
        require(amountCents > 0L) { "预算必须大于 0：$amountCents" }
        state.budgets.value = state.budgets.value + (month.toStorageKey() to amountCents)
    }

    override suspend fun clear(month: YearMonth) {
        state.budgets.value = state.budgets.value - month.toStorageKey()
    }
}

/** 「上次用过的分类」的内存实现。 */
class InMemoryLastUsedCategoryStore : LastUsedCategoryStore {
    private val used = MutableStateFlow<Map<EntryType, Long>>(emptyMap())

    override suspend fun get(type: EntryType): Long? = used.value[type]

    override suspend fun set(type: EntryType, categoryId: Long) {
        used.value = used.value + (type to categoryId)
    }
}

/** 主题选择的内存实现（生产是 DataStore）。 */
class InMemoryThemeModeStore(initial: ThemeMode = ThemeMode.SYSTEM) : ThemeModeStore {
    private val mode = MutableStateFlow(initial)

    override val themeMode: StateFlow<ThemeMode> = mode

    override suspend fun setThemeMode(mode: ThemeMode) {
        this.mode.value = mode
    }
}
