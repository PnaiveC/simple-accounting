package cn.prologuez.simpleaccounting.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.prologuez.simpleaccounting.SimpleAccountingApp
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.MonthTotals
import cn.prologuez.simpleaccounting.domain.ThemeMode
import cn.prologuez.simpleaccounting.ui.theme.AppColors
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.SimpleAccountingTheme
import cn.prologuez.simpleaccounting.ui.theme.scaled
import cn.prologuez.simpleaccounting.ui.theme.tabularFigures
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 表单状态：-1 表示不在记一笔界面，0 表示新建，>0 表示编辑对应 id 的账目。 */
private const val FORM_CLOSED = -1L
private const val FORM_NEW_ENTRY = 0L

/**
 * 有状态入口：当月列表与合计取自 [HomeViewModel]，数据来自本地数据库。
 *
 * 列表交互（见 plan.md）：
 * - 左滑一条 -> 右侧露出「编辑」（黄）/「删除」（红）
 * - 长按一条 -> 进入多选态，行右侧出现选择按钮，页面下方出现删除操作条
 *
 * 设置入口（齿轮 -> T7）打开侧边设置面板：主题三态与 CSV 导出（T8）。
 */
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as SimpleAccountingApp).container
    }
    val viewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.factory(
            entryRepository = container.entryRepository,
            categoryCatalog = container.categoryCatalog,
            budgetRepository = container.budgetRepository,
        ),
    )
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(context, lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshDate()
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = viewModel.refreshDate()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            context.unregisterReceiver(receiver)
        }
    }
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(viewModel, context) {
        viewModel.writeErrors.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(
            themeModeStore = container.themeModeStore,
            entryRepository = container.entryRepository,
            categoryCatalog = container.categoryCatalog,
        ),
    )
    val entryFormViewModel: EntryFormViewModel = viewModel(
        key = "entry-form",
        factory = EntryFormViewModel.factory(
            entryRepository = container.entryRepository,
            categoryCatalog = container.categoryCatalog,
            tagRepository = container.tagRepository,
            entryFormSaver = container.entryFormSaver,
        ),
    )
    val themeMode by settingsViewModel.themeMode.collectAsState()
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    // 表单入口是导航，不属于月度列表交互，留在这里
    var formEntryId by rememberSaveable { mutableLongStateOf(FORM_CLOSED) }
    var isExporting by remember { mutableStateOf(false) }
    var showReport by rememberSaveable { mutableStateOf(false) }
    var pendingRestore by rememberSaveable { mutableStateOf<String?>(null) }
    var backupOperation by remember { mutableStateOf<String?>(null) }

    fun transferBackup(label: String, operation: suspend () -> Unit) {
        if (backupOperation != null) return
        backupOperation = label
        scope.launch {
            try {
                withContext(Dispatchers.IO) { operation() }
                Toast.makeText(context, "${label}完成", Toast.LENGTH_SHORT).show()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                Toast.makeText(context, "${label}失败，请检查文件或存储空间", Toast.LENGTH_LONG).show()
            } finally {
                backupOperation = null
            }
        }
    }

    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) transferBackup("备份") {
            val bytes = container.ledgerBackup.export()
            requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
        }
    }
    val selectBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingRestore = uri?.toString()
    }

    pendingRestore?.let { selected ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("用备份替换当前账本？") },
            text = { Text("恢复将替换本机账目、分类、标签和预算。可先备份当前账本。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    transferBackup("恢复") {
                        requireNotNull(context.contentResolver.openInputStream(Uri.parse(selected))).use {
                            container.ledgerBackup.restore(it)
                        }
                    }
                }) { Text("替换并恢复") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("取消") } },
        )
    }
    backupOperation?.let { label ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("正在$label") },
            text = { CircularProgressIndicator() },
            confirmButton = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        )
    }

    // 月度列表的交互状态与规则都在 MonthListInteraction（见 docs/adr/0001）
    var listState by remember { mutableStateOf(MonthListState()) }

    fun dispatch(action: MonthListAction) {
        val transition = reduceMonthList(listState, action)
        listState = transition.state
        when (val effect = transition.effect) {
            is MonthListEffect.OpenEntry -> {
                entryFormViewModel.open(targetEntryId = effect.id)
                formEntryId = effect.id
            }

            MonthListEffect.OpenSettings -> scope.launch {
                if (drawerState.currentValue != DrawerValue.Open) drawerState.open()
            }

            is MonthListEffect.DeleteEntries -> viewModel.deleteEntries(effect.ids.toList())

            null -> Unit
        }
    }

    if (formEntryId != FORM_CLOSED) {
        LaunchedEffect(formEntryId) {
            entryFormViewModel.restore(
                targetEntryId = formEntryId.takeUnless { it == FORM_NEW_ENTRY },
                defaultDate = defaultEntryDate(state.month, state.asOfDate),
            )
        }
        EntryFormScreen(
            viewModel = entryFormViewModel,
            onClose = {
                entryFormViewModel.close()
                formEntryId = FORM_CLOSED
            },
            modifier = modifier,
        )
        return
    }

    if (showReport) {
        ReportScreen(asOfDate = state.asOfDate, onClose = { showReport = false })
        return
    }

    if (listState.isSelectionMode) {
        BackHandler { dispatch(MonthListAction.SelectionCancelled) }
    }

    HomeContent(
        state = state,
        listState = listState,
        themeMode = themeMode,
        isExporting = isExporting,
        drawerState = drawerState,
        onAction = { dispatch(it) },
        onBudgetSave = viewModel::setBudget,
        onBudgetClear = viewModel::clearBudget,
        onBudgetUsePrevious = viewModel::usePreviousMonthBudget,
        onThemeModeSelect = settingsViewModel::setThemeMode,
        onBackup = { createBackup.launch("节流记账-${LocalDate.now()}.json") },
        onRestoreBackup = { selectBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
        onExportCsv = {
            if (!isExporting) {
                isExporting = true
                scope.launch {
                    try {
                        val csv = settingsViewModel.buildCsv()
                        val file = withContext(Dispatchers.IO) { container.csvExporter.writeToCache(csv) }
                        context.startActivity(container.csvExporter.shareChooser(file))
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Toast.makeText(
                            context,
                            "导出失败：${error.message ?: "未知错误"}",
                            Toast.LENGTH_LONG,
                        ).show()
                    } finally {
                        isExporting = false
                    }
                }
            }
        },
        onAddClick = {
            // 打开前先重置表单草稿（金额 / 描述 / 日期）；「保存完成」是一次性事件，不会残留到这一次
            entryFormViewModel.open(
                targetEntryId = null,
                // 看历史月份时记一笔，日期默认落在那个月（plan.md 的月份切换规则）
                defaultDate = defaultEntryDate(state.month, LocalDate.now()),
            )
            formEntryId = FORM_NEW_ENTRY
        },
        onReportClick = { showReport = true },
        onMonthSelect = { month ->
            viewModel.showMonth(month)
            dispatch(MonthListAction.MonthChanged)
        },
        modifier = modifier,
    )
}

/** 无状态内容：只根据入参渲染，预览与以后的截图测试都可以直接喂数据。 */
@Composable
private fun HomeContent(
    state: HomeUiState,
    listState: MonthListState,
    themeMode: ThemeMode,
    isExporting: Boolean,
    drawerState: DrawerState,
    onAction: (MonthListAction) -> Unit,
    onBudgetSave: (Long) -> Unit,
    onBudgetClear: () -> Unit,
    onBudgetUsePrevious: () -> Unit,
    onThemeModeSelect: (ThemeMode) -> Unit,
    onExportCsv: () -> Unit,
    onBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onAddClick: () -> Unit,
    onReportClick: () -> Unit,
    onMonthSelect: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectionMode = listState.isSelectionMode
    var showMonthPicker by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(SETTINGS_DRAWER_WIDTH)) {
                SettingsPanel(
                    themeMode = themeMode,
                    isExporting = isExporting,
                    onThemeModeSelect = onThemeModeSelect,
                    onExportCsv = onExportCsv,
                    onBackup = onBackup,
                    onRestoreBackup = onRestoreBackup,
                )
            }
        },
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            topBar = {
                HomeTopBar(
                    month = formatMonthLabel(state.month),
                    onMonthClick = { showMonthPicker = true },
                    onPreviousMonth = { onMonthSelect(state.month.minusMonths(1)) },
                    onNextMonth = { onMonthSelect(state.month.plusMonths(1)) },
                    onBackgroundTap = { onAction(MonthListAction.Dismissed) },
                    onReportClick = onReportClick,
                    onSettingsClick = {
                        scope.launch {
                            if (drawerState.currentValue == DrawerValue.Open) {
                                drawerState.close()
                            } else {
                                drawerState.open()
                            }
                        }
                    },
                )
            },
            floatingActionButton = {
                // 多选态下不需要「记一笔」，先藏起来，避免和下方删除操作条抢注意力
                if (!selectionMode) {
                    FloatingActionButton(onClick = onAddClick) {
                        Text(text = "＋", style = MaterialTheme.typography.headlineSmall)
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                MonthSummary(totals = state.totals)
                state.visibleInsight?.let { insight ->
                    SpendingInsightRow(insight = insight, month = state.month)
                }
                HorizontalDivider(modifier = Modifier.padding(top = 12.dp.scaled()))

                // 中间区域吃掉剩余高度：底部预留区 / 删除操作条因此始终贴底
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        // 金额离屏幕右边缘统一留 20dp，左边 16dp
                        .padding(start = 16.dp, end = 20.dp)
                        // 点列表空白处（或内容区其它地方）收回展开的那一行
                        .pointerInput(Unit) {
                            detectTapGestures { onAction(MonthListAction.Dismissed) }
                        },
                ) {
                    when {
                        state.isLoading -> LoadingSkeleton()
                        state.isEmpty -> EmptyHint(monthLabel = formatMonthLabel(state.month))
                        else -> {
                            EntryList(
                                rows = state.rows,
                                today = state.asOfDate,
                                selectedIds = listState.selectedIds,
                                openedRowId = listState.openedRowId,
                                onAction = onAction,
                            )
                        }
                    }
                }

                if (selectionMode) {
                    SelectionActionBar(
                        count = listState.selectedIds.size,
                        onDelete = { onAction(MonthListAction.SelectionDeleteRequested) },
                        onCancel = { onAction(MonthListAction.SelectionCancelled) },
                    )
                } else {
                    BudgetBar(
                        monthLabel = formatMonthLabel(state.month),
                        budgetCents = state.budgetCents,
                        spentCents = state.totals.expenseCents,
                        previousBudgetCents = state.previousBudgetCents,
                        onSaveBudget = onBudgetSave,
                        onClearBudget = onBudgetClear,
                        onUsePreviousBudget = onBudgetUsePrevious,
                    )
                }
            }
        }
    }

    val pendingDeleteCount = listState.pendingDeleteIds.size
    if (pendingDeleteCount > 0) {
        DeleteConfirmDialog(
            message = if (pendingDeleteCount == 1) {
                "删除后无法恢复。"
            } else {
                "将删除选中的 $pendingDeleteCount 笔账目，删除后无法恢复。"
            },
            onConfirm = { onAction(MonthListAction.DeleteConfirmed) },
            onDismiss = { onAction(MonthListAction.DeleteDismissed) },
        )
    }

    if (showMonthPicker) {
        MonthPickerDialog(
            current = state.month,
            thisMonth = YearMonth.now(),
            onSelect = {
                onMonthSelect(it)
                showMonthPicker = false
            },
            onDismiss = { showMonthPicker = false },
        )
    }
}

@Composable
private fun ReportEntryGlyph(color: Color) {
    Canvas(modifier = Modifier.size(22.dp.scaled())) {
        val barWidth = size.width * 0.18f
        val gap = size.width * 0.14f
        val baseline = size.height * 0.84f
        listOf(0.42f, 0.70f, 0.54f).forEachIndexed { index, heightFraction ->
            val height = size.height * heightFraction
            drawRoundRect(
                color = color,
                topLeft = Offset(
                    x = barWidth + index * (barWidth + gap),
                    y = baseline - height,
                ),
                size = Size(barWidth, height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f),
            )
        }
        drawLine(
            color = color,
            start = Offset(0f, baseline),
            end = Offset(size.width, baseline),
            strokeWidth = 2.dp.toPx(),
        )
    }
}

/**
 * 顶部栏：月份胶囊居中，两侧是上 / 下月快捷箭头，设置固定在左侧。
 *
 * 用 statusBarsPadding() 避让系统状态栏，否则顶栏内容会与状态栏（时间、电量）重叠。
 */
@Composable
private fun HomeTopBar(
    month: String,
    onMonthClick: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onBackgroundTap: () -> Unit,
    onReportClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp.scaled())
                // 顶栏空白处也算「列表以外」：点一下收回展开的行
                .pointerInput(Unit) {
                    detectTapGestures { onBackgroundTap() }
                }
                // 标题区不参与抽屉的横拖：右滑在这里不该打开设置（内容区照旧由行上的判定负责）
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ -> change.consume() }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(
                        onClickLabel = "设置",
                        role = Role.Button,
                        onClick = onSettingsClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "⩸", style = MaterialTheme.typography.titleLarge)
            }
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonthStepButton(label = "‹", description = "上个月", onClick = onPreviousMonth)
                // 月份整体是胶囊按钮，点开是年份 + 月份选择器
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .clickable(
                            onClickLabel = "选择月份",
                            role = Role.Button,
                            onClick = onMonthClick,
                        )
                        .padding(horizontal = 8.dp, vertical = 8.dp.scaled()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = month,
                        style = MaterialTheme.typography.titleMedium.tabularFigures(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(6.dp.scaled()))
                    Text(
                        text = "▾",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalAppColors.current.secondaryText,
                    )
                }
                MonthStepButton(label = "›", description = "下个月", onClick = onNextMonth)
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(
                        onClickLabel = "统计报表",
                        role = Role.Button,
                        onClick = onReportClick,
                    )
                    .semantics { contentDescription = "统计报表" },
                contentAlignment = Alignment.Center,
            ) {
                ReportEntryGlyph(color = MaterialTheme.colorScheme.onSurface)
            }
        }
        HorizontalDivider()
    }
}

/** 月份快捷切换箭头。 */
@Composable
private fun MonthStepButton(
    label: String,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                onClickLabel = description,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = LocalAppColors.current.secondaryText,
        )
    }
}

/**
 * 月度收支合计：收入、支出各占一行（不并排）。
 */
@Composable
private fun MonthSummary(totals: MonthTotals) {
    val appColors = LocalAppColors.current
    Column(
        modifier = Modifier.padding(
            start = 24.dp,
            end = 24.dp,
            top = 10.dp.scaled(),
            bottom = 6.dp.scaled(),
        ),
    ) {
        SummaryLine(label = "收入", value = totals.incomeText(), color = appColors.income)
        SummaryLine(label = "支出", value = totals.expenseText(), color = appColors.expense)
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    color: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 1.dp.scaled()),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LocalAppColors.current.secondaryText,
        )
        Spacer(modifier = Modifier.width(10.dp.scaled()))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.tabularFigures(),
            fontWeight = FontWeight.Medium,
            color = color,
        )
    }
}

@Composable
private fun EntryList(
    rows: List<EntryRow>,
    today: LocalDate,
    selectedIds: Set<Long>,
    openedRowId: Long,
    onAction: (MonthListAction) -> Unit,
) {
    val selectionMode = selectedIds.isNotEmpty()
    // 同一天只显示一次日期：分组标题写日期，组内条目的日期列留空但保持对齐
    val groups = remember(rows) { groupEntriesByDate(rows) }
    val listState = rememberLazyListState()

    // 一滚动就等于离开了那一行：把展开的删除收回去
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) onAction(MonthListAction.Dismissed)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 10.dp.scaled()),
    ) {
        groups.forEach { group ->
            item(key = "date-${group.date}") {
                val label = formatDateHeaderLabel(group.date, today)
                DateGroupHeader(label = if (group.date > today) "$label · 未发生" else label)
            }
            items(items = group.rows, key = { it.id }) { row ->
                EntryRowItem(
                    row = row,
                    isOpen = row.id == openedRowId,
                    isSelectionMode = selectionMode,
                    isSelected = row.id in selectedIds,
                    onClick = { onAction(MonthListAction.RowTapped(row.id)) },
                    onLongPress = { onAction(MonthListAction.RowLongPressed(row.id)) },
                    onDelete = { onAction(MonthListAction.DeleteRequested(row.id)) },
                    onDragSettled = { offsetPx, openWidthPx ->
                        onAction(MonthListAction.RowDragSettled(row.id, offsetPx, openWidthPx))
                    },
                    onSwipeRight = { distancePx, thresholdPx ->
                        onAction(MonthListAction.RowSwipeRight(distancePx, thresholdPx))
                    },
                )
            }
        }
    }
}

/** 日期分组标题：「09-18 今天」这样的相对日期；行与行之间的细横线由条目自己画。 */
@Composable
private fun DateGroupHeader(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.tabularFigures(),
        color = LocalAppColors.current.secondaryText,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp.scaled(), bottom = 2.dp.scaled()),
    )
}

/**
 * 一行账目：分类图标 + 分类 / 描述 + 带符号金额。
 *
 * - 左滑露出「删除」（把行内容左移，动作按钮在右侧底层）
 * - 长按进入多选态，右侧出现选择按钮，行内容跟着左移让位
 * - 日期已经在分组标题里，行内只留占位宽度，保证分类文字对齐
 *
 * 多选态下不响应左滑，避免两种手势打架。
 */
@Composable
private fun EntryRowItem(
    row: EntryRow,
    isOpen: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onDelete: () -> Unit,
    /** 拖动结束：把落点交给月度列表交互 module，由它判定该展开还是收回 */
    onDragSettled: (offsetPx: Float, openWidthPx: Float) -> Unit,
    /** 从原位右滑：把累计距离与阈值交给 module，由它判定要不要打开设置 */
    onSwipeRight: (distancePx: Float, thresholdPx: Float) -> Unit,
) {
    val appColors = LocalAppColors.current
    val actionWidth = ACTION_WIDTH.scaled()
    // 左滑只露出一个「删除」块，可滑动的距离就是它的宽度
    val actionsWidthPx = with(LocalDensity.current) { actionWidth.toPx() }
    val offset = remember { Animatable(0f) }
    var rightDragDistance by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val rightSwipeThresholdPx = with(LocalDensity.current) { RIGHT_SWIPE_THRESHOLD.toPx() }
    // 拖动回调挂在 key 只有 isSelectionMode 的 pointerInput 上，用最新值避免读到旧状态
    val currentIsOpen by rememberUpdatedState(isOpen)

    // 状态说这一行该展开 / 该收回、或进入选择态时，把它挪到位
    LaunchedEffect(isOpen, isSelectionMode) {
        offset.animateTo(if (isOpen && !isSelectionMode) -actionsWidthPx else 0f)
    }

    Box(modifier = Modifier.fillMaxWidth().clipToBounds()) {
        // 底层：左滑后露出的删除动作（编辑直接点单元格进入，不再重复放一个按钮）
        Row(
            modifier = Modifier.matchParentSize().then(
                if (!isOpen || isSelectionMode) Modifier.clearAndSetSemantics {} else Modifier,
            ),
            horizontalArrangement = Arrangement.End,
        ) {
            SwipeActionButton(
                label = "删除",
                background = appColors.deleteAction,
                width = actionWidth,
                onClick = onDelete,
            )
        }

        // 上层：账目内容 + 底部分隔线，左滑时整体左移
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(isSelectionMode) {
                    if (isSelectionMode) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { rightDragDistance = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            if (dragAmount > 0f && offset.value == 0f) {
                                // 从原位右滑：累计到阈值就交给 module 去开设置
                                rightDragDistance += dragAmount
                            } else {
                                rightDragDistance = 0f
                                scope.launch {
                                    offset.snapTo(
                                        (offset.value + dragAmount).coerceIn(-actionsWidthPx, 0f),
                                    )
                                }
                            }
                        },
                        onDragEnd = {
                            val distance = rightDragDistance
                            val landed = offset.value
                            rightDragDistance = 0f
                            if (distance >= rightSwipeThresholdPx) {
                                scope.launch { offset.snapTo(0f) }
                                onSwipeRight(distance, rightSwipeThresholdPx)
                            } else {
                                // 展开还是收回由 module 说了算
                                onDragSettled(landed, actionsWidthPx)
                                // 状态没变时（例如半开残留）这里按当前状态自己归位
                                scope.launch {
                                    offset.animateTo(
                                        if (currentIsOpen && !isSelectionMode) -actionsWidthPx else 0f,
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            rightDragDistance = 0f
                            onDragSettled(offset.value, actionsWidthPx)
                            scope.launch {
                                offset.animateTo(
                                    if (currentIsOpen && !isSelectionMode) -actionsWidthPx else 0f,
                                )
                            }
                        },
                    )
                }
                .pointerInput(isSelectionMode, isOpen) {
                    detectTapGestures(
                        onTap = {
                            // 点展开的那一行收回、点其它行打开账目，都由月度列表交互 module 判定
                            onClick()
                        },
                        onLongPress = {
                            if (isSelectionMode) onClick() else onLongPress()
                        },
                    )
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp.scaled()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 分组标题已经显示日期，这里留出同样的宽度保证分类对齐
                Spacer(modifier = Modifier.width(DATE_COLUMN_WIDTH.scaled()))
                CategoryIcon(categoryName = row.categoryName)
                Spacer(modifier = Modifier.width(10.dp.scaled()))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = row.categoryName, style = MaterialTheme.typography.bodyLarge)
                    if (row.note.isNotBlank()) {
                        Text(
                            text = row.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = appColors.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp.scaled()))
                Text(
                    text = row.signedAmountText(),
                    style = MaterialTheme.typography.titleMedium.tabularFigures(),
                    fontWeight = FontWeight.SemiBold,
                    color = row.type.amountColor(appColors),
                )
                if (isSelectionMode) {
                    Spacer(modifier = Modifier.width(12.dp.scaled()))
                    SelectionIndicator(selected = isSelected)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun SwipeActionButton(
    label: String,
    background: Color,
    width: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(width)
            .padding(vertical = 6.dp.scaled()),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(background)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun SelectionIndicator(selected: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(24.dp.scaled())
            .clip(CircleShape)
            .background(if (selected) accent else Color.Transparent)
            .border(
                width = 2.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outline,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Text(
                text = "✓",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

/** 多选态下的底部操作条，占用原本给预算/规划预留的位置。 */
@Composable
private fun SelectionActionBar(
    count: Int,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    val appColors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp.scaled()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "已选 $count 项",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp.scaled()),
            )
            TextButton(onClick = onCancel) { Text("取消") }
            Spacer(modifier = Modifier.width(8.dp.scaled()))
            Button(
                onClick = onDelete,
                colors = ButtonDefaults.buttonColors(containerColor = appColors.deleteAction),
            ) {
                Text(text = "删除", color = Color.White)
            }
        }
    }
}

/**
 * 删除二次确认。
 *
 * 按 plan.md：标题「确定删除吗？」，主体内容居中，「取消」与「删除」分居左右两侧。
 */
@Composable
private fun DeleteConfirmDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "确定删除吗？",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Text(
                text = message,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("取消") }
                TextButton(onClick = onConfirm) {
                    Text(text = "删除", color = MaterialTheme.colorScheme.error)
                }
            }
        },
    )
}

@Composable
private fun MonthPickerDialog(
    current: YearMonth,
    thisMonth: YearMonth,
    onSelect: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
) {
    var year by remember(current.year) { mutableIntStateOf(current.year) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "选择月份",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 年份用左右箭头切换，月份用 3 列网格；不引入日期轮盘组件
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    YearStepButton(label = "‹", onClick = { year -= 1 })
                    Text(
                        text = "$year",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    YearStepButton(label = "›", onClick = { year += 1 })
                }
                Spacer(modifier = Modifier.height(8.dp.scaled()))
                (1..MONTHS_IN_YEAR).chunked(MONTH_GRID_COLUMNS).forEach { rowMonths ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        rowMonths.forEach { monthValue ->
                            MonthCell(
                                label = "${monthValue}月",
                                selected = year == current.year && monthValue == current.monthValue,
                                isThisMonth = year == thisMonth.year && monthValue == thisMonth.monthValue,
                                onClick = { onSelect(YearMonth.of(year, monthValue)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (current != thisMonth) {
                    TextButton(onClick = { onSelect(thisMonth) }) { Text("回到本月") }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}

@Composable
private fun YearStepButton(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp.scaled())
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun MonthCell(
    label: String,
    selected: Boolean,
    isThisMonth: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(4.dp.scaled())
            .height(44.dp.scaled())
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (isThisMonth) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

/**
 * 侧边设置面板（T7/T8）：v1 只放主题三态与 CSV 导出。
 */
@Composable
private fun SettingsPanel(
    themeMode: ThemeMode,
    isExporting: Boolean,
    onThemeModeSelect: (ThemeMode) -> Unit,
    onExportCsv: () -> Unit,
    onBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp.scaled(), vertical = 20.dp.scaled()),
    ) {
        Text(text = "设置", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(24.dp.scaled()))
        Text(
            text = "主题",
            style = MaterialTheme.typography.labelLarge,
            color = LocalAppColors.current.secondaryText,
        )
        Spacer(modifier = Modifier.height(8.dp.scaled()))
        ThemeModeOption(
            label = "随系统",
            description = "跟随手机的深浅色设置",
            mode = ThemeMode.SYSTEM,
            selected = themeMode == ThemeMode.SYSTEM,
            onSelect = onThemeModeSelect,
        )
        ThemeModeOption(
            label = "浅色",
            description = "始终使用浅色界面",
            mode = ThemeMode.LIGHT,
            selected = themeMode == ThemeMode.LIGHT,
            onSelect = onThemeModeSelect,
        )
        ThemeModeOption(
            label = "深色",
            description = "始终使用深色界面",
            mode = ThemeMode.DARK,
            selected = themeMode == ThemeMode.DARK,
            onSelect = onThemeModeSelect,
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp.scaled()))
        Text(
            text = "数据",
            style = MaterialTheme.typography.labelLarge,
            color = LocalAppColors.current.secondaryText,
        )
        Spacer(modifier = Modifier.height(8.dp.scaled()))
        Text(
            text = "导出全部账目为 CSV，包含日期、类型、分类、描述、金额；导出后可直接分享或保存。",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalAppColors.current.secondaryText,
        )
        Spacer(modifier = Modifier.height(16.dp.scaled()))
        Button(
            onClick = onExportCsv,
            enabled = !isExporting,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = if (isExporting) "正在导出…" else "导出 CSV")
        }
        Spacer(modifier = Modifier.height(12.dp.scaled()))
        Text(
            "账本备份包含账目、分类、标签和预算。请妥善保管明文备份文件。",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalAppColors.current.secondaryText,
        )
        TextButton(onClick = onBackup) { Text("备份账本") }
        TextButton(onClick = onRestoreBackup) { Text("恢复账本") }
    }
}

@Composable
private fun ThemeModeOption(
    label: String,
    description: String,
    mode: ThemeMode,
    selected: Boolean,
    onSelect: (ThemeMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSelect(mode) }
            .padding(vertical = 6.dp.scaled()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = { onSelect(mode) },
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.secondaryText,
            )
        }
    }
}

@Composable
private fun EmptyHint(monthLabel: String) {
    Text(
        text = "$monthLabel 还没有账目，点右下角「＋」记一笔",
        style = MaterialTheme.typography.bodyMedium,
        color = LocalAppColors.current.secondaryText,
        modifier = Modifier.padding(top = 24.dp.scaled()),
    )
}

/** 首帧直接显示主页骨架，不用人为延时或开屏动画遮挡数据库读取。 */
@Composable
private fun LoadingSkeleton() {
    Column(modifier = Modifier.padding(top = 16.dp.scaled())) {
        Text(
            text = "勤开源，俭节流",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "正在整理本月账目…",
            style = MaterialTheme.typography.bodySmall,
            color = LocalAppColors.current.secondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp.scaled(), bottom = 8.dp.scaled()),
        )
        repeat(3) { index ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp.scaled()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp.scaled())
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Spacer(modifier = Modifier.width(12.dp.scaled()))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (index % 2 == 0) 0.42f else 0.58f)
                            .height(14.dp.scaled())
                            .clip(RoundedCornerShape(7.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Spacer(modifier = Modifier.height(7.dp.scaled()))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.28f)
                            .height(10.dp.scaled())
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                    )
                }
                Box(
                    modifier = Modifier
                        .width(72.dp.scaled())
                        .height(16.dp.scaled())
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

private fun EntryType.amountColor(appColors: AppColors): Color = when (this) {
    EntryType.INCOME -> appColors.income
    EntryType.EXPENSE -> appColors.expense
}

/** 侧边设置面板宽度。 */
private val SETTINGS_DRAWER_WIDTH = 300.dp

/** 左滑露出的删除按钮宽度：只放一个按钮，做窄一点，避免一整块大红影响观感。 */
private val ACTION_WIDTH = 56.dp

/** 日期列宽度：日期移到分组标题后，组内条目用这个宽度占位，保证分类左对齐。 */
private val DATE_COLUMN_WIDTH = 52.dp

/** 内容区从原位右滑打开设置的触发距离（标题区不参与）。 */
private val RIGHT_SWIPE_THRESHOLD = 72.dp

private const val MONTHS_IN_YEAR = 12
private const val MONTH_GRID_COLUMNS = 3

@Preview(showBackground = true)
@Composable
private fun HomeContentPreview() {
    SimpleAccountingTheme {
        HomeContent(
            state = HomeUiState(
                month = YearMonth.of(2026, 9),
                totals = MonthTotals(incomeCents = 800_000L, expenseCents = 12_345L),
                rows = listOf(
                    EntryRow(
                        id = 3L,
                        date = LocalDate.of(2026, 9, 11),
                        categoryName = "吃饭",
                        note = "午饭",
                        type = EntryType.EXPENSE,
                        amountCents = 3_200L,
                    ),
                    EntryRow(
                        id = 2L,
                        date = LocalDate.of(2026, 9, 10),
                        categoryName = "交通",
                        note = "地铁",
                        type = EntryType.EXPENSE,
                        amountCents = 600L,
                    ),
                    EntryRow(
                        id = 1L,
                        date = LocalDate.of(2026, 9, 1),
                        categoryName = "其它",
                        note = "工资",
                        type = EntryType.INCOME,
                        amountCents = 800_000L,
                    ),
                ),
                budgetCents = 300_000L,
                previousBudgetCents = 280_000L,
            ),
            listState = MonthListState(),
            themeMode = ThemeMode.SYSTEM,
            isExporting = false,
            drawerState = rememberDrawerState(DrawerValue.Closed),
            onAction = {},
            onBudgetSave = {},
            onBudgetClear = {},
            onBudgetUsePrevious = {},
            onThemeModeSelect = {},
            onExportCsv = {},
            onBackup = {},
            onRestoreBackup = {},
            onAddClick = {},
            onReportClick = {},
            onMonthSelect = {},
        )
    }
}
