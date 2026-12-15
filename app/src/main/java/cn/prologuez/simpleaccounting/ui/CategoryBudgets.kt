package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.budgetLevelOf
import cn.prologuez.simpleaccounting.domain.budgetUsedFraction
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors

@Composable
internal fun BudgetGuidance(state: HomeUiState) {
    val pace = state.pace
    val colors = MaterialTheme.colorScheme
    if (pace.elapsed == 0) {
        Text("未来月份 · 可提前设置预算", Modifier.padding(bottom = 12.dp))
        return
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        pace.dailyAvailable?.let {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("明日起日均可用", style = MaterialTheme.typography.bodySmall)
                Text("¥${Money.formatCents(it)}", style = MaterialTheme.typography.titleLarge)
            }
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("日均预算用量", style = MaterialTheme.typography.bodySmall)
            Text("¥${Money.formatCents(requireNotNull(pace.dailyAverage))}", style = MaterialTheme.typography.titleLarge)
        }
    }
    pace.projectedSpend?.let { estimate ->
        val difference = estimate - state.budgetCents
        val warning = state.hasBudget && difference > 0
        val message = when {
            !state.hasBudget -> ""
            warning -> "预计超支 ¥${Money.formatCents(difference)}"
            difference == 0L -> "预计正好用完"
            else -> "预计剩余 ¥${Money.formatCents(difference)}"
        }
        Surface(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (warning) LocalAppColors.current.budgetLowBar.copy(alpha = .16f) else colors.primaryContainer,
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text("按当前日均，月底预计用量 ¥${Money.formatCents(estimate)}",
                    style = MaterialTheme.typography.bodyMedium)
                if (message.isNotEmpty()) {
                    Text(message, fontWeight = FontWeight.SemiBold,
                        color = if (warning) LocalAppColors.current.budgetOverspent else colors.primary)
                }
            }
        }
    }
}

@Composable
internal fun CategoryBudgets(state: HomeUiState, update: (Long, Long?) -> Unit) {
    var editing by remember { mutableStateOf<Long?>(null) }
    var details by remember { mutableStateOf<Long?>(null) }
    HorizontalDivider()
    Text("分类预算", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold)
    Text("分类限额只统计月生活费，点分类查看明细。", color = LocalAppColors.current.secondaryText,
        style = MaterialTheme.typography.bodySmall)
    state.categoryLimits.forEach { item ->
        val category = item.category
        Row(Modifier.fillMaxWidth().clickable { details = category.id }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(category.name)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(category.name + if (category.isArchived) "（已归档）" else "")
                val spent = "¥${Money.formatCents(item.spent)}"
                if (item.limit > 0) {
                    Text("$spent / ¥${Money.formatCents(item.limit)}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(5.dp))
                    BudgetProgressBar(budgetUsedFraction(item.limit, item.spent),
                        budgetBarColor(budgetLevelOf(item.limit, item.spent)))
                    if (item.spent >= item.limit) {
                        Text(budgetStatusText(item.limit - item.spent), style = MaterialTheme.typography.labelMedium,
                            color = LocalAppColors.current.budgetOverspent)
                    }
                } else {
                    Text("净支出 ${netText(item.netCents)}", style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(onClick = {
                if (category.isArchived) details = category.id else editing = category.id
            }) {
                Text(when {
                    category.isArchived -> "详情"
                    item.limit > 0 -> "修改"
                    else -> "设置"
                })
            }
        }
    }
    state.categoryLimits.find { it.category.id == editing }?.let { item ->
        BudgetEditorDialog(
            subject = item.category.name + "预算",
            monthLabel = formatMonthLabel(state.month),
            budgetCents = item.limit,
            previousBudgetCents = 0,
            onSave = { update(item.category.id, it) },
            onClear = { update(item.category.id, null) },
            onUsePreviousBudget = {},
            onDismiss = { editing = null },
        )
    }
    state.categoryLimits.find { it.category.id == details }?.let { item ->
        AlertDialog(
            onDismissRequest = { details = null },
            title = { Text("${item.category.name} · ${state.month.monthValue} 月支出", maxLines = 2) },
            text = {
                Column {
                    Text("${item.expenses.size} 笔 · 净支出 ${netText(item.netCents)}", fontWeight = FontWeight.Bold)
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(item.expenses, key = { it.id }) { entry ->
                            HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            Text("${entry.date}  ${if (entry.refundOf == null) "" else entry.note}  ${entry.signedAmountText()}")
                            if (entry.note.isNotBlank()) Text(entry.note)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { details = null }) { Text("完成") } },
            dismissButton = {
                TextButton(onClick = {
                    details = null
                    if (item.category.isArchived) update(item.category.id, null) else editing = item.category.id
                }) {
                    Text(if (item.category.isArchived) "清除预算" else "设置预算")
                }
            },
        )
    }
}
