package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.ThemeMode
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors

internal val ThemeMode.displayLabel: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "跟随系统"
        ThemeMode.LIGHT -> "浅色"
        ThemeMode.DARK -> "深色"
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsPanel(
    themeMode: ThemeMode,
    isExporting: Boolean,
    onThemeModeSelect: (ThemeMode) -> Unit,
    onExportCsv: () -> Unit,
    onBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    var showThemes by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("我的", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        SettingsHeading("偏好设置")
        Row(Modifier.fillMaxWidth().clickable { showThemes = true }.padding(vertical = 14.dp)) {
            Text("外观主题", Modifier.weight(1f))
            Text("${themeMode.displayLabel}  ›", color = MaterialTheme.colorScheme.primary)
        }
        ReminderControls()
        SettingsHeading("数据管理")
        DataAction(if (isExporting) "正在导出…" else "导出 CSV", "用于表格分析，不能恢复账本", onExportCsv, !isExporting)
        DataAction("备份账本 · JSON", "保存完整账本，请妥善保管明文文件", onBackup)
        DataAction("恢复账本 · JSON", "校验后需确认替换当前账本，建议先备份", onRestoreBackup)
        SettingsHeading("关于")
        Text("节流记账  v$version", Modifier.padding(vertical = 12.dp))
        Text("账本保存在本机", style = MaterialTheme.typography.bodySmall)
    }
    if (showThemes) {
        ModalBottomSheet(onDismissRequest = { showThemes = false }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Text("外观主题", style = MaterialTheme.typography.titleLarge)
                Column(Modifier.selectableGroup().padding(vertical = 12.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = mode == themeMode
                        Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = {
                            showThemes = false
                            if (!selected) onThemeModeSelect(mode)
                        }).padding(vertical = 16.dp)) {
                            Text(mode.displayLabel, Modifier.weight(1f))
                            if (selected) Text("✓", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHeading(title: String) {
    Text(title, Modifier.padding(top = 20.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary)
    HorizontalDivider()
}

@Composable
private fun DataAction(title: String, hint: String, action: () -> Unit, enabled: Boolean = true) {
    Column(Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = action)
        .padding(vertical = 12.dp)) {
        Text("$title  ›")
        Text(hint, style = MaterialTheme.typography.bodySmall, color = LocalAppColors.current.secondaryText)
    }
}
