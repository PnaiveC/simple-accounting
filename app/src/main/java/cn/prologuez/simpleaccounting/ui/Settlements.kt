package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.data.local.dao.EntryDao
import cn.prologuez.simpleaccounting.domain.Settlement
import cn.prologuez.simpleaccounting.domain.poolBalance
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private fun Settlement.title() = label + (if (planId > 0) " #$planId" else "") +
    " · ${LocalDate.ofEpochDay(start)} 至 ${LocalDate.ofEpochDay(end)}"

private fun Settlement.result() = "预算 ${netText(amount)} · 已用 ${netText(spent)}" +
    (if (difference < 0) " · 超支 ${netText(-difference)}" else " · 结余 ${netText(difference)}")

@Composable
internal fun PoolSummary(history: List<Settlement>) {
    OutlinedCard(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("结余池  ${netText(history.poolBalance())}", style = MaterialTheme.typography.titleLarge)
            Text("累计已确认的预算差额，可为负数，不代表实际存款。切换到已结束的月份或查看历史专项和年度预算进行结算。")
            Details("结算记录", history.size) {
                val revisions = history.groupBy { it.key }
                history.forEach { row ->
                    val versions = revisions.getValue(row.key)
                    val prior = versions.firstOrNull { it.id < row.id }
                    val date = Instant.ofEpochMilli(row.created).atZone(ZoneId.systemDefault()).toLocalDate()
                    HorizontalDivider()
                    Text(row.title(), style = MaterialTheme.typography.titleSmall)
                    Text(row.result())
                    Text("$date · " + (if (row.pooled) "入池" else "本期清零") +
                        " · 池变动 ${netText(row.contribution - (prior?.contribution ?: 0L))}" +
                        if (versions.first() == row) " · 生效中" else " · 已替代")
                }
            }
        }
    }
}

@Composable
internal fun SettlementButton(current: Settlement, history: List<Settlement>, dao: EntryDao) {
    val previous = history.firstOrNull { it.key == current.key }
    val changed = previous != null && !previous.matches(current)
    var open by remember(current, previous) { mutableStateOf(false) }
    val action = when {
        previous == null -> "结算${current.label}"
        changed -> "结果已变化 · 重新结算"
        previous.pooled -> "已入池 · 更改处理方式"
        else -> "已清零 · 更改处理方式"
    }
    TextButton(onClick = { open = true }) { Text(action) }
    if (!open) return
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var choice by remember { mutableStateOf<Boolean?>(null) }
    val close = { if (!saving) open = false }
    val delta = (if (choice == true) current.difference else 0L) - (previous?.contribution ?: 0L)
    AlertDialog(onDismissRequest = close, title = { Text("周期结算") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(current.title())
            Text(current.result(), style = MaterialTheme.typography.titleMedium)
            if (previous != null) {
                Text("上次 · ${previous.result()} · " + if (previous.pooled) "入池" else "清零")
                Text("重新确认将替代上次结果，保留历史。")
            }
            Text("清零仅放弃本期差额。两种处理都不会生成收支流水。")
            listOf(true, false).forEach { pooled ->
                FilterChip(selected = choice == pooled, onClick = { choice = pooled },
                    enabled = !saving && (changed || previous?.pooled != pooled),
                    label = { Text(if (pooled) "记入结余池" else "本期清零") })
            }
            if (choice != null) Text("池变动 ${netText(delta)} · 确认后余额 ${netText(history.poolBalance() + delta)}")
            if (error) Text("结算失败，请返回核对最新数据后重试", color = MaterialTheme.colorScheme.error)
        }
    }, dismissButton = { TextButton(onClick = close) { Text("返回") } }, confirmButton = {
        Button(enabled = !saving && choice != null, onClick = {
            saving = true
            scope.launch {
                try {
                    dao.settle(current.copy(pooled = requireNotNull(choice)), previous?.id)
                    open = false
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = true
                    saving = false
                }
            }
        }) { Text("确认结算") }
    })
}
