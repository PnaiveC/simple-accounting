package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.data.repository.ReturnHistory
import cn.prologuez.simpleaccounting.domain.ReturnKind
import cn.prologuez.simpleaccounting.data.repository.Returns
import cn.prologuez.simpleaccounting.domain.Money
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ReturnDialog(store: Returns, id: Long, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var history by remember(id) { mutableStateOf<ReturnHistory?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var kind by rememberSaveable { mutableStateOf(ReturnKind.REFUND) }
    var amount by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var picking by remember { mutableStateOf(false) }
    LaunchedEffect(id) {
        try {
            history = store.history(id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "无法读取原支出，请返回账本重试"
        }
    }
    val date = LocalDate.ofEpochDay(day)
    val data = history
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("原单与回款") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (data != null) {
                    val original = data.original
                    Text("${LocalDate.ofEpochDay(original.occurredOn)} · 原支出 ${netText(original.amountCents)}")
                    if (original.note.isNotBlank()) Text(original.note, maxLines = 2)
                    Text("剩余可收 ${netText(data.remaining)}", style = MaterialTheme.typography.titleMedium)
                    if (data.remaining == 0L) Text("已全部收回")
                    if (data.remaining > 0) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            ReturnKind.entries.forEach { option ->
                                FilterChip(kind == option, { kind = option }, { Text(option.label) }, enabled = !busy)
                            }
                        }
                        OutlinedTextField(amount, { amount = it; error = null }, enabled = !busy,
                            label = { Text("到账金额（元）") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            trailingIcon = {
                                TextButton(onClick = { amount = Money.formatCentsForInput(data.remaining); error = null },
                                    enabled = !busy) { Text("全部") }
                            })
                        OutlinedButton(onClick = { picking = true }, enabled = !busy) { Text("到账日期  $date") }
                        Text("按到账月冲减支出和预算用量，依据已保存的原单。", style = MaterialTheme.typography.bodySmall)
                    }
                    if (data.items.isNotEmpty()) {
                        HorizontalDivider()
                        Text("回款记录 · 可在到账月账本左滑删除", style = MaterialTheme.typography.bodySmall)
                        data.items.forEach {
                            Text("${LocalDate.ofEpochDay(it.occurredOn)}  ${ReturnKind.fromCode(requireNotNull(it.returnKind)).label}  ${netText(it.amountCents)}")
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (data != null && data.remaining > 0) TextButton(enabled = !busy, onClick = {
                val cents = Money.parseYuanToCents(amount)
                if (cents == null || cents !in 1..data.remaining) {
                    error = "请输入不超过剩余可收金额的正数，最多两位小数"
                    return@TextButton
                }
                busy = true
                scope.launch {
                    try {
                        store.add(data.original, cents, date, kind)
                        onSaved()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = if (e is IllegalArgumentException) e.message else "保存失败，请重试"
                        busy = false
                    }
                }
            }) { Text("确认到账") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("关闭") } },
    )
    if (picking) DatePickerModal(date, LocalDate.now(), { picking = false }) {
        day = it.toEpochDay()
        picking = false
        error = null
    }
}
