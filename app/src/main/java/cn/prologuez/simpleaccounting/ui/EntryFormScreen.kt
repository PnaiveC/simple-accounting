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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.EntryType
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
 * [entryId] 为 null 表示新增。保存或删除完成后调用 [onClose] 回到列表，
 * 列表与合计由数据库 Flow 自动刷新。
 */
@Composable
fun EntryFormScreen(
    viewModel: EntryFormViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.isFinished) {
        if (state.isFinished) onClose()
    }
    BackHandler(onBack = onClose)

    EntryFormContent(
        state = state,
        onKey = viewModel::onKey,
        onTypeChange = viewModel::onTypeChange,
        onCategorySelect = viewModel::onCategorySelect,
        onNoteChange = viewModel::onNoteChange,
        onDateChange = viewModel::onDateChange,
        onToday = viewModel::onToday,
        onAddCategory = viewModel::onAddCategory,
        onDeleteCategory = viewModel::onDeleteCategory,
        onCategoryErrorClear = viewModel::onCategoryErrorClear,
        onSave = viewModel::onSave,
        onClose = onClose,
        modifier = modifier,
    )
}

@Composable
private fun EntryFormContent(
    state: EntryFormUiState,
    onKey: (KeypadKey) -> Unit,
    onTypeChange: (EntryType) -> Unit,
    onCategorySelect: (Long) -> Unit,
    onNoteChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onToday: () -> Unit,
    onAddCategory: (String) -> Unit,
    onDeleteCategory: (Long) -> Unit,
    onCategoryErrorClear: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showCategoryManager by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            FormTopBar(
                title = if (state.isEditing) "编辑账目" else "记一笔",
                canSave = state.canSave,
                onClose = onClose,
                onSave = onSave,
            )

            // 字段区可滚动：字体放大时不会把内容挤出屏幕
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp.scaled()),
            ) {
                AmountSection(state = state, onTypeChange = onTypeChange)
                CategorySection(
                    state = state,
                    onCategorySelect = onCategorySelect,
                    onManageClick = { showCategoryManager = true },
                )

                SectionLabel(text = "描述", modifier = Modifier.padding(top = 16.dp.scaled()))
                OutlinedTextField(
                    value = state.note,
                    onValueChange = onNoteChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp.scaled()),
                    singleLine = false,
                    minLines = 2,
                    // placeholder = { Text("这笔钱做了什么/打算做什么呢...") },
                )

                SectionLabel(text = "日期", modifier = Modifier.padding(top = 16.dp.scaled()))
                Row(
                    modifier = Modifier.padding(top = 8.dp.scaled()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Text(text = formatFullDateLabel(state.date))
                    }
                    // 看历史月份记账时日期会落在那个月，用「切回今天」一键切回
                    if (state.date != state.today) {
                        Spacer(modifier = Modifier.width(8.dp.scaled()))
                        TextButton(onClick = onToday) { Text("切回今天") }
                    }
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

                if (state.errorMessage != null) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 16.dp.scaled()),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp.scaled()))
            }

            AmountKeypad(onKey = onKey)
        }
    }

    if (showDatePicker) {
        DatePickerModal(
            initial = state.date,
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
}

/**
 * 顶部栏：左侧取消、中间标题、右侧保存，避让系统状态栏。
 */
@Composable
private fun FormTopBar(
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
            TextButton(
                onClick = onSave,
                enabled = canSave,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Text("保存")
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun AmountSection(
    state: EntryFormUiState,
    onTypeChange: (EntryType) -> Unit,
) {
    val appColors = LocalAppColors.current
    val amountColor = when (state.type) {
        EntryType.INCOME -> appColors.income
        EntryType.EXPENSE -> appColors.expense
    }

    Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp.scaled())) {
        TypeSwitcher(type = state.type, onTypeChange = onTypeChange)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp.scaled()),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = "¥",
                style = MaterialTheme.typography.headlineSmall,
                color = appColors.secondaryText,
                modifier = Modifier.padding(bottom = 6.dp.scaled()),
            )
            Spacer(modifier = Modifier.width(6.dp.scaled()))
            Text(
                text = state.amountText,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.SemiBold,
                color = amountColor,
            )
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
            .background(if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable { onTypeChange(value) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isSelected) selectedColor else appColors.secondaryText,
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
        // FlowRow 而不是横向滚动：系统字体放大时标签换行显示，
        // 不会出现「其它」被右边缘裁掉、又看不出可以横向滑的情况
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp.scaled()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp.scaled()),
        ) {
            state.categories.forEach { option ->
                CategoryChip(
                    option = option,
                    selected = option.id == state.selectedCategoryId,
                    onClick = { onCategorySelect(option.id) },
                )
            }
        }
    }
}

@Composable
private fun CategoryChip(
    option: CategoryOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(36.dp.scaled())
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp.scaled()),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = option.displayName,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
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

/**
 * 自绘数字键盘，固定在表单底部：金额输入随时可用，不依赖系统输入法。
 *
 * 用独立底色 + 分隔线把键盘做成「停靠面板」：字体放大时上方字段区可以滚动，
 * 从视觉上也能看出内容是被面板挡住、而不是被截断。
 */
@Composable
private fun AmountKeypad(onKey: (KeypadKey) -> Unit) {
    val rows = listOf(
        listOf(KeypadKey.ONE, KeypadKey.TWO, KeypadKey.THREE),
        listOf(KeypadKey.FOUR, KeypadKey.FIVE, KeypadKey.SIX),
        listOf(KeypadKey.SEVEN, KeypadKey.EIGHT, KeypadKey.NINE),
        listOf(KeypadKey.DOT, KeypadKey.ZERO, KeypadKey.BACKSPACE),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        HorizontalDivider()
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 8.dp.scaled()),
        ) {
            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEach { key ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp.scaled())
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onKey(key) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = key.label,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerModal(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.toEpochDay() * MILLIS_PER_DAY,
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
            onNoteChange = {},
            onDateChange = {},
            onToday = {},
            onAddCategory = {},
            onDeleteCategory = {},
            onCategoryErrorClear = {},
            onSave = {},
            onClose = {},
        )
    }
}
