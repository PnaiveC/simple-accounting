package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.ReportDailyRow
import cn.prologuez.simpleaccounting.domain.ReportFilters
import cn.prologuez.simpleaccounting.domain.ReportOverview
import cn.prologuez.simpleaccounting.domain.ReportPeriodType
import cn.prologuez.simpleaccounting.domain.roundedDivide
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.scaled
import cn.prologuez.simpleaccounting.ui.theme.tabularFigures
import java.time.format.DateTimeFormatter

@Composable
internal fun ReportCard(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp.scaled())) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalAppColors.current.secondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp.scaled()),
                )
            }
            Spacer(modifier = Modifier.height(14.dp.scaled()))
            content()
        }
    }
}

@Composable
internal fun ReportOverviewCard(overview: ReportOverview, filters: ReportFilters) {
    val income = filters.type == EntryType.INCOME
    val name = when (filters.type) {
        EntryType.INCOME -> "收入"
        EntryType.EXPENSE -> "支出"
        null -> "收支"
    }
    ReportCard(title = "${name}总览") {
        if (filters.type != null) {
            val total = if (income) overview.incomeCents else overview.expenseCents
            val average = roundedDivide(total, overview.elapsedDays.coerceAtLeast(1).toLong())
            val color = if (income) LocalAppColors.current.income else LocalAppColors.current.expense
            Row {
                OverviewCell(if (overview.returnedCents > 0) "原支出" else "总$name", Money.formatCents(total), Modifier.weight(1f), color)
                OverviewCell("日均$name", Money.formatCents(average), Modifier.weight(1f), color)
            }
            Spacer(Modifier.height(14.dp.scaled()))
            Row {
                OverviewCell("最大单笔", Money.formatCents(overview.largestCents), Modifier.weight(1f), color)
                OverviewCell(if (overview.returnedCents > 0) "消费笔数" else "笔数", "${overview.count}", Modifier.weight(1f), color)
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                OverviewCell(
                    label = if (overview.returnedCents > 0) "原支出" else "支出",
                    value = Money.formatCents(overview.expenseCents),
                    color = LocalAppColors.current.expense,
                    modifier = Modifier.weight(1f),
                )
                OverviewCell(
                    label = "收入",
                    value = Money.formatCents(overview.incomeCents),
                    color = LocalAppColors.current.income,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(14.dp.scaled()))
            Row(modifier = Modifier.fillMaxWidth()) {
                OverviewCell(
                    label = "结余",
                    value = signedMoney(overview.balanceCents),
                    color = if (overview.balanceCents >= 0L) {
                        LocalAppColors.current.income
                    } else {
                        LocalAppColors.current.expense
                    },
                    modifier = Modifier.weight(1f),
                )
                OverviewCell(
                    label = "日均支出",
                    value = Money.formatCents(overview.dailyAverageCents),
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (overview.returnedCents > 0) {
            val totals = cn.prologuez.simpleaccounting.domain.MonthTotals(
                overview.incomeCents, overview.expenseCents, overview.returnedCents, overview.refundCents)
            Text("净支出 ${netText(totals.netCents)}", Modifier.padding(top = 12.dp), fontWeight = FontWeight.Bold)
            Text(totals.returnBreakdown(), style = MaterialTheme.typography.bodySmall)
            Text("趋势、占比、日均和同期比较按原始消费计算", style = MaterialTheme.typography.labelSmall)
        }
        if (filters.nonRoutine == null && overview.nonRoutineCount > 0) {
            Text("其中非日常支出 ${overview.nonRoutineCount} 笔 · ¥${Money.formatCents(overview.nonRoutineCents)}",
                Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun OverviewCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LocalAppColors.current.secondaryText,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.tabularFigures(),
            fontWeight = FontWeight.SemiBold,
            color = color ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun DailyTableCard(
    rows: List<ReportDailyRow>,
    type: EntryType?,
    periodType: ReportPeriodType,
) {
    val dateFormat = DateTimeFormatter.ofPattern("MM-dd")
    ReportCard(
        title = "日报表",
        subtitle = if (periodType == ReportPeriodType.YEAR) "逐日明细" else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp.scaled()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TableHeader("日期", Modifier.weight(0.8f))
            if (type != EntryType.EXPENSE) TableHeader("收入", Modifier.weight(1f), TextAlign.End)
            if (type != EntryType.INCOME) TableHeader("净支出", Modifier.weight(1f), TextAlign.End)
            if (type == null) TableHeader("结余", Modifier.weight(1f), TextAlign.End)
        }
        HorizontalDivider()
        if (rows.isEmpty()) {
            Text(
                text = "当前范围暂无日报明细",
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.secondaryText,
                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp.scaled()),
                textAlign = TextAlign.Center,
            )
        } else {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp.scaled()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = row.date.format(dateFormat),
                        style = MaterialTheme.typography.bodyMedium.tabularFigures(),
                        modifier = Modifier.weight(0.8f),
                    )
                    if (type != EntryType.EXPENSE) TableAmount(
                        text = Money.formatCents(row.incomeCents),
                        color = LocalAppColors.current.income,
                        modifier = Modifier.weight(1f),
                    )
                    if (type != EntryType.INCOME) TableAmount(
                        text = netText(row.expenseCents - row.returnedCents),
                        color = LocalAppColors.current.expense,
                        modifier = Modifier.weight(1f),
                    )
                    if (type == null) TableAmount(
                        text = signedMoney(row.balanceCents),
                        color = if (row.balanceCents >= 0L) {
                            LocalAppColors.current.income
                        } else {
                            LocalAppColors.current.expense
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun TableHeader(
    text: String,
    modifier: Modifier,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = LocalAppColors.current.secondaryText,
        textAlign = align,
        modifier = modifier,
    )
}

@Composable
private fun TableAmount(
    text: String,
    color: Color,
    modifier: Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.tabularFigures(),
        color = color,
        textAlign = TextAlign.End,
        modifier = modifier,
    )
}

internal fun signedMoney(cents: Long): String = when {
    cents > 0L -> "+${Money.formatCents(cents)}"
    cents < 0L -> "−${Money.formatCents(cents)}"
    else -> Money.formatCents(0L)
}
