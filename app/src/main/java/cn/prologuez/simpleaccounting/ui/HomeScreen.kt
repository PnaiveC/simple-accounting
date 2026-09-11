package cn.prologuez.simpleaccounting.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.SimpleAccountingTheme

/**
 * T1 占位首页：只验证工程骨架能在模拟器上跑起来。
 *
 * 目前的月份、收支合计、空态提示都是静态占位，点击也只有「开发中」提示：
 * - 记一笔 -> T4
 * - 设置（主题）-> T7
 * - 账目列表与真实合计 -> T3
 */
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            HomeTopBar(
                month = PLACEHOLDER_MONTH,
                onSettingsClick = { context.showPlaceholderTip("设置界面将在 T7 实现") },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { context.showPlaceholderTip("记一笔将在 T4 实现") }) {
                Text(text = "＋", style = MaterialTheme.typography.headlineSmall)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            MonthSummary()
            Text(
                text = "还没有账目，点右下角「＋」记一笔",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalAppColors.current.secondaryText,
                modifier = Modifier.padding(top = 24.dp),
            )
        }
    }
}

/**
 * 顶部栏：月份居中，齿轮固定在左侧，底部用分隔线与内容区隔开。
 *
 * 用 statusBarsPadding() 避让系统状态栏，否则顶栏内容会与状态栏（时间、电量）重叠。
 */
@Composable
private fun HomeTopBar(
    month: String,
    onSettingsClick: () -> Unit,
) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp),
        ) {
            Text(
                text = month,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.align(Alignment.Center),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
                    .clickable(onClick = onSettingsClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "⚙", style = MaterialTheme.typography.titleLarge)
            }
        }
        HorizontalDivider()
    }
}

/**
 * 月度收支合计：收入、支出各占一行（不并排）。
 */
@Composable
private fun MonthSummary() {
    val appColors = LocalAppColors.current
    Column(modifier = Modifier.padding(top = 16.dp)) {
        SummaryLine(label = "收入", value = "+0.00", color = appColors.income)
        SummaryLine(label = "支出", value = "−0.00", color = appColors.expense)
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = LocalAppColors.current.secondaryText,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

private const val PLACEHOLDER_MONTH = "2026-09"

/** 临时提示：正式功能接入后（T4 / T7）删除。 */
private fun Context.showPlaceholderTip(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    SimpleAccountingTheme { HomeScreen() }
}
