package cn.prologuez.simpleaccounting.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.prologuez.simpleaccounting.SimpleAccountingApp
import cn.prologuez.simpleaccounting.domain.Category
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.ReportDailyRow
import cn.prologuez.simpleaccounting.domain.ReportDimension
import cn.prologuez.simpleaccounting.domain.ReportFilters
import cn.prologuez.simpleaccounting.domain.ReportOverview
import cn.prologuez.simpleaccounting.domain.ReportPeriodType
import cn.prologuez.simpleaccounting.domain.ReportShare
import cn.prologuez.simpleaccounting.domain.ReportTrendPoint
import cn.prologuez.simpleaccounting.domain.formatBasisPoints
import cn.prologuez.simpleaccounting.domain.reportReferenceLineCents
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.tabularFigures
import cn.prologuez.simpleaccounting.ui.theme.scaled
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.atan2
import kotlin.math.abs

@Composable
fun ReportScreen(
    ledger: HomeUiState,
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
        ledger = ledger,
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
    ledger: HomeUiState,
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
                    if (state.period.type == ReportPeriodType.MONTH &&
                        state.period.anchorMonth == ledger.month && !state.filters.isActive
                    ) {
                        ledger.visibleInsight?.let { insight ->
                            item {
                                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                    SpendingInsightRow(insight, ledger.month)
                                }
                            }
                        }
                    }
                    item {
                        ReportOverviewCard(overview = state.aggregate.overview)
                    }
                    item {
                        DailyTrendCard(
                            points = state.aggregate.trend,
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
                    item {
                        DailyTableCard(
                            rows = state.aggregate.dailyRows,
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

@Composable
private fun ReportCard(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp.scaled())) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalAppColors.current.secondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp.scaled()),
                )
            }
            Spacer(modifier = Modifier.height(14.dp.scaled()))
            content()
        }
    }
}

@Composable
private fun ReportOverviewCard(overview: ReportOverview) {
    ReportCard(title = "收支总览") {
        Row(modifier = Modifier.fillMaxWidth()) {
            OverviewCell(
                label = "支出",
                value = Money.formatCents(overview.expenseCents),
                color = LocalAppColors.current.expense,
                modifier = Modifier.weight(1f),
            )
            OverviewCell(
                label = "收入",
                value = Money.formatCents(overview.incomeCents),
                color = LocalAppColors.current.income,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(14.dp.scaled()))
        Row(modifier = Modifier.fillMaxWidth()) {
            OverviewCell(
                label = "结余",
                value = signedMoney(overview.balanceCents),
                color = if (overview.balanceCents >= 0L) {
                    LocalAppColors.current.income
                } else {
                    LocalAppColors.current.expense
                },
                modifier = Modifier.weight(1f),
            )
            OverviewCell(
                label = "日均支出",
                value = Money.formatCents(overview.dailyAverageCents),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun OverviewCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LocalAppColors.current.secondaryText,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.tabularFigures(),
            fontWeight = FontWeight.SemiBold,
            color = color ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun DailyTrendCard(
    points: List<ReportTrendPoint>,
    periodType: ReportPeriodType,
) {
    val appColors = LocalAppColors.current
    val maxAmount = points.maxOfOrNull { maxOf(it.incomeCents, it.expenseCents) } ?: 0L
    val referenceAmount = reportReferenceLineCents(maxAmount)
    ReportCard(
        title = "每日统计",
        subtitle = if (periodType == ReportPeriodType.YEAR) "年视图按月汇总" else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot("收入", appColors.income)
            Spacer(modifier = Modifier.width(20.dp.scaled()))
            LegendDot("支出", appColors.expense)
        }
        if (referenceAmount > 0L) {
            Text(
                text = "参考线  ¥${Money.formatCents(referenceAmount)}",
                style = MaterialTheme.typography.labelSmall.tabularFigures(),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp.scaled()),
            )
        }
        Spacer(modifier = Modifier.height(8.dp.scaled()))
        if (referenceAmount == 0L) {
            Box(
                modifier = Modifier.fillMaxWidth().height(160.dp.scaled()),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "当前范围暂无数据",
                    style = MaterialTheme.typography.bodySmall,
                    color = appColors.secondaryText,
                )
            }
        } else {
            DailyTrendChart(
                points = points,
                referenceAmountCents = referenceAmount,
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp.scaled())
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(5.dp.scaled()))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.secondaryText,
        )
    }
}

@Composable
private fun DailyTrendChart(
    points: List<ReportTrendPoint>,
    referenceAmountCents: Long,
) {
    val incomeColor = LocalAppColors.current.income
    val expenseColor = LocalAppColors.current.expense
    val referenceColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp.scaled()),
    ) {
        val chartBottom = size.height - 10.dp.toPx()
        val chartTop = 8.dp.toPx()
        val chartHeight = chartBottom - chartTop
        val groupWidth = size.width / points.size.coerceAtLeast(1)
        val barWidth = (groupWidth * 0.24f).coerceIn(1.5.dp.toPx(), 7.dp.toPx())

        repeat(4) { index ->
            val y = chartTop + chartHeight * index / 3f
            drawLine(
                color = gridColor.copy(alpha = 0.7f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        points.forEachIndexed { index, point ->
            val centerX = groupWidth * (index + 0.5f)
            val incomeHeight = (point.incomeCents.toFloat() / referenceAmountCents.toFloat()) * chartHeight
            val expenseHeight = (point.expenseCents.toFloat() / referenceAmountCents.toFloat()) * chartHeight
            if (incomeHeight > 0f) {
                drawRoundRect(
                    color = incomeColor,
                    topLeft = Offset(centerX - barWidth - 0.8.dp.toPx(), chartBottom - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f),
                )
            }
            if (expenseHeight > 0f) {
                drawRoundRect(
                    color = expenseColor,
                    topLeft = Offset(centerX + 0.8.dp.toPx(), chartBottom - expenseHeight),
                    size = Size(barWidth, expenseHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f),
                )
            }
        }
        drawLine(
            color = gridColor,
            start = Offset(0f, chartBottom),
            end = Offset(size.width, chartBottom),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = referenceColor,
            start = Offset(0f, chartTop),
            end = Offset(size.width, chartTop),
            strokeWidth = 1.5.dp.toPx(),
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp.scaled()),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = points.firstOrNull()?.label.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.secondaryText,
        )
        Text(
            text = points.getOrNull(points.size / 2)?.label.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.secondaryText,
        )
        Text(
            text = points.lastOrNull()?.label.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.secondaryText,
        )
    }
}

@Composable
private fun BreakdownCard(
    state: ReportUiState,
    onDimensionChange: (ReportDimension) -> Unit,
    onShareTypeChange: (EntryType) -> Unit,
) {
    ReportCard(title = "分类报表") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(3.dp.scaled()),
        ) {
            SegmentButton(
                label = "分类",
                selected = state.dimension == ReportDimension.CATEGORY,
                onClick = { onDimensionChange(ReportDimension.CATEGORY) },
                modifier = Modifier.weight(1f),
            )
            SegmentButton(
                label = "标签",
                selected = state.dimension == ReportDimension.TAG,
                onClick = { onDimensionChange(ReportDimension.TAG) },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(14.dp.scaled()))

        if (state.aggregate.shares.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(190.dp.scaled()),
                contentAlignment = Alignment.Center,
            ) {
                DonutChart(shares = emptyList())
            }
        } else {
            DonutChart(shares = state.aggregate.shares)
            Text(
                text = "拖动旋转，点击区块查看详情",
                style = MaterialTheme.typography.labelSmall,
                color = LocalAppColors.current.secondaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp.scaled()),
            )
        }

        Spacer(modifier = Modifier.height(12.dp.scaled()))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(3.dp.scaled()),
        ) {
            SegmentButton(
                label = "支出",
                selected = state.shareType == EntryType.EXPENSE,
                onClick = { onShareTypeChange(EntryType.EXPENSE) },
                modifier = Modifier.weight(1f),
            )
            SegmentButton(
                label = "收入",
                selected = state.shareType == EntryType.INCOME,
                onClick = { onShareTypeChange(EntryType.INCOME) },
                modifier = Modifier.weight(1f),
            )
        }

        val totalCents = state.aggregate.shares.sumOf { it.amountCents }
        if (state.aggregate.shares.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp.scaled()))
            state.aggregate.shares.forEachIndexed { index, share ->
                ShareRow(
                    share = share,
                    color = shareColor(index),
                    fraction = if (totalCents == 0L) 0f else share.amountCents.toFloat() / totalCents,
                )
            }
        } else {
            Text(
                text = "当前收支类型与筛选条件下暂无数据",
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.secondaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp.scaled()),
            )
        }
    }
}

@Composable
private fun SegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(34.dp.scaled())
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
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
private fun DonutChart(shares: List<ReportShare>) {
    val total = shares.sumOf { it.amountCents }
    var rotation by remember(shares) { mutableFloatStateOf(0f) }
    var selectedId by remember(shares) { mutableStateOf(shares.firstOrNull()?.id) }

    LaunchedEffect(shares) {
        if (shares.none { it.id == selectedId }) selectedId = shares.firstOrNull()?.id
    }
    val selected = shares.firstOrNull { it.id == selectedId }
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(196.dp.scaled())
                .pointerInput(shares) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var lastX = down.position.x
                        var horizontalDrag = 0f
                        var dragged = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!dragged && total > 0L && shares.isNotEmpty()) {
                                    val centerX = size.width / 2f
                                    val centerY = size.height / 2f
                                    val dx = change.position.x - centerX
                                    val dy = change.position.y - centerY
                                    val angle = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
                                    val normalized = (angle - (-90f + rotation) + 720f) % 360f
                                    var accumulated = 0f
                                    val match = shares.firstOrNull {
                                        val sweep = it.amountCents.toFloat() / total.toFloat() * 360f
                                        val hit = normalized >= accumulated &&
                                            normalized < accumulated + sweep
                                        accumulated += sweep
                                        hit
                                    }
                                    if (match != null) selectedId = match.id
                                }
                                break
                            }
                            val deltaX = change.position.x - lastX
                            lastX = change.position.x
                            horizontalDrag += deltaX
                            if (abs(horizontalDrag) >= DRAG_START_PX) {
                                dragged = true
                                rotation = (rotation + deltaX / 2.2f) % 360f
                                change.consume()
                            }
                        }
                    }
                },
        ) {
            val strokeWidth = 34.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            if (shares.isEmpty() || total <= 0L) {
                drawArc(
                    color = emptyColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(strokeWidth),
                )
            } else {
                var start = -90f + rotation
                shares.forEachIndexed { index, share ->
                    val sweep = share.amountCents.toFloat() / total.toFloat() * 360f
                    drawArc(
                        color = if (selected == null || share.id == selected.id) {
                            shareColor(index)
                        } else {
                            shareColor(index).copy(alpha = 0.45f)
                        },
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(strokeWidth),
                    )
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = selected?.name ?: "暂无数据",
                style = MaterialTheme.typography.labelMedium,
                color = LocalAppColors.current.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(112.dp.scaled()),
                textAlign = TextAlign.Center,
            )
            Text(
                text = selected?.let { formatBasisPoints(it.basisPoints) } ?: "—",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ShareRow(
    share: ReportShare,
    color: Color,
    fraction: Float,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp.scaled()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp.scaled())
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = share.name.take(1),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
        Spacer(modifier = Modifier.width(10.dp.scaled()))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = share.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = Money.formatCents(share.amountCents),
                    style = MaterialTheme.typography.bodyMedium.tabularFigures(),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp.scaled())
                        .clip(CircleShape),
                    color = color,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(modifier = Modifier.width(8.dp.scaled()))
                Text(
                    text = formatBasisPoints(share.basisPoints),
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalAppColors.current.secondaryText,
                )
            }
        }
    }
}

@Composable
private fun DailyTableCard(
    rows: List<ReportDailyRow>,
    periodType: ReportPeriodType,
) {
    val dateFormat = DateTimeFormatter.ofPattern("MM-dd")
    ReportCard(
        title = "日报表",
        subtitle = if (periodType == ReportPeriodType.YEAR) "逐日明细" else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp.scaled()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TableHeader("日期", Modifier.weight(0.8f))
            TableHeader("收入", Modifier.weight(1f), TextAlign.End)
            TableHeader("支出", Modifier.weight(1f), TextAlign.End)
            TableHeader("结余", Modifier.weight(1f), TextAlign.End)
        }
        HorizontalDivider()
        if (rows.isEmpty()) {
            Text(
                text = "当前范围暂无日报明细",
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.secondaryText,
                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp.scaled()),
                textAlign = TextAlign.Center,
            )
        } else {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp.scaled()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = row.date.format(dateFormat),
                        style = MaterialTheme.typography.bodyMedium.tabularFigures(),
                        modifier = Modifier.weight(0.8f),
                    )
                    TableAmount(
                        text = Money.formatCents(row.incomeCents),
                        color = LocalAppColors.current.income,
                        modifier = Modifier.weight(1f),
                    )
                    TableAmount(
                        text = Money.formatCents(row.expenseCents),
                        color = LocalAppColors.current.expense,
                        modifier = Modifier.weight(1f),
                    )
                    TableAmount(
                        text = signedMoney(row.balanceCents),
                        color = if (row.balanceCents >= 0L) {
                            LocalAppColors.current.income
                        } else {
                            LocalAppColors.current.expense
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun TableHeader(
    text: String,
    modifier: Modifier,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = LocalAppColors.current.secondaryText,
        textAlign = align,
        modifier = modifier,
    )
}

@Composable
private fun TableAmount(
    text: String,
    color: Color,
    modifier: Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.tabularFigures(),
        color = color,
        textAlign = TextAlign.End,
        modifier = modifier,
    )
}

@Composable
private fun ReportFilterDialog(
    current: ReportFilters,
    categories: List<Category>,
    onApply: (ReportFilters) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by remember {
        mutableStateOf(current.minimumAmountCents?.let(Money::formatCentsForInput).orEmpty())
    }
    var selectedCategoryIds by remember { mutableStateOf(current.categoryIds) }
    var selectedType by remember { mutableStateOf(current.type) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("筛选") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp.scaled())
                    .verticalScroll(rememberScrollState()),
            ) {
                Text("收支类型", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp.scaled()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChoice(
                        label = "全部",
                        selected = selectedType == null,
                        onClick = { selectedType = null },
                    )
                    FilterChoice(
                        label = "支出",
                        selected = selectedType == EntryType.EXPENSE,
                        onClick = { selectedType = EntryType.EXPENSE },
                    )
                    FilterChoice(
                        label = "收入",
                        selected = selectedType == EntryType.INCOME,
                        onClick = { selectedType = EntryType.INCOME },
                    )
                }

                Text(
                    text = "金额（仅保留大于该金额的账目）",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 12.dp.scaled()),
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp.scaled()),
                    singleLine = true,
                    prefix = { Text("¥") },
                    placeholder = { Text("例如 100") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = error != null,
                )
                if (error != null) {
                    Text(
                        text = requireNotNull(error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp.scaled()),
                    )
                }

                Text(
                    text = "分类",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 14.dp.scaled()),
                )
                if (categories.isEmpty()) {
                    Text(
                        text = "暂无分类",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalAppColors.current.secondaryText,
                    )
                } else {
                    categories.forEach { category ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedCategoryIds = if (category.id in selectedCategoryIds) {
                                        selectedCategoryIds - category.id
                                    } else {
                                        selectedCategoryIds + category.id
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = category.id in selectedCategoryIds,
                                onCheckedChange = { checked ->
                                    selectedCategoryIds = if (checked) {
                                        selectedCategoryIds + category.id
                                    } else {
                                        selectedCategoryIds - category.id
                                    }
                                },
                            )
                            Text(
                                text = "${category.name}（${if (category.type == EntryType.EXPENSE) "支出" else "收入"}）",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val threshold = if (amountText.isBlank()) {
                        null
                    } else {
                        Money.parseYuanToCents(amountText)
                    }
                    if (amountText.isNotBlank() && threshold == null) {
                        error = "请输入大于 0 的合法金额，最多两位小数"
                        return@TextButton
                    }
                    onApply(
                        ReportFilters(
                            minimumAmountCents = threshold,
                            categoryIds = selectedCategoryIds,
                            type = selectedType,
                        ),
                    )
                },
            ) {
                Text("应用")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onClear) { Text("清除") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}

@Composable
private fun FilterChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(34.dp.scaled())
            .clip(RoundedCornerShape(17.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            )
            .border(
                width = 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(17.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp.scaled()),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (selected) "✓ $label" else label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun FilterSummaryBar(
    filters: ReportFilters,
    categories: List<Category>,
) {
    val categoryNames = categories.associate { it.id to it.name }
    val parts = buildList {
        filters.type?.let {
            add(if (it == EntryType.EXPENSE) "支出" else "收入")
        }
        filters.minimumAmountCents?.let {
            add("金额 > ¥${Money.formatCents(it)}")
        }
        if (filters.categoryIds.isNotEmpty()) {
            val names = filters.categoryIds.mapNotNull(categoryNames::get).sorted()
            add("分类：${names.joinToString("、")}")
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 16.dp.scaled(), vertical = 7.dp.scaled()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "筛选",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(8.dp.scaled()))
        Text(
            text = parts.joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = LocalAppColors.current.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReportTimePickerDialog(
    state: ReportUiState,
    onSelect: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
) {
    var year by remember(state.period.anchorMonth.year) {
        mutableIntStateOf(state.period.anchorMonth.year)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (state.period.type == ReportPeriodType.MONTH) "选择月份" else "选择年份",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimeStepButton("‹") { year -= 1 }
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    TimeStepButton("›") { year += 1 }
                }
                if (state.period.type == ReportPeriodType.MONTH) {
                    Spacer(modifier = Modifier.height(8.dp.scaled()))
                    (1..12).chunked(3).forEach { months ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            months.forEach { month ->
                                TimeCell(
                                    label = "${month}月",
                                    selected = year == state.period.anchorMonth.year &&
                                        month == state.period.anchorMonth.monthValue,
                                    onClick = { onSelect(YearMonth.of(year, month)) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                } else {
                    // 年份直接确认上方显示的值，避免一次铺满几十个年份。
                    Spacer(modifier = Modifier.height(12.dp.scaled()))
                    FilterChoice(
                        label = "选择 $year 年",
                        selected = true,
                        onClick = { onSelect(YearMonth.of(year, 1)) },
                    )
                }
            }
        },
        confirmButton = {
            if (state.period.type == ReportPeriodType.YEAR) {
                TextButton(onClick = { onSelect(YearMonth.of(year, 1)) }) { Text("确定") }
            } else {
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}

@Composable
private fun TimeStepButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(42.dp.scaled())
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun TimeCell(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(4.dp.scaled())
            .height(44.dp.scaled())
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            )
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

private fun signedMoney(cents: Long): String = when {
    cents > 0L -> "+${Money.formatCents(cents)}"
    cents < 0L -> "−${Money.formatCents(cents)}"
    else -> Money.formatCents(0L)
}

private val shareColors = listOf(
    Color(0xFFF2A93B),
    Color(0xFF5B8DEF),
    Color(0xFF66B57A),
    Color(0xFFE26D7A),
    Color(0xFF9A78D1),
    Color(0xFF42A5A8),
    Color(0xFFD9895B),
    Color(0xFF7E9B52),
    Color(0xFFB66FA5),
    Color(0xFF6B84C5),
)

private fun shareColor(index: Int): Color = shareColors[index % shareColors.size]

private const val DRAG_START_PX = 8f
