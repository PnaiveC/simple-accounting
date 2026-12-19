package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.*
import kotlin.math.abs

@Composable
internal fun CategoryList(
    data: MonthlyComparison, names: Map<Long, String>, select: (Long) -> Unit, dismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(if (data.comparable) "分类变化" else "本期分类") },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                item { Text("两期均截至 ${data.insight.period.end.dayOfMonth} 日 · 点分类查看流水") }
                items(data.categories, key = { it.categoryId }) { change ->
                    Column(Modifier.fillMaxWidth().clickable { select(change.categoryId) }.padding(vertical = 14.dp)) {
                        Row {
                            Text(names[change.categoryId] ?: UNKNOWN_CATEGORY_NAME, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text(if (data.comparable) signedMoney(change.delta) else "¥${Money.formatCents(change.current.total)}")
                        }
                        Text(if (data.comparable) change.explanation() else change.current.summary(),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("关闭") } },
    )
}

internal fun CategoryChange.explanation(): String {
    val frequency = frequencyEffect ?: return if (previous.count == 0) "上期无此类支出" else "本期无此类支出"
    val average = requireNotNull(averageEffect)
    return when {
        frequency == 0L && average == 0L -> "笔数和笔均持平"
        delta == 0L -> "笔数与笔均变化相抵"
        abs(frequency) == abs(average) -> "笔数和笔均影响相同"
        abs(frequency) > abs(average) -> if (frequency > 0) "主要是笔数增加" else "主要是笔数减少"
        else -> if (average > 0) "主要是笔均上升" else "主要是笔均下降"
    }
}

private fun PurchaseGroup.summary(): String = if (average == null) "无消费" else
    "$count 笔 · ¥${Money.formatCents(total)} · 笔均 ¥${Money.formatCents(average)}"

@Composable
internal fun CategoryDetail(change: CategoryChange, name: String, comparable: Boolean, dismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(name, maxLines = 2) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (comparable) item {
                    Text("差额 ${signedMoney(change.delta)} 元 · ${change.explanation()}",
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                item { Text("本期  ${change.current.summary()}") }
                if (comparable) item { Text("上期  ${change.previous.summary()}") }
                if (comparable && change.frequencyEffect != null) item {
                    Text("按上期笔均估算，笔数变化影响 ${signedMoney(change.frequencyEffect)} 元，" +
                        "笔均变化影响 ${signedMoney(requireNotNull(change.averageEffect))} 元。笔均按记账笔数计算。",
                        style = MaterialTheme.typography.bodySmall)
                }
                periodEntries("本期", change.current)
                if (comparable) periodEntries("上期", change.previous)
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("返回") } },
    )
}

private fun LazyListScope.periodEntries(label: String, group: PurchaseGroup) {
    if (group.count == 0) return
    item {
        HorizontalDivider()
        Text("$label 流水", Modifier.padding(top = 10.dp), fontWeight = FontWeight.Bold)
        if (group.small.size >= 3) Text("小额高频 · 每笔 ≤20 元共 ${group.small.size} 笔，¥${Money.formatCents(group.small.sumOf { it.amountCents })}")
        if (group.nonRoutine.isNotEmpty()) Text("非日常 ${group.nonRoutine.size} 笔，¥${Money.formatCents(group.nonRoutine.sumOf { it.amountCents })}")
    }
    items(group.entries, key = { it.id }) { entry ->
        Column {
            Row {
                Text(entry.date.toString(), Modifier.weight(1f))
                Text("¥${Money.formatCents(entry.amountCents)}")
            }
            val caption = listOfNotNull("非日常".takeIf { entry.isOneTimeExpense }, entry.note.takeIf { it.isNotBlank() })
            if (caption.isNotEmpty()) Text(caption.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        }
    }
}
