package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.data.local.dao.EntryDao
import cn.prologuez.simpleaccounting.data.toRecords
import cn.prologuez.simpleaccounting.domain.*
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun LivingCostCard(month: YearMonth) {
    val dao = LocalPlanDao.current ?: return
    val scenes by remember(month, dao) { dao.observeScenes(month.toString()) }.collectAsState(null)
    val entries by remember(month, dao) {
        dao.observeBetween(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())
    }.collectAsState(null)
    val cost = livingCost(month, LocalDate.now(), scenes ?: return, entries?.toRecords() ?: return)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("正常生活日均支出", style = MaterialTheme.typography.titleMedium)
            if (cost == null) Text("暂无正常生活日") else {
                Text("${netText(cost.daily)} · 已过 ${cost.days} 天")
                Text("剔除已勾选排除的场景日期，按生活费净额折算整月约 ${netText(cost.projected)}，仅供参考")
            }
        }
    }
}

@Composable
internal fun SceneButton(plan: Plan, state: HomeUiState, old: Scene?, dao: EntryDao) {
    var open by remember { mutableStateOf(false) }
    if (old != null) {
        Text("场景 · ${LocalDate.ofEpochDay(old.start)} 至 ${LocalDate.ofEpochDay(old.end)}")
        if (old.confirmed > 0) Text("生活费 ${netText(old.original)} → ${netText(old.confirmed)} · 在场景中修改")
    }
    if (plan.archived && old == null) return
    TextButton(onClick = { open = true }) { Text(if (old == null) "开启场景" else "调整或结束场景") }
    if (!open) return
    val month = state.month
    val base = old?.takeIf { it.confirmed > 0 }?.original ?: state.budgetCents
    var from by remember { mutableStateOf(LocalDate.ofEpochDay(old?.start ?: maxOf(plan.start, month.atDay(1).toEpochDay())).toString()) }
    var to by remember { mutableStateOf(LocalDate.ofEpochDay(old?.end ?: minOf(plan.end, month.atEndOfMonth().toEpochDay())).toString()) }
    var select by remember { mutableStateOf(old?.preselect ?: true) }
    var exclude by remember { mutableStateOf(old?.exclude ?: true) }
    var adjust by remember { mutableStateOf((old?.confirmed ?: base) > 0) }
    val start = runCatching { LocalDate.parse(from).toEpochDay() }.getOrNull()
    val end = runCatching { LocalDate.parse(to).toEpochDay() }.getOrNull()
    val valid = start != null && end != null && start <= end && plan.covers(start) && plan.covers(end) &&
        start >= month.atDay(1).toEpochDay() && end <= month.atEndOfMonth().toEpochDay()
    val days = if (valid) end!! - start!! + 1 else 0
    val suggested = suggestion(base, month.lengthOfMonth(), days)
    var amount by remember(from, to, base) {
        val previous = old?.takeIf { it.start == start && it.end == end && it.confirmed > 0 }
        mutableStateOf(Money.formatCentsForInput(previous?.confirmed ?: suggested))
    }
    val cents = if (adjust) Money.parseYuanToCents(amount) else 0L
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun save(next: Scene?) {
        saving = true
        scope.launch {
            try {
                dao.changeScene(old, next)
                open = false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
                saving = false
            }
        }
    }
    val close = { if (!saving) open = false }
    AlertDialog(onDismissRequest = close, title = { Text("${plan.name} · $month") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("限专项内本月日期，跨月请分月设置。修改结束日可提前结束或延长。")
            OutlinedTextField(from, { from = it }, label = { Text("开始日期 YYYY-MM-DD") }, singleLine = true)
            OutlinedTextField(to, { to = it }, label = { Text("结束日期 YYYY-MM-DD") }, singleLine = true)
            if (!valid) Text("请检查起止日期", color = MaterialTheme.colorScheme.error)
            Option("默认使用此专项（归档后停止）", select) { select = it }
            Option("排除正常生活天数", exclude) { exclude = it }
            if (base > 0) Option("调整本月生活预算", adjust) { adjust = it }
            else Text("先设置生活费即可调整额度")
            if (valid && adjust) {
                Text("原预算 ${netText(base)} · 日均 ${netText((base + month.lengthOfMonth()/2) / month.lengthOfMonth())}")
                Text("按 $days 天调减，建议 ${netText(suggested)}")
                OutlinedTextField(amount, { amount = it }, label = { Text("确认额度（元，须大于零）") }, singleLine = true)
            } else if (!adjust && old != null && old.confirmed > 0) Text("将恢复 ${netText(base)}")
            if (old != null) TextButton(enabled = !saving, onClick = { save(null) }) {
                Text(if (old.confirmed > 0) "撤销本月场景并恢复 ${netText(base)}" else "撤销本月场景")
            }
            if (failed) Text("未保存。日期不能重叠，每月仅一个场景可调整额度，请检查后重试。", color = MaterialTheme.colorScheme.error)
        }
    }, dismissButton = { TextButton(onClick = close) { Text("取消") } }, confirmButton = {
        Button(enabled = !saving && valid && cents != null && (select || exclude || adjust), onClick = {
            save(Scene(month.toString(), plan.id, start!!, end!!, select, exclude, base, suggested, cents!!))
        }) { Text(if (old == null) "确认开启" else "确认调整") }
    })
}

@Composable
private fun Option(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Checkbox(value, change)
        Text(label)
    }
}
