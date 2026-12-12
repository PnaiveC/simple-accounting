package cn.prologuez.simpleaccounting.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cn.prologuez.simpleaccounting.data.repository.CategoryCatalog
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.data.repository.EntryTagLink
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.TagRepository
import cn.prologuez.simpleaccounting.data.toRecord
import cn.prologuez.simpleaccounting.data.toRecords
import cn.prologuez.simpleaccounting.domain.EntryRecord
import cn.prologuez.simpleaccounting.domain.Category
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.ReportAggregate
import cn.prologuez.simpleaccounting.domain.ReportDimension
import cn.prologuez.simpleaccounting.domain.ReportEntry
import cn.prologuez.simpleaccounting.domain.ReportFilters
import cn.prologuez.simpleaccounting.domain.ReportPeriod
import cn.prologuez.simpleaccounting.domain.ReportPeriodType
import cn.prologuez.simpleaccounting.domain.Tag
import cn.prologuez.simpleaccounting.domain.buildReport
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

data class ReportUiState(
    val period: ReportPeriod,
    val isLoading: Boolean = true,
    val filters: ReportFilters = ReportFilters(),
    val dimension: ReportDimension = ReportDimension.CATEGORY,
    val shareType: EntryType = EntryType.EXPENSE,
    val categories: List<Category> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val aggregate: ReportAggregate = ReportAggregate(),
    val comparison: MonthlyComparison? = null,
) {
    val selectableCategories: List<Category>
        get() = categories
            .filterNot { it.isArchived }
            .sortedWith(compareBy<Category> { it.type.code }.thenBy { it.sortOrder }.thenBy { it.id })
}

private data class ReportQuery(
    val period: ReportPeriod,
    val filters: ReportFilters,
)

class ReportViewModel(
    private val entryRepository: EntryRepository,
    private val categoryCatalog: CategoryCatalog,
    private val tagRepository: TagRepository,
    today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    private val period = MutableStateFlow(
        ReportPeriod(
            type = ReportPeriodType.MONTH,
            anchorMonth = YearMonth.from(today()),
        ),
    )
    private val filters = MutableStateFlow(ReportFilters())
    private val reportDate = MutableStateFlow(today())
    private val dimension = MutableStateFlow(ReportDimension.CATEGORY)
    private val shareType = MutableStateFlow(EntryType.EXPENSE)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ReportUiState> = combine(
        period,
        filters,
        ::ReportQuery,
    )
        .flatMapLatest { query ->
            val compare = query.period.type == ReportPeriodType.MONTH && !query.filters.isActive
            val periodStart = query.period.startDate.toEpochDay()
            val start = if (compare) query.period.startDate.minusMonths(1) else query.period.startDate
            val loadedData = combine(
                entryRepository.observeBetween(start, query.period.endDate),
                categoryCatalog.observeAllIncludingArchived(),
                tagRepository.observeAllIncludingArchived(),
                tagRepository.observeLinksBetween(
                    query.period.startDate.toEpochDay(),
                    query.period.endDate.toEpochDay(),
                ),
            ) { entries, categories, tags, links ->
                LoadedReportData(
                    reportEntries = links.toReportEntries(
                        if (compare) entries.filter { it.occurredOn >= periodStart } else entries,
                    ),
                    comparisonEntries = if (compare) entries.toRecords() else emptyList(),
                    categories = categories,
                    tags = tags,
                )
            }
            combine(loadedData, dimension, shareType, reportDate) { data, selectedDimension, selectedType, asOfDate ->
                ReportUiState(
                    period = query.period,
                    isLoading = false,
                    filters = query.filters,
                    dimension = selectedDimension,
                    shareType = selectedType,
                    categories = data.categories,
                    tags = data.tags,
                    comparison = monthlyComparison(query.period.anchorMonth, asOfDate, data.comparisonEntries),
                    aggregate = buildReport(
                        period = query.period,
                        today = asOfDate,
                        entries = data.reportEntries,
                        categoryNames = data.categories.associate { it.id to it.name },
                        tagNames = data.tags.associate { it.id to it.name },
                        filters = query.filters,
                        dimension = selectedDimension,
                        shareType = selectedType,
                    ),
                )
            }.onStart {
                emit(
                    ReportUiState(
                        period = query.period,
                        filters = query.filters,
                        dimension = dimension.value,
                        shareType = shareType.value,
                    ),
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ReportUiState(
                period = ReportPeriod(
                    type = ReportPeriodType.MONTH,
                    anchorMonth = YearMonth.from(today()),
                ),
            ),
        )

    fun refreshDate(date: LocalDate) {
        reportDate.value = date
    }

    fun setPeriodType(type: ReportPeriodType) {
        period.value = period.value.withType(type)
    }

    fun movePeriod(steps: Long) {
        period.value = period.value.move(steps)
    }

    fun selectMonth(month: YearMonth) {
        period.value = period.value.copy(anchorMonth = month)
    }

    fun setFilters(value: ReportFilters) {
        filters.value = value
        value.type?.let { shareType.value = it }
    }

    fun clearFilters() {
        filters.value = ReportFilters()
    }

    fun setDimension(value: ReportDimension) {
        dimension.value = value
    }

    fun setShareType(value: EntryType) {
        shareType.value = value
        if (filters.value.type != null) {
            filters.value = filters.value.copy(type = value)
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(
            entryRepository: EntryRepository,
            categoryCatalog: CategoryCatalog,
            tagRepository: TagRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ReportViewModel(
                    entryRepository = entryRepository,
                    categoryCatalog = categoryCatalog,
                    tagRepository = tagRepository,
                )
            }
        }
    }
}

private data class LoadedReportData(
    val reportEntries: List<ReportEntry>,
    val comparisonEntries: List<EntryRecord>,
    val categories: List<Category>,
    val tags: List<Tag>,
)

private fun List<EntryTagLink>.toReportEntries(
    entries: List<EntryEntity>,
): List<ReportEntry> {
    val tagsByEntry = groupBy(
        keySelector = { it.entryId },
        valueTransform = { it.tagId },
    )
    return entries.map { entry ->
        val record = entry.toRecord()
        ReportEntry(
            id = record.id,
            type = record.type,
            amountCents = record.amountCents,
            categoryId = record.categoryId,
            date = record.date,
            tagIds = tagsByEntry[record.id].orEmpty().toSet(),
        )
    }
}
