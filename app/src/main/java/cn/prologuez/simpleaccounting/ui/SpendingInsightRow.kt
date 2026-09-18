package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.SpendingInsight
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.scaled
import java.time.YearMonth

/**
 * 觉察视图（B5）：合计区下方一行紧凑摘要，点击展开明细。
 *
 * 摘要只占一行、用次要文字样式，默认收起，不让顶部的信息密度反弹。
 * 明细按 plan.md 的口径给数：本月支出、上月支出（无数据时明说）、日均口径。
 */
@Composable
fun SpendingInsightRow(
    insight: SpendingInsight,
    month: YearMonth,
    modifier: Modifier = Modifier,
) {
    // 换月份时收起，避免带着上个月的展开状态进新月份
    var expanded by rememberSaveable(month) { mutableStateOf(false) }
    val appColors = LocalAppColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = if (expanded) "收起觉察明细" else "展开觉察明细",
                role = Role.Button,
            ) { expanded = !expanded }
            .padding(
                start = 24.dp,
                end = 24.dp,
                top = 2.dp.scaled(),
                bottom = 2.dp.scaled(),
            ),
    ) {
        Text(
            text = "${insight.summaryText()}  ${if (expanded) "▴" else "▾"}",
            style = MaterialTheme.typography.bodySmall,
            color = appColors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (expanded) {
            Spacer(modifier = Modifier.height(4.dp.scaled()))
            InsightDetailLine(
                label = "本月支出",
                value = "¥${Money.formatCents(insight.monthExpenseCents)}",
            )
            InsightDetailLine(
                label = "上月支出",
                value = insight.previousMonthExpenseCents
                    ?.let { "¥${Money.formatCents(it)}" }
                    ?: "无数据",
            )
            InsightDetailLine(
                label = "日均",
                value = "−${Money.formatCents(insight.dailyAverageCents)} · ${insight.daysScopeText()}",
            )
        }
    }
}

@Composable
private fun InsightDetailLine(
    label: String,
    value: String,
) {
    val appColors = LocalAppColors.current
    Row(modifier = Modifier.padding(vertical = 1.dp.scaled())) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = appColors.secondaryText,
            modifier = Modifier.width(64.dp.scaled()),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = appColors.secondaryText,
        )
    }
}
