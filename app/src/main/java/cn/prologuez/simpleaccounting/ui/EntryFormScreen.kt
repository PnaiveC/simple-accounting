package cn.prologuez.simpleaccounting.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.CategoryOption
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.SimpleAccountingTheme
import cn.prologuez.simpleaccounting.ui.theme.scaled
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * 记一笔 / 编辑账目。
 *
 * 保存完成后调用 [onClose] 回到列表，
 * 列表与合计由数据库 Flow 自动刷新。
 */
@Composable
fun EntryFormScreen(
    viewModel: EntryFormViewModel,
    onClose: () -> Unit,
    onReturn: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()

    // 「保存完成了」是一次性事件：收到一次就关表单（见 EntryFormViewModel.finished）
    LaunchedEffect(Unit) {
        viewModel.finished.collect { onClose() }
    }
    val closeIfIdle = { if (!state.isSaving) onClose() }
    BackHandler(onBack = closeIfIdle)

    EntryFormContent(
        state = state,
        onKey = viewModel::onKey,
        onTypeChange = viewModel::onTypeChange,
        onCategorySelect = viewModel::onCategorySelect,
        onTagToggle = viewModel::onTagToggle,
        onOneTimeExpenseChange = viewModel::onOneTimeExpenseChange,
        onPlan = viewModel::selectPlan,
        onNoteChange = viewModel::onNoteChange,
        onDateChange = viewModel::onDateChange,
        onToday = viewModel::onToday,
        onAddCategory = viewModel::onAddCategory,
        onDeleteCategory = viewModel::onDeleteCategory,
        onCategoryErrorClear = viewModel::onCategoryErrorClear,
        onAddTag = viewModel::onAddTag,
        onArchiveTag = viewModel::onArchiveTag,
        onTagErrorClear = viewModel::onTagErrorClear,
        onSave = viewModel::onSave,
        onClose = closeIfIdle,
        onReturn = onReturn,
        modifier = modifier,
    )
}

@Composable
private fun EntryFormContent(
    state: EntryFormUiState,
    onKey: (KeypadKey) -> Unit,
    onTypeChange: (EntryType) -> Unit,
    onCategorySelect: (Long) -> Unit,
    onTagToggle: (Long) -> Unit,
    onOneTimeExpenseChange: (Boolean) -> Unit,
    onPlan: (Long) -> Unit = {},
    onNoteChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onToday: () -> Unit,
    onAddCategory: (String) -> Unit,
    onDeleteCategory: (Long) -> Unit,
    onCategoryErrorClear: () -> Unit,
    onAddTag: (String) -> Unit,
    onArchiveTag: (Long) -> Unit,
    onTagErrorClear: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    onReturn: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var showTagManager by remember { mutableStateOf(false) }
    val height = LocalConfiguration.current.screenHeightDp
    val fontScale = LocalDensity.current.fontScale
    var keypadOpen by rememberSaveable(height, fontScale) { mutableStateOf(showKeypadInitially(height, fontScale)) }
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
            FormTopBar(
                title = if (state.isEditing) "编辑账目" else "记一笔",
                canSave = state.canSave,
                showSave = isImeVisible || !keypadOpen,
                onCollapse = { keypadOpen = false },
                onClose = onClose,
                onSave = onSave,
            )
            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            // 字段区可滚动：字体放大时不会把内容挤出屏幕
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp.scaled()),
            ) {
                if (state.isEditing && state.type == EntryType.EXPENSE && !state.isLoading) {
                    TextButton(onClick = onReturn, enabled = !state.isSaving) { Text("退款 / 报销 / 垫付收回 ›") }
                }
                AmountSection(state, onTypeChange, onOneTimeExpenseChange)
                if (state.type == EntryType.EXPENSE && state.planId > 0) PlanWarning(state)
                CategorySection(
                    state = state,
                    onCategorySelect = onCategorySelect,
                    onManageClick = { showCategoryManager = true },
                )
                OutlinedTextField(
                    value = state.note,
                    onValueChange = onNoteChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp.scaled()),
                    singleLine = false,
                    placeholder = { Text("备注") },
                )

                if (state.date > state.today) {
                    Text("未来日期的旧账目暂不计入汇总，请修正日期", color = MaterialTheme.colorScheme.error)
                }
                FlowRow(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Text(if (state.date == state.today) "今天" else formatFullDateLabel(state.date))
                    }
                    OutlinedButton(onClick = { showTags = true }) {
                        Text(if (state.selectedTagIds.isEmpty()) "标签" else "标签 · ${state.selectedTagIds.size}")
                    }
                    if (state.type == EntryType.EXPENSE && !state.isLoading) {
                        PlanPicker(state.planId, state.date) { onPlan(requireNotNull(it)) }
                    }
                    // 看历史月份记账时日期会落在那个月，用「切回今天」一键切回
                    if (state.date != state.today) {
                        Spacer(modifier = Modifier.width(8.dp.scaled()))
                        TextButton(onClick = onToday) { Text("切回今天") }
                    }
                }

                if (state.selectedTagIds.isNotEmpty()) {
                    Text(state.tags.filter { it.id in state.selectedTagIds }.joinToString(" · ") { it.displayName },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (state.isEditing && state.createdAtMillis != null) {
                    HorizontalDivider(modifier = Modifier.padding(top = 20.dp.scaled()))
                    Spacer(modifier = Modifier.height(12.dp.scaled()))
                    TimestampLine(
                        label = "添加时间",
                        value = formatEntryTime(state.createdAtMillis),
                    )
                    TimestampLine(
                        label = "最后更新",
                        value = formatEntryTime(state.updatedAtMillis ?: state.createdAtMillis),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp.scaled()))
            }

            // 表单固定在底部，需要避让手势导航条
            if (!isImeVisible && !keypadOpen) {
                TextButton(onClick = { keypadOpen = true }, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                    Text("展开数字键盘")
                }
            } else if (!isImeVisible) {
                AmountKeypad(
                    keyHeight = if (height < 700) 46.dp else 52.dp,
                    onKey = onKey,
                    innerModifier = Modifier.navigationBarsPadding(),
                    onSave = onSave,
                    canSave = state.canSave,
                )
            }
        }
    }

    if (showDatePicker) {
        DatePickerModal(
            initial = state.date,
            latest = state.today,
            onDismiss = { showDatePicker = false },
            onSelect = onDateChange,
        )
    }

    if (showCategoryManager) {
        CategoryManagerDialog(
            type = state.type,
            categories = state.categories.filterNot { it.isArchived },
            selectedCategoryId = state.selectedCategoryId,
            error = state.categoryError,
            onAdd = onAddCategory,
            onDelete = onDeleteCategory,
            onErrorClear = onCategoryErrorClear,
            onDismiss = {
                showCategoryManager = false
                onCategoryErrorClear()
            },
        )
    }

    if (showTags && !showTagManager) {
        AlertDialog(
            onDismissRequest = { showTags = false },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TagSection(state, onTagToggle) { showTagManager = true }
                }
            },
            confirmButton = { TextButton(onClick = { showTags = false }) { Text("完成") } },
        )
    }
    if (showTagManager) {
        TagManagerDialog(
            tags = state.tags.filterNot { it.isArchived },
            error = state.tagError,
            onAdd = onAddTag,
            onArchive = onArchiveTag,
            onErrorClear = onTagErrorClear,
            onDismiss = {
                showTagManager = false
                onTagErrorClear()
            },
        )
    }
}

/**
 * 顶部栏：左侧取消、中间标题、右侧保存，避让系统状态栏。
 */
@Composable
private fun FormTopBar(
    showSave: Boolean,
    onCollapse: () -> Unit,
    title: String,
    canSave: Boolean,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp.scaled()),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.align(Alignment.Center),
            )
            TextButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Text("取消", color = LocalAppColors.current.secondaryText)
            }
            if (showSave) TextButton(
                onClick = onSave,
                enabled = canSave,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Text("保存")
            } else TextButton(onClick = onCollapse, modifier = Modifier.align(Alignment.CenterEnd)) {
                Text("收起键盘")
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun AmountSection(
    state: EntryFormUiState,
    onTypeChange: (EntryType) -> Unit,
    onOneTimeExpenseChange: (Boolean) -> Unit,
) {
    val appColors = LocalAppColors.current
    val amountColor = when (state.type) {
        EntryType.INCOME -> appColors.income
        EntryType.EXPENSE -> appColors.expense
    }

    Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp.scaled())) {
        TypeSwitcher(type = state.type, onTypeChange = onTypeChange)
        FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            if (state.type == EntryType.EXPENSE && !state.isLoading) {
                FilterChip(
                    selected = state.isOneTimeExpense,
                    onClick = { onOneTimeExpenseChange(!state.isOneTimeExpense) },
                    label = { Text("非日常支出") },
                    enabled = !state.isSaving,
                )
            }
            Text("¥ ${state.amountText}", Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End,
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = amountColor)
        }
        val amountError = state.amountError
        if (amountError != null) {
            Text(
                text = amountError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp.scaled()),
            )
        }
    }
}

/** 收支切换：支出 / 收入。 */
@Composable
private fun TypeSwitcher(
    type: EntryType,
    onTypeChange: (EntryType) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp.scaled()),
    ) {
        TypeSegment(
            label = "支出",
            value = EntryType.EXPENSE,
            selected = type,
            onTypeChange = onTypeChange,
            modifier = Modifier.weight(1f),
        )
        TypeSegment(
            label = "收入",
            value = EntryType.INCOME,
            selected = type,
            onTypeChange = onTypeChange,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TypeSegment(
    label: String,
    value: EntryType,
    selected: EntryType,
    onTypeChange: (EntryType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appColors = LocalAppColors.current
    val isSelected = value == selected
    val selectedColor = when (value) {
        EntryType.INCOME -> appColors.income
        EntryType.EXPENSE -> appColors.expense
    }

    Box(
        modifier = modifier
            .height(40.dp.scaled())
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) selectedColor else Color.Transparent)
            .clickable { onTypeChange(value) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.surface else appColors.secondaryText,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySection(
    state: EntryFormUiState,
    onCategorySelect: (Long) -> Unit,
    onManageClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp.scaled())) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel(text = "分类", modifier = Modifier.weight(1f))
            TextButton(onClick = onManageClick) { Text("管理") }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = 4,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.categories.forEach { option ->
                val selected = option.id == state.selectedCategoryId
                val shape = RoundedCornerShape(14.dp)
                val colors = MaterialTheme.colorScheme
                Column(
                    Modifier.fillMaxWidth(.23f).clip(shape)
                        .background(if (selected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = .5f))
                        .border(1.dp, if (selected) colors.primary else Color.Transparent, shape)
                        .clickable { onCategorySelect(option.id) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CategoryIcon(option.name)
                    Text(option.displayName, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagSection(
    state: EntryFormUiState,
    onTagToggle: (Long) -> Unit,
    onManageClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp.scaled())) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel(text = "标签（可多选）", modifier = Modifier.weight(1f))
            TextButton(onClick = onManageClick) { Text("管理") }
        }
        if (state.tags.isEmpty()) {
            Text(
                text = "还没有标签，可在「管理」里新建。",
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.secondaryText,
                modifier = Modifier.padding(top = 4.dp.scaled()),
            )
        } else {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp.scaled()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp.scaled()),
            ) {
                state.tags.forEach { option ->
                    TagChip(
                        option = option,
                        selected = option.id in state.selectedTagIds,
                        onClick = { onTagToggle(option.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TagChip(
    option: cn.prologuez.simpleaccounting.domain.TagOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(34.dp.scaled())
            .clip(RoundedCornerShape(17.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
            )
            .border(
                width = 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(17.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp.scaled()),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (selected) "✓ ${option.displayName}" else option.displayName,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@Composable
private fun TagManagerDialog(
    tags: List<cn.prologuez.simpleaccounting.domain.TagOption>,
    error: String?,
    onAdd: (String) -> Unit,
    onArchive: (Long) -> Unit,
    onErrorClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    var pendingAddName by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<cn.prologuez.simpleaccounting.domain.TagOption?>(null) }

    LaunchedEffect(tags, pendingAddName) {
        val pending = pendingAddName ?: return@LaunchedEffect
        if (tags.any { it.name == pending }) {
            newName = ""
            pendingAddName = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("管理标签") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = {
                        newName = it
                        if (error != null) onErrorClear()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("新标签名称") },
                    trailingIcon = {
                        TextButton(
                            onClick = {
                                pendingAddName = newName.trim()
                                onAdd(newName)
                            },
                            enabled = newName.isNotBlank(),
                        ) {
                            Text("添加")
                        }
                    },
                )
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp.scaled()),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp.scaled()))
                if (tags.isEmpty()) {
                    Text(
                        text = "暂无标签",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalAppColors.current.secondaryText,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 320.dp.scaled())
                            .verticalScroll(rememberScrollState()),
                    ) {
                        tags.forEach { tag ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp.scaled()),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = tag.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { pendingDelete = tag }) {
                                    Text("删除", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp.scaled()))
                Text(
                    text = "删除采用归档，历史账目仍保留标签名。",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalAppColors.current.secondaryText,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        },
    )

    pendingDelete?.let { tag ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("确定删除标签吗？") },
            text = { Text("「${tag.name}」删除后将不再出现在新账目里，历史记录不受影响。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onArchive(tag.id)
                        pendingDelete = null
                    },
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun TimestampLine(
    label: String,
    value: String,
) {
    val muted = LocalAppColors.current.secondaryText.copy(alpha = 0.72f)
    Row(
        modifier = Modifier.padding(vertical = 2.dp.scaled()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = muted,
            modifier = Modifier.width(64.dp.scaled()),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = muted,
        )
    }
}

@Composable
private fun CategoryManagerDialog(
    type: EntryType,
    categories: List<CategoryOption>,
    selectedCategoryId: Long?,
    error: String?,
    onAdd: (String) -> Unit,
    onDelete: (Long) -> Unit,
    onErrorClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    var pendingAddName by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<CategoryOption?>(null) }
    val typeLabel = if (type == EntryType.EXPENSE) "支出" else "收入"

    LaunchedEffect(categories, pendingAddName) {
        val pending = pendingAddName ?: return@LaunchedEffect
        if (categories.any { it.name == pending }) {
            newName = ""
            pendingAddName = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("管理${typeLabel}分类") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = {
                        newName = it
                        if (error != null) onErrorClear()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("新分类名称") },
                    trailingIcon = {
                        TextButton(
                            onClick = {
                                pendingAddName = newName.trim()
                                onAdd(newName)
                            },
                            enabled = newName.isNotBlank(),
                        ) {
                            Text("添加")
                        }
                    },
                )
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp.scaled()),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp.scaled()))
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp.scaled())
                        .verticalScroll(rememberScrollState()),
                ) {
                    categories.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp.scaled()),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = option.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (option.id == selectedCategoryId) {
                                Text(
                                    text = "当前",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalAppColors.current.secondaryText,
                                )
                            }
                            TextButton(
                                onClick = { pendingDelete = option },
                                enabled = categories.size > 1,
                            ) {
                                Text(
                                    text = "删除",
                                    color = if (categories.size > 1) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        LocalAppColors.current.secondaryText
                                    },
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
                Spacer(modifier = Modifier.height(8.dp.scaled()))
                Text(
                    text = "删除采用归档，历史账目仍保留分类名。",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalAppColors.current.secondaryText,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        },
    )

    pendingDelete?.let { option ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("确定删除分类吗？") },
            text = { Text("「${option.name}」删除后将不再出现在新账目里，历史记录不受影响。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(option.id)
                        pendingDelete = null
                    },
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = LocalAppColors.current.secondaryText,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatePickerModal(
    initial: LocalDate,
    latest: LocalDate,
    onDismiss: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = minOf(initial, latest).toEpochDay() * MILLIS_PER_DAY,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                utcTimeMillis <= latest.toEpochDay() * MILLIS_PER_DAY

            override fun isSelectableYear(year: Int): Boolean = year <= latest.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        // Material3 的日期选择器按 UTC 零点返回毫秒，这里也用 UTC 还原，避免时区串日期
                        onSelect(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    onDismiss()
                },
            ) {
                Text("确定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    ) {
        DatePicker(state = datePickerState)
    }
}

private const val MILLIS_PER_DAY = 86_400_000L

private val FULL_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd")

fun formatFullDateLabel(date: LocalDate): String = date.format(FULL_DATE_FORMAT)

@Preview(showBackground = true)
@Composable
private fun EntryFormPreview() {
    SimpleAccountingTheme {
        EntryFormContent(
            state = EntryFormUiState(
                isEditing = false,
                isLoading = false,
                type = EntryType.EXPENSE,
                amountInput = "32.5",
                note = "午饭",
                date = LocalDate.of(2026, 9, 11),
                categories = listOf(
                    CategoryOption(1L, "吃饭"),
                    CategoryOption(2L, "娱乐"),
                    CategoryOption(3L, "交通"),
                    CategoryOption(4L, "生活"),
                    CategoryOption(5L, "其它"),
                ),
                selectedCategoryId = 1L,
            ),
            onKey = {},
            onTypeChange = {},
            onCategorySelect = {},
            onTagToggle = {},
            onOneTimeExpenseChange = {},
            onNoteChange = {},
            onDateChange = {},
            onToday = {},
            onAddCategory = {},
            onDeleteCategory = {},
            onCategoryErrorClear = {},
            onAddTag = {},
            onArchiveTag = {},
            onTagErrorClear = {},
            onSave = {},
            onClose = {},
        )
    }
}
