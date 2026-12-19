package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.*

private val CostKind.title: String
    get() = when (this) {
        CostKind.DAILY -> "日常"
        CostKind.NON_ROUTINE -> "非日常"
        CostKind.FIXED -> "其中固定开销"
    }

@Composable
internal fun CostBreakdownCard(state: ReportUiState) {
    val groups = state.aggregate.costs
    var selected by remember(state.period, state.filters) { mutableStateOf<CostKind?>(null) }
    val period = if (state.period.type == ReportPeriodType.YEAR) "年度" else "月度"
    ReportCard("${period}消费构成", "按原支出统计 · 点按查看流水") {
        groups.forEach { group ->
            if (group.kind == CostKind.FIXED) HorizontalDivider()
            Row(Modifier.fillMaxWidth().clickable(enabled = group.entries.isNotEmpty()) {
                selected = group.kind
            }.padding(vertical = 12.dp)) {
                Text("${group.kind.title} · ${group.entries.size} 笔", Modifier.weight(1f))
                Text("¥${Money.formatCents(group.total)}", fontWeight = FontWeight.SemiBold)
            }
        }
        Text("给房租、订阅等添加“固定开销”标签。固定开销已包含在上面两项中。",
            style = MaterialTheme.typography.bodySmall)
    }
    val group = groups.find { it.kind == selected } ?: return
    val names = remember(state.categories) { state.categories.associate { it.id to it.name } }
    AlertDialog(
        onDismissRequest = { selected = null },
        title = { Text("${state.period.label} · ${group.kind.title}") },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Text("${group.entries.size} 笔 · ¥${Money.formatCents(group.total)}") }
                items(group.entries, key = { it.id }) { entry ->
                    Column {
                        Row {
                            Text(names[entry.categoryId] ?: UNKNOWN_CATEGORY_NAME, Modifier.weight(1f))
                            Text("¥${Money.formatCents(entry.amountCents)}", fontWeight = FontWeight.Bold)
                        }
                        Text("${entry.date}  ${entry.note}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { selected = null }) { Text("关闭") } },
    )
}
