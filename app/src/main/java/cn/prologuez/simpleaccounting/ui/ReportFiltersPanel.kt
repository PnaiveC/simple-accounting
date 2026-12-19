package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.Category
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.ReportFilters
import cn.prologuez.simpleaccounting.domain.ReportPeriodType
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.scaled
import java.time.YearMonth

@Composable
internal fun ReportFilterDialog(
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
    var planId by remember { mutableStateOf(current.planId) }
    var nature by remember { mutableStateOf(current.nonRoutine) }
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

                if (selectedType == EntryType.EXPENSE) {
                    PlanPicker(planId, null) { planId = it }
                    Text("支出性质", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChoice("全部", nature == null) { nature = null }
                        FilterChoice("日常", nature == false) { nature = false }
                        FilterChoice("非日常", nature == true) { nature = true }
                    }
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
                            planId = planId.takeIf { selectedType == EntryType.EXPENSE },
                            nonRoutine = nature.takeIf { selectedType == EntryType.EXPENSE },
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
internal fun FilterSummaryBar(
    filters: ReportFilters,
    categories: List<Category>,
) {
    val categoryNames = categories.associate { it.id to it.name }
    val planLabel = filters.planId?.let { planName(it) }
    val parts = buildList {
        planLabel?.let { add(it) }
        filters.type?.let {
            add(when (filters.nonRoutine) {
                true -> "非日常支出"
                false -> "日常支出"
                null -> if (it == EntryType.EXPENSE) "支出" else "收入"
            })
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
internal fun ReportTimePickerDialog(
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
