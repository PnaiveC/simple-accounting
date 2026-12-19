package cn.prologuez.simpleaccounting.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.prologuez.simpleaccounting.SimpleAccountingApp
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.ReportDimension
import cn.prologuez.simpleaccounting.domain.ReportFilters
import cn.prologuez.simpleaccounting.domain.ReportPeriodType
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.scaled
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun ReportScreen(
    asOfDate: LocalDate,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as SimpleAccountingApp).container
    }
    val viewModel: ReportViewModel = viewModel(
        factory = ReportViewModel.factory(
            entryRepository = container.entryRepository,
            budgetRepository = container.budgetRepository,
            categoryCatalog = container.categoryCatalog,
            tagRepository = container.tagRepository,
        ),
    )
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(asOfDate) {
        viewModel.refreshDate(asOfDate)
    }

    BackHandler(onBack = onClose)
    ReportContent(
        state = state,
        onClose = onClose,
        onPeriodTypeChange = viewModel::setPeriodType,
        onMovePeriod = viewModel::movePeriod,
        onSelectMonth = viewModel::selectMonth,
        onFiltersChange = viewModel::setFilters,
        onClearFilters = viewModel::clearFilters,
        onDimensionChange = viewModel::setDimension,
        onShareTypeChange = viewModel::setShareType,
        modifier = modifier,
    )
}

@Composable
private fun ReportContent(
    state: ReportUiState,
    onClose: () -> Unit,
    onPeriodTypeChange: (ReportPeriodType) -> Unit,
    onMovePeriod: (Long) -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    onFiltersChange: (ReportFilters) -> Unit,
    onClearFilters: () -> Unit,
    onDimensionChange: (ReportDimension) -> Unit,
    onShareTypeChange: (EntryType) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showFilters by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ReportTopBar(
                state = state,
                onClose = onClose,
                onPeriodTypeChange = onPeriodTypeChange,
                onFilterClick = { showFilters = true },
            )
            PeriodSelector(
                state = state,
                onMovePeriod = onMovePeriod,
                onLabelClick = { showTimePicker = true },
            )
            if (state.filters.isActive) {
                FilterSummaryBar(
                    filters = state.filters,
                    categories = state.categories,
                )
            }

            if (state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp.scaled()))
                        Text(
                            text = "勤开源，俭节流",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp.scaled()))
                        Text(
                            text = "正在整理报表…",
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalAppColors.current.secondaryText,
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp.scaled()),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 8.dp.scaled(),
                        bottom = 24.dp.scaled(),
                    ),
                ) {
                    item { ReportOverviewCard(state.aggregate.overview, state.filters) }
                    if (state.comparison != null) {
                        item { ComparisonCard(state.comparison, state.categories, showAdjusted = state.filters.nonRoutine == null) }
                    } else {
                        item {
                            val reason = when {
                                state.period.type != ReportPeriodType.MONTH -> "切换到月报可查看上月同期支出差额"
                                state.filters.type == EntryType.INCOME -> "同期支出比较不适用于收入"
                                state.filters.isActive && state.filters.type == null -> "筛选类型选择支出后可比较同期"
                                else -> "同期暂无可比较的支出"
                            }
                            Text(reason, style = MaterialTheme.typography.bodySmall, color = LocalAppColors.current.secondaryText)
                        }
                    }
                    item {
                        DailyTrendCard(
                            points = state.aggregate.trend,
                            guides = state.guides,
                            type = state.filters.type,
                            periodType = state.period.type,
                        )
                    }
                    item {
                        BreakdownCard(
                            state = state,
                            onDimensionChange = onDimensionChange,
                            onShareTypeChange = onShareTypeChange,
                        )
                    }
                    if (state.aggregate.costs.isNotEmpty()) {
                        item { CostBreakdownCard(state) }
                    }
                    if (state.period.type == ReportPeriodType.MONTH && !state.filters.isActive) {
                        item { LivingCostCard(state.period.anchorMonth) }
                    }
                    item {
                        DailyTableCard(
                            rows = state.aggregate.dailyRows,
                            type = state.filters.type,
                            periodType = state.period.type,
                        )
                    }
                    if (state.filters.isActive) {
                        item {
                            Text(
                                text = "筛选后共 ${state.aggregate.matchingEntryCount} 笔账目",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalAppColors.current.secondaryText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilters) {
        ReportFilterDialog(
            current = state.filters,
            categories = state.selectableCategories,
            onApply = {
                onFiltersChange(it)
                showFilters = false
            },
            onClear = {
                onClearFilters()
                showFilters = false
            },
            onDismiss = { showFilters = false },
        )
    }

    if (showTimePicker) {
        ReportTimePickerDialog(
            state = state,
            onSelect = {
                onSelectMonth(it)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }
}

@Composable
private fun ReportTopBar(
    state: ReportUiState,
    onClose: () -> Unit,
    onPeriodTypeChange: (ReportPeriodType) -> Unit,
    onFilterClick: () -> Unit,
) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp.scaled()),
        ) {
            TextButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Text("‹  复盘", style = MaterialTheme.typography.titleMedium)
            }
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(3.dp.scaled()),
            ) {
                ReportModeButton(
                    label = "月",
                    selected = state.period.type == ReportPeriodType.MONTH,
                    onClick = { onPeriodTypeChange(ReportPeriodType.MONTH) },
                )
                ReportModeButton(
                    label = "年",
                    selected = state.period.type == ReportPeriodType.YEAR,
                    onClick = { onPeriodTypeChange(ReportPeriodType.YEAR) },
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(52.dp.scaled())
                    .clip(CircleShape)
                    .clickable(onClick = onFilterClick)
                    .semantics { contentDescription = "筛选" },
                contentAlignment = Alignment.Center,
            ) {
                FilterGlyph()
                if (state.filters.activeCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 7.dp)
                            .size(17.dp.scaled())
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = state.filters.activeCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun ReportModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(62.dp.scaled())
            .height(34.dp.scaled())
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                LocalAppColors.current.secondaryText
            },
        )
    }
}

@Composable
private fun FilterGlyph() {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = Modifier.size(22.dp.scaled())) {
        drawLine(color, Offset(size.width * 0.12f, size.height * 0.2f), Offset(size.width * 0.88f, size.height * 0.2f), 2.dp.toPx(), StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.28f, size.height * 0.5f), Offset(size.width * 0.72f, size.height * 0.5f), 2.dp.toPx(), StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.42f, size.height * 0.8f), Offset(size.width * 0.58f, size.height * 0.8f), 2.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun PeriodSelector(
    state: ReportUiState,
    onMovePeriod: (Long) -> Unit,
    onLabelClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp.scaled()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { onMovePeriod(-1) }) {
            Text("‹", style = MaterialTheme.typography.titleLarge)
        }
        TextButton(
            onClick = onLabelClick,
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = "${state.period.label}  ▾",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        TextButton(onClick = { onMovePeriod(1) }) {
            Text("›", style = MaterialTheme.typography.titleLarge)
        }
    }
}
