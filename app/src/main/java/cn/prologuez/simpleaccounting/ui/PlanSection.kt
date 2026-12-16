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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val LocalPlans = compositionLocalOf { emptyList<Plan>() }
internal val LocalPlanDao = compositionLocalOf<EntryDao?> { null }

@Composable
internal fun planName(id: Long) = LocalPlans.current.label(id)

@Composable
internal fun PlanPicker(selected: Long?, date: LocalDate?, choose: (Long?) -> Unit) {
    val plans = LocalPlans.current
    var show by remember { mutableStateOf(false) }
    val options = plans.filter { date == null || (!it.archived && it.covers(date.toEpochDay())) }
    OutlinedButton(onClick = { show = true }) {
        Text("预算 · " + (selected?.let { plans.label(it) } ?: "全部"))
    }
    if (show) AlertDialog(
        onDismissRequest = { show = false },
        title = { Text(if (date == null) "按直接归属筛选" else "选择预算") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val ids = listOf(0L, -1L) + options.map { it.id }
                if (date == null) TextButton(onClick = { choose(null); show = false }) { Text("全部") }
                ids.forEach { id ->
                    TextButton(onClick = { choose(id); show = false }) {
                        val plan = plans.find { it.id == id }
                        Text((if (selected == id) "✓ " else "") + plans.label(id) +
                            (plan?.let { " · ${it.period()} #$id" } ?: ""))
                    }
                }
                if (date != null && options.isEmpty()) Text("可在预算页添加年度或专项预算")
            }
        },
        confirmButton = { TextButton(onClick = { show = false }) { Text("关闭") } },
    )
}

@Composable
internal fun PlanWarning(state: EntryFormUiState) {
    val dao = LocalPlanDao.current ?: return
    val plans = LocalPlans.current
    val target = plans.find { it.id == state.planId } ?: return
    if (!target.covers(state.date.toEpochDay())) {
        Text("日期超出预算周期，请重新选择归属", color = MaterialTheme.colorScheme.error)
        return
    }
    val root = plans.find { it.id == target.parent } ?: target
    val entities by remember(dao) { dao.observePlanned() }.collectAsState(null)
    val entries = remember(entities, state.editingId) {
        entities?.filterNot { it.id == state.editingId }?.toRecords()
    } ?: return
    val amount = state.amountCents ?: return
    val draft = EntryRecord(0, EntryType.EXPENSE, amount, 0, "", state.date, 0, 0, planId = target.id)
    val result = root.balance(plans, entries + draft, state.today.toEpochDay())
    if (result.free < 0) {
        val affected = result.reserved.keys.joinToString()
        val warning = if (affected.isEmpty()) "超出${root.name}额度" else "机动不足，将影响 $affected"
        Text("$warning · 仍可保存", color = MaterialTheme.colorScheme.error)
    }
}

private fun Plan.period() = if (annual) "${LocalDate.ofEpochDay(start).year} 年"
    else "${LocalDate.ofEpochDay(start)} 至 ${LocalDate.ofEpochDay(end)}"

@Composable
internal fun PlanSection(state: HomeUiState) {
    val dao = LocalPlanDao.current ?: return
    val plans = LocalPlans.current
    val entities by remember(dao) { dao.observePlanned() }.collectAsState(emptyList())
    val entries = remember(entities) { entities.toRecords() }
    val history by remember(dao) { dao.observeSettlements() }.collectAsState(emptyList())
    var section by remember { mutableStateOf<String?>(null) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("年度与专项", "结余池与结算").forEach { name ->
            TextButton(onClick = { section = if (section == name) null else name }) {
                Text(name + if (section == name) " ▴" else " ▾")
            }
        }
    }
    if (section == null) return
    if (section == "结余池与结算") {
        PoolSummary(history)
        if (state.month.atEndOfMonth() < state.asOfDate && state.hasBudget) {
            SettlementButton(state.month.review(state.budgetCents, state.living.budgetSpent), history, dao)
        }
        return
    }
    val today = state.asOfDate.toEpochDay()
    var editing by remember { mutableStateOf<Plan?>(null) }
    var all by remember { mutableStateOf(false) }
    val first = state.month.atDay(1)
    val last = state.month.atEndOfMonth()
    val scenes by remember(dao, state.month) { dao.observeScenes(state.month.toString()) }.collectAsState(emptyList())
    val monthly = state.rows.filter { it.type == EntryType.EXPENSE && it.date <= state.asOfDate }
    listOf(0L, -1L).forEach { id ->
        val rows = monthly.filter { it.planId == id }
        val sum = rows.sumOf { if (it.refundOf == null) it.amountCents else -it.amountCents }
        Details("${plans.label(id)} · 当月净额 ${netText(sum)}", rows.size) {
            rows.forEach { Text("${it.date}  ${it.categoryName}  ${it.note}  ${it.signedAmountText()}") }
        }
    }
    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    Text("年度与专项", style = MaterialTheme.typography.titleLarge)
    Row {
        TextButton(onClick = {
            editing = Plan(0, "", 0, first.withDayOfYear(1).toEpochDay(),
                last.withMonth(12).withDayOfMonth(31).toEpochDay(), true)
        }) { Text("＋ 年度") }
        TextButton(onClick = {
            editing = Plan(0, "", 0, first.toEpochDay(), last.toEpochDay(), false)
        }) { Text("＋ 专项") }
        TextButton(onClick = { all = !all }) { Text(if (all) "仅本月" else "全部历史") }
    }
    plans.filter { all || (it.start <= last.toEpochDay() && it.end >= first.toEpochDay()) }.forEach { plan ->
        key(plan.id) {
            val balance = remember(entries, plans, today) { plan.balance(plans, entries, today) }
            val status = when {
                plan.archived -> "已归档"
                today > plan.end -> "已结束"
                today < plan.start -> "未开始"
                else -> "进行中"
            }
            OutlinedCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(plan.name, style = MaterialTheme.typography.titleMedium)
                    Text("${plan.period()} · $status", style = MaterialTheme.typography.bodySmall)
                    if (plan.parent > 0) Text("计入 ${plans.label(plan.parent)}")
                    Text("剩余 ${netText(balance.remaining)}", style = MaterialTheme.typography.titleLarge,
                        color = if (balance.remaining < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    Text("已用 ${netText(balance.spent)} / ${netText(plan.cents)}")
                    if (plans.any { it.parent == plan.id }) {
                        Text("含下级 · 预留 ${netText(balance.reserved.values.sum())} · 机动 ${netText(balance.free)}")
                        if (balance.free < 0 && balance.reserved.isNotEmpty())
                            Text("预留不足，影响 ${balance.reserved.keys.joinToString()}，仍可记账", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { editing = plan }) { Text("编辑预算") }
                    if (!plan.annual && plan.start <= last.toEpochDay() && plan.end >= first.toEpochDay()) {
                        SceneButton(plan, state, scenes.find { it.planId == plan.id }, dao)
                    }
                    if (today > plan.end) {
                        if (plan.parent == 0L) SettlementButton(plan.review(balance.spent), history, dao)
                        else Text("随上级统一结算，未用预留已释放")
                    }
                    Details("累计明细", balance.rows.size) {
                        balance.rows.forEach {
                            val value = if (it.refundOf == null) -it.amountCents else it.amountCents
                            Text("${it.date} · ${plans.label(it.planId)} · ${it.returnKind?.label ?: it.note}  ${netText(value)}")
                        }
                    }
                }
            }
        }
    }
    editing?.let { PlanEditor(it, plans, dao) { editing = null } }
}

@Composable
internal fun Details(title: String, count: Int, content: @Composable () -> Unit) {
    var show by remember { mutableStateOf(false) }
    TextButton(onClick = { show = !show }, enabled = count > 0) {
        Text("$title · $count 笔 " + if (show) "收起" else "›")
    }
    if (show) content()
}

@Composable
private fun PlanEditor(plan: Plan, plans: List<Plan>, dao: EntryDao, close: () -> Unit) {
    var name by remember { mutableStateOf(plan.name) }
    var amount by remember { mutableStateOf(if (plan.cents == 0L) "" else Money.formatCentsForInput(plan.cents)) }
    var start by remember { mutableStateOf(LocalDate.ofEpochDay(plan.start).toString().take(if (plan.annual) 4 else 10)) }
    var end by remember { mutableStateOf(LocalDate.ofEpochDay(plan.end).toString()) }
    var parent by remember { mutableLongStateOf(plan.parent) }
    var archived by remember { mutableStateOf(plan.archived) }
    var error by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dismiss = { if (!saving) close() }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(if (plan.annual) "年度预算" else "专项预算") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(32) }, label = { Text("名称") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("额度（元）") }, singleLine = true)
                OutlinedTextField(start, { start = it }, label = { Text(if (plan.annual) "年份" else "开始日期 YYYY-MM-DD") }, singleLine = true)
                if (!plan.annual) OutlinedTextField(end, { end = it }, label = { Text("结束日期 YYYY-MM-DD") }, singleLine = true)
                Text("上级 · " + if (parent == 0L) "独立预算" else plans.label(parent))
                if (parent != 0L) TextButton(onClick = { parent = 0 }) { Text("改为独立预算") }
                plans.filter { it.annual && it.id != plan.id && it.parent == 0L && !it.archived }.forEach {
                    TextButton(onClick = { parent = it.id }) { Text("计入 ${it.name} · ${it.period()}") }
                }
                if (plan.id > 0) Row {
                    Checkbox(archived, { archived = it })
                    Text("归档后保留明细，释放未用预留", Modifier.padding(top = 12.dp))
                }
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("取消") } },
        confirmButton = {
            Button(enabled = !saving, onClick = {
                val cents = Money.parseYuanToCents(amount)
                val first = runCatching { LocalDate.parse(if (plan.annual) "$start-01-01" else start) }.getOrNull()
                val last = runCatching { LocalDate.parse(if (plan.annual) "$start-12-31" else end) }.getOrNull()
                if (name.isBlank() || cents == null || first == null || last == null || first > last) {
                    error = "请检查名称、正数金额和起止日期"
                } else {
                    saving = true
                    scope.launch {
                        try {
                            dao.savePlan(plan.copy(name = name.trim(), cents = cents, start = first.toEpochDay(),
                                end = last.toEpochDay(), parent = parent, archived = archived))
                            close()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            saving = false
                            error = e.message?.takeIf { it.startsWith("已有支出") || it.startsWith("请先修改") || it.startsWith("已结算") }
                                ?: "保存失败，请检查上下级周期、两级限制及下级归档状态"
                        }
                    }
                }
            }) { Text("保存") }
        },
    )
}
