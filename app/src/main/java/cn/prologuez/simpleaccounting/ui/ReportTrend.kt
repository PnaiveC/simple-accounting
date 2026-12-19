package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.ReportPeriodType
import cn.prologuez.simpleaccounting.domain.ReportTrendPoint
import cn.prologuez.simpleaccounting.domain.TrendGuides
import cn.prologuez.simpleaccounting.domain.reportReferenceLineCents
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.scaled

private enum class Guide(val label: String) {
    MEAN("平均线"), MEDIAN("中位数线"), BUDGET("月预算日均线"), PRIOR("上月同期线"), NONE("无参考线")
}

@Composable
internal fun DailyTrendCard(
    points: List<ReportTrendPoint>,
    periodType: ReportPeriodType,
    guides: TrendGuides,
    type: EntryType?,
) {
    val appColors = LocalAppColors.current
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("report", 0) }
    var preferred by remember { mutableStateOf(prefs.getString("guide", null)) }
    var expanded by remember { mutableStateOf(false) }
    val annual = periodType == ReportPeriodType.YEAR
    val choices = Guide.entries.filterNot { it == Guide.BUDGET && (annual || type == EntryType.INCOME) }
    val guide = choices.firstOrNull { it.name == preferred && (it != Guide.BUDGET || guides.budget != null) }
        ?: Guide.MEAN
    fun label(option: Guide) = if (annual && option == Guide.PRIOR) "上年同期线" else option.label
    val level = when (guide) {
        Guide.MEAN -> guides.average
        Guide.MEDIAN -> guides.median
        Guide.BUDGET -> guides.budget
        else -> null
    }
    val previous = if (guide == Guide.PRIOR) guides.previous else emptyList()
    val maxAmount = points.maxOfOrNull { maxOf(it.incomeCents, it.expenseCents) } ?: 0L
    val referenceAmount = reportReferenceLineCents(maxOf(maxAmount, level ?: 0L, previous.maxOrNull() ?: 0L))
    ReportCard(title = if (annual) "每月统计" else "每日统计") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (type != EntryType.EXPENSE) LegendDot("收入", appColors.income)
            if (type != EntryType.INCOME) LegendDot("支出", appColors.expense)
            Spacer(Modifier.weight(1f))
            Box {
                TextButton(onClick = { expanded = true }) { Text("${label(guide)} ▾") }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    choices.forEach { option ->
                        val disabled = option == Guide.BUDGET && guides.budget == null
                        DropdownMenuItem(
                            text = {
                                val reason = when {
                                    !disabled -> ""
                                    guides.budgetInapplicable -> "（仅适用完整生活费且无回款）"
                                    else -> "（未设置）"
                                }
                                Text(label(option) + reason)
                            },
                            enabled = !disabled,
                            onClick = {
                                preferred = option.name
                                prefs.edit().putString("guide", option.name).apply()
                                expanded = false
                            },
                        )
                    }
                }
            }
        }
        if (guide != Guide.NONE) {
            val scope = when {
                guide == Guide.BUDGET -> "月生活费预算 ÷ 当月天数"
                type == EntryType.INCOME -> "收入"
                else -> "支出"
            }
            Text(scope + " · " + label(guide) + (level?.let { "  ¥${Money.formatCents(it)}" } ?: ""),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(8.dp.scaled()))
        if (maxAmount == 0L && previous.none { it > 0 }) {
            Box(
                modifier = Modifier.fillMaxWidth().height(160.dp.scaled()),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "当前范围暂无数据",
                    style = MaterialTheme.typography.bodySmall,
                    color = appColors.secondaryText,
                )
            }
        } else {
            DailyTrendChart(
                points = points,
                referenceAmountCents = referenceAmount,
                level = level,
                previous = previous,
                peak = maxAmount,
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp.scaled())
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(5.dp.scaled()))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.secondaryText,
        )
    }
}

@Composable
private fun DailyTrendChart(
    points: List<ReportTrendPoint>,
    referenceAmountCents: Long,
    level: Long?,
    previous: List<Long>,
    peak: Long,
) {
    val incomeColor = LocalAppColors.current.income
    val expenseColor = LocalAppColors.current.expense
    val referenceColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp.scaled()),
    ) {
        val chartBottom = size.height - 10.dp.toPx()
        val chartTop = 22.dp.toPx()
        val chartHeight = chartBottom - chartTop
        val groupWidth = size.width / points.size.coerceAtLeast(1)
        val barWidth = (groupWidth * 0.24f).coerceIn(1.5.dp.toPx(), 7.dp.toPx())

        repeat(4) { index ->
            val y = chartTop + chartHeight * index / 3f
            drawLine(
                color = gridColor.copy(alpha = 0.7f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        points.forEachIndexed { index, point ->
            val centerX = groupWidth * (index + 0.5f)
            val incomeHeight = (point.incomeCents.toFloat() / referenceAmountCents.toFloat()) * chartHeight
            val expenseHeight = (point.expenseCents.toFloat() / referenceAmountCents.toFloat()) * chartHeight
            if (incomeHeight > 0f) {
                drawRoundRect(
                    color = incomeColor,
                    topLeft = Offset(centerX - barWidth - 0.8.dp.toPx(), chartBottom - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f),
                )
            }
            if (expenseHeight > 0f) {
                drawRoundRect(
                    color = expenseColor,
                    topLeft = Offset(centerX + 0.8.dp.toPx(), chartBottom - expenseHeight),
                    size = Size(barWidth, expenseHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f),
                )
            }
        }
        drawLine(
            color = gridColor,
            start = Offset(0f, chartBottom),
            end = Offset(size.width, chartBottom),
            strokeWidth = 1.dp.toPx(),
        )
        fun y(value: Long) = chartBottom - chartHeight * (value.toFloat() / referenceAmountCents)
        level?.let {
            drawLine(referenceColor, Offset(0f, y(it)), Offset(size.width, y(it)), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
        }
        var last: Offset? = null
        previous.forEachIndexed { index, value ->
            val point = Offset(groupWidth * (index + .5f), y(value))
            last?.let { drawLine(referenceColor, it, point, 1.5.dp.toPx()) }
            drawCircle(referenceColor, 2.dp.toPx(), point)
            last = point
        }
        if (peak > 0) {
            val index = points.indexOfFirst { it.incomeCents == peak || it.expenseCents == peak }
            val income = points[index].incomeCents == peak
            val x = groupWidth * (index + .5f) + (barWidth / 2 + .8.dp.toPx()) * if (income) -1 else 1
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = (if (income) incomeColor else expenseColor).toArgb()
                textSize = 11.dp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
            }
            val label = "¥${Money.formatCents(peak)}"
            val half = minOf(paint.measureText(label) / 2, size.width / 2)
            drawContext.canvas.nativeCanvas.drawText(label, x.coerceIn(half, size.width - half),
                y(peak) - 5.dp.toPx(), paint)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp.scaled()),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = points.firstOrNull()?.label.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.secondaryText,
        )
        Text(
            text = points.getOrNull(points.size / 2)?.label.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.secondaryText,
        )
        Text(
            text = points.lastOrNull()?.label.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.secondaryText,
        )
    }
}
