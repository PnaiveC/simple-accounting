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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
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
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.SimpleAccountingTheme
import cn.prologuez.simpleaccounting.ui.theme.scaled
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 表单状态：-1 表示不在记一笔界面，0 表示新建，>0 表示编辑对应 id 的账目。 */
private const val FORM_CLOSED = -1L
private const val FORM_NEW_ENTRY = 0L

/**
 * 有状态入口：当月列表与合计取自 [HomeViewModel]，数据来自本地数据库。
 *
 * 列表交互（见 plan.md）：
 * - 左滑一条 -> 右侧露出「删除」，点击账目编辑
 * - 长按一条 -> 进入多选态，行右侧出现选择按钮，页面下方出现删除操作条
 *
 * 右滑账目或点击底栏「我的」进入数据与主题设置。
 */
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as SimpleAccountingApp).container
    }
    val plans by remember(container) { container.planDao.observePlans() }.collectAsState(emptyList())
    androidx.compose.runtime.CompositionLocalProvider(LocalPlans provides plans, LocalPlanDao provides container.planDao) {
        LedgerScreen(container, modifier)
    }
}

@Composable
private fun LedgerScreen(container: cn.prologuez.simpleaccounting.di.AppContainer, modifier: Modifier) {
    val context = LocalContext.current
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
            loadScenes = container.planDao::defaults,
        ),
    )
    val themeMode by settingsViewModel.themeMode.collectAsState()
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(LedgerTab.BOOK) }

    // 表单入口是导航，不属于月度列表交互，留在这里
    var formEntryId by rememberSaveable {
        val fromReminder = (context as? android.app.Activity)?.intent?.action ==
            cn.prologuez.simpleaccounting.ADD_ENTRY
        mutableLongStateOf(if (fromReminder) FORM_NEW_ENTRY else FORM_CLOSED)
    }
    var isExporting by remember { mutableStateOf(false) }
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

    var returnId by rememberSaveable { mutableStateOf<Long?>(null) }
    returnId?.let { id ->
        ReturnDialog(container.returns, id, onDismiss = { returnId = null }, onSaved = {
            returnId = null
            Toast.makeText(context, "已按到账日期冲减支出", Toast.LENGTH_SHORT).show()
        })
    }

    fun dispatch(action: MonthListAction) {
        val transition = reduceMonthList(listState, action)
        listState = transition.state
        when (val effect = transition.effect) {
            is MonthListEffect.OpenEntry -> {
                val parent = state.rows.firstOrNull { it.id == effect.id }?.refundOf
                if (parent != null) {
                    returnId = parent
                    return
                }
                entryFormViewModel.open(targetEntryId = effect.id)
                formEntryId = effect.id
            }

            MonthListEffect.OpenSettings -> tab = LedgerTab.PROFILE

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
            onReturn = { returnId = formEntryId },
            onClose = {
                entryFormViewModel.close()
                formEntryId = FORM_CLOSED
            },
            modifier = modifier,
        )
        return
    }

    BackHandler(enabled = tab != LedgerTab.BOOK) { tab = LedgerTab.BOOK }
    if (listState.isSelectionMode) {
        BackHandler { dispatch(MonthListAction.SelectionCancelled) }
    }

    HomeContent(
        state = state,
        listState = listState,
        themeMode = themeMode,
        isExporting = isExporting,
        tab = tab,
        onTab = { tab = it },
        onAction = { dispatch(it) },
        onLimit = viewModel::updateCategoryLimit,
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
                        val csv = settingsViewModel.buildCsv(container.planDao.plans())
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
    tab: LedgerTab,
    onTab: (LedgerTab) -> Unit,
    onAction: (MonthListAction) -> Unit,
    onLimit: (Long, Long?) -> Unit,
    onBudgetSave: (Long) -> Unit,
    onBudgetClear: () -> Unit,
    onBudgetUsePrevious: () -> Unit,
    onThemeModeSelect: (ThemeMode) -> Unit,
    onExportCsv: () -> Unit,
    onBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onAddClick: () -> Unit,
    onMonthSelect: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectionMode = listState.isSelectionMode
    var showMonthPicker by remember { mutableStateOf(false) }
    fun navigate(next: LedgerTab) {
        onAction(MonthListAction.Dismissed)
        onTab(next)
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    LedgerTab.PROFILE -> SettingsPanel(
                        themeMode, isExporting, onThemeModeSelect, onExportCsv, onBackup, onRestoreBackup,
                    )
                    LedgerTab.REVIEW -> ReportScreen(
                        asOfDate = state.asOfDate,
                        onClose = { navigate(LedgerTab.BOOK) },
                    )
                    else -> Column {
                        HomeTopBar(
                            month = state.month,
                            budget = tab == LedgerTab.BUDGET,
                            onMonthClick = { showMonthPicker = true },
                            onPreviousMonth = { onMonthSelect(state.month.minusMonths(1)) },
                            onNextMonth = { onMonthSelect(state.month.plusMonths(1)) },
                        )
                        when {
                            state.isLoading -> LoadingSkeleton()
                            tab == LedgerTab.BUDGET -> key(state.month) {
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                                    PlanSection(state)
                                    BudgetBar(
                                        state = state,
                                        onSaveBudget = onBudgetSave,
                                        onClearBudget = onBudgetClear,
                                        onUsePreviousBudget = onBudgetUsePrevious,
                                    )
                                    CategoryBudgets(state, onLimit)
                                }
                            }
                            else -> key(state.month) {
                                ReminderControls(state.asOfDate.toEpochDay())
                                EntryList(
                                    state = state,
                                    selectedIds = listState.selectedIds,
                                    openedRowId = listState.openedRowId,
                                    onAction = onAction,
                                    openBudget = { navigate(LedgerTab.BUDGET) },
                                )
                            }
                        }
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
                LedgerNavigation(tab, ::navigate, onAddClick)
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
private fun HomeTopBar(
    month: YearMonth,
    budget: Boolean,
    onMonthClick: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable(onClickLabel = "选择月份", onClick = onMonthClick)) {
            Text(month.year.toString(), style = MaterialTheme.typography.labelMedium)
            Text("${month.monthValue}月${if (budget) "预算" else ""} ▾",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        MonthStepButton(label = "‹", description = "上个月", onClick = onPreviousMonth)
        MonthStepButton(label = "›", description = "下个月", onClick = onNextMonth)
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
            tab = LedgerTab.BOOK,
            onTab = {},
            onAction = {},
            onLimit = { _, _ -> },
            onBudgetSave = {},
            onBudgetClear = {},
            onBudgetUsePrevious = {},
            onThemeModeSelect = {},
            onExportCsv = {},
            onBackup = {},
            onRestoreBackup = {},
            onAddClick = {},
            onMonthSelect = {},
        )
    }
}
