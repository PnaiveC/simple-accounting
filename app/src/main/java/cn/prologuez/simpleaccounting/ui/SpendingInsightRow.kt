package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.SpendingComparison
import cn.prologuez.simpleaccounting.domain.SpendingInsight
import cn.prologuez.simpleaccounting.domain.SpendingPeriod
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.scaled
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun SpendingInsightRow(
    insight: SpendingInsight,
    month: YearMonth,
    modifier: Modifier = Modifier,
) {
    // 换月份时收起，避免带着上个月的展开状态进新月份
    var expanded by rememberSaveable(month) { mutableStateOf(false) }
    val appColors = LocalAppColors.current
    val detailHeight = minOf(240.dp, LocalConfiguration.current.screenHeightDp.dp * 0.22f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(
                onClickLabel = if (expanded) "收起觉察明细" else "展开觉察明细",
                role = Role.Button,
            ) { expanded = !expanded }
            .padding(
                start = 24.dp,
                end = 24.dp,
                top = 8.dp.scaled(),
                bottom = 8.dp.scaled(),
            ),
    ) {
        Text(
            text = "${insight.monthOverMonthText()} · ${insight.dailyAverageText()}  ${if (expanded) "▴" else "▾"}",
            style = MaterialTheme.typography.bodySmall,
            color = appColors.secondaryText,
        )
        if (expanded) {
            Column(
                modifier = Modifier.heightIn(max = detailHeight).verticalScroll(rememberScrollState()),
            ) {
                Spacer(modifier = Modifier.height(4.dp.scaled()))
                InsightDetailLine("全部支出")
                InsightDetailLine(insight.period.expenseLine())
                InsightDetailLine(insight.previousPeriod.expenseLine())
                insight.allExpenses.percentChange?.let {
                    InsightDetailLine("变化率 ${signedPercentText(it)}")
                }
                Spacer(modifier = Modifier.height(6.dp.scaled()))
                val adjusted = insight.withoutOneTimeExpenses
                if (adjusted == null) {
                    InsightDetailLine("两个周期均未标记非日常支出")
                } else {
                    InsightDetailLine("排除非日常支出")
                    InsightDetailLine(insight.period.adjustedLine(adjusted.expenseCents))
                    InsightDetailLine(insight.previousPeriod.adjustedLine(adjusted.previousExpenseCents))
                    if (insight.previousPeriod.hasEntries) InsightDetailLine(adjusted.changeLine())
                }
                Spacer(modifier = Modifier.height(6.dp.scaled()))
                InsightDetailLine("${insight.dailyAverageText()} · ${insight.daysScopeText()}")
            }
        }
    }
}

@Composable
private fun InsightDetailLine(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(vertical = 1.dp.scaled()),
        style = MaterialTheme.typography.bodySmall,
        color = LocalAppColors.current.secondaryText,
    )
}

private val PERIOD_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM/dd")

private fun SpendingPeriod.dateRange() =
    "${start.format(PERIOD_DATE_FORMAT)}–${end.format(PERIOD_DATE_FORMAT)}"

private fun SpendingPeriod.expenseLine(): String {
    val expense = when {
        !hasEntries -> "无账目"
        expenseCents == 0L -> "支出为零"
        else -> "¥${Money.formatCents(expenseCents)}"
    }
    return "${dateRange()} · $expense"
}

private fun SpendingPeriod.adjustedLine(adjustedCents: Long) =
    "${start.format(PERIOD_DATE_FORMAT)}起 · ¥${Money.formatCents(adjustedCents)}" +
        "（已排除 ${oneTimeExpenseCount} 笔，¥${Money.formatCents(oneTimeExpenseCents)}）"

private fun SpendingComparison.changeLine(): String {
    val amount = when {
        differenceCents > 0L -> "多花 ¥${Money.formatCents(differenceCents)}"
        differenceCents < 0L -> "少花 ¥${Money.formatCents(-differenceCents)}"
        else -> "两期持平"
    }
    val percent = percentChange ?: return amount
    return "$amount（${signedPercentText(percent)}）"
}
