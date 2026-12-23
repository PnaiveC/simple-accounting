package cn.prologuez.simpleaccounting.ui

import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import cn.prologuez.simpleaccounting.Reminders
import cn.prologuez.simpleaccounting.suggest

@Composable
internal fun ReminderControls(today: Long? = null) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    val reminders = remember(context) { Reminders(context) }
    val prefs = reminders.prefs
    var dialog by rememberSaveable { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(reminders.enabled) }
    var skip by remember { mutableStateOf(reminders.skip) }
    var minute by remember { mutableIntStateOf(reminders.minute) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    var visible by rememberSaveable(today) { mutableStateOf(false) }
    LifecycleResumeEffect(reminders) {
        blocked = !reminders.allowed() && (enabled || blocked)
        onPauseOrDispose { }
    }

    fun toggle(value: Boolean) {
        enabled = value
        visible = false
        blocked = false
        prefs.edit().putBoolean("enabled", value).putBoolean("silent", true).apply()
        reminders.schedule()
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it && reminders.allowed()) toggle(true) else blocked = true
    }
    val time = "%02d:%02d".format(minute / 60, minute % 60)
    if (today == null) {
        Row(Modifier.fillMaxWidth().clickable { dialog = true }.padding(vertical = 14.dp)) {
            Text("记账提醒", Modifier.weight(1f))
            val status = when {
                !enabled -> "未开启"
                blocked -> "通知受限"
                else -> "每天 $time"
            }
            Text("$status  ›", color = MaterialTheme.colorScheme.primary)
        }
    } else if (!prefs.getBoolean("silent", false)) {
        val latest by remember(today) { reminders.dao.latestDay(today) }.collectAsState(null)
        LaunchedEffect(today, latest) {
            val day = latest ?: return@LaunchedEffect
            if (day > today - 3) visible = false
            val count = prefs.getInt("count", 0)
            if (suggest(today, day, prefs.getLong("previous", Long.MIN_VALUE),
                    prefs.getLong("until", 0), count)) {
                visible = true
                // 展示即计次，离开页面也不会在同一段空白期反复出现。
                prefs.edit().putLong("previous", day).putInt("count", count + 1)
                    .putLong("until", today + if (count == 0) 14L else 30L).apply()
            }
        }
        if (visible && latest != null && latest!! <= today - 3) {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text("最近两天没有记账，要开启每日提醒吗？", Modifier.padding(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton({ visible = false; prefs.edit().putBoolean("silent", true).apply() }) { Text("不再提示") }
                    TextButton({ visible = false }) { Text("暂时不用") }
                    TextButton({ visible = false; dialog = true }) { Text("设置提醒") }
                }
            }
        }
    }
    if (dialog) AlertDialog(
        onDismissRequest = { dialog = false },
        title = { Text("记账提醒") },
        text = {
            Column {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("每日记账提醒", Modifier.weight(1f))
                    Switch(enabled, { value ->
                        when {
                            !value -> toggle(false)
                            reminders.allowed() -> toggle(true)
                            Build.VERSION.SDK_INT >= 33 && !blocked ->
                                permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            else -> blocked = true
                        }
                    })
                }
                TextButton({
                    TimePickerDialog(context, { _, h, m ->
                        minute = h * 60 + m
                        prefs.edit().putInt("minute", minute).apply()
                        if (enabled) reminders.schedule()
                    }, minute / 60, minute % 60, true).show()
                }) { Text("提醒时间    $time") }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("当天已记账则跳过", Modifier.weight(1f))
                    Switch(skip, {
                        skip = it
                        prefs.edit().putBoolean("skip", it).apply()
                    })
                }
                Text("每天最多提醒一次，系统省电可能导致延迟。")
                if (blocked) TextButton({
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }) { Text("通知受限，前往系统设置") }
            }
        },
        confirmButton = { TextButton({ dialog = false }) { Text("完成") } },
    )
}
