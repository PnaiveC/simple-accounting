package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.*
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import kotlin.math.abs

@Composable
internal fun ComparisonCard(data: MonthlyComparison, categories: List<Category>, showAdjusted: Boolean) {
    var selected by remember(data) { mutableStateOf<Long?>(null) }
    var showAll by remember(data) { mutableStateOf(false) }
    val names = remember(categories) { categories.associate { it.id to it.name } }
    val tint = MaterialTheme.colorScheme.primary
    val muted = LocalAppColors.current.secondaryText
    val insight = data.insight
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .55f)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            if (!data.comparable) Text("上月同期无匹配记录，暂无支出差额", style = MaterialTheme.typography.bodyMedium)
            else Text(insight.monthOverMonthText(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("累计支出 · 金额单位为元", color = muted, style = MaterialTheme.typography.bodySmall)
            Canvas(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(105.dp)) {
                val max = maxOf(data.current.last(), data.previous.last())
                val count = maxOf(data.current.lastIndex, data.previous.lastIndex)
                for (i in 0..3) {
                    val y = size.height * i / 3
                    drawLine(muted.copy(alpha = .16f), Offset(0f, y), Offset(size.width, y))
                }
                fun plot(values: List<Long>, color: Color, dash: PathEffect?) {
                    val path = Path().apply {
                        moveTo(0f, size.height)
                        values.forEachIndexed { i, cents ->
                            lineTo(size.width * i / count, size.height * (1 - cents.toFloat() / max))
                        }
                    }
                    drawPath(path, color, style = Stroke(2.dp.toPx(), pathEffect = dash))
                }
                plot(data.current, tint, null)
                if (data.comparable) plot(data.previous, muted, PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
            }
            listOfNotNull(insight.period, insight.previousPeriod.takeIf { data.comparable }).forEachIndexed { index, period ->
                Text("${if (index == 0) "实线" else "虚线"}  ${period.start.monthValue}月1–${period.end.dayOfMonth}日    ¥${Money.formatCents(period.expenseCents)}",
                    color = if (index == 0) tint else muted, style = MaterialTheme.typography.bodySmall)
            }
            if (data.comparable && data.changes.isNotEmpty()) {
                Text(if (data.changes.size > 4) "分类变化 · 前四项" else "分类变化", Modifier.padding(top = 14.dp), fontWeight = FontWeight.SemiBold)
                val largest = abs(data.changes.first().second)
                data.changes.take(4).forEach { (id, delta) ->
                    Row(Modifier.fillMaxWidth().clickable(onClickLabel = "查看两期流水") { selected = id }.padding(vertical = 10.dp)) {
                        Text(names[id] ?: UNKNOWN_CATEGORY_NAME,
                            Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Canvas(Modifier.weight(1.5f).height(18.dp)) {
                            drawLine(muted, Offset(center.x, 0f), Offset(center.x, size.height))
                            drawLine(if (delta > 0) tint else muted, center,
                                Offset(center.x + center.x * delta / largest, center.y), 8.dp.toPx())
                        }
                        Text((if (delta > 0) "  +" else "  −") + Money.formatCents(delta),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            TextButton(onClick = { showAll = true }) {
                Text(if (data.comparable) "查看全部分类与差额原因 ›" else "查看本期分类与流水 ›")
            }
            if (data.comparable && showAdjusted) insight.withoutOneTimeExpenses?.let {
                val delta = it.differenceCents
                val label = when {
                    delta == 0L -> "持平"
                    delta > 0 -> "多花 ¥${Money.formatCents(delta)}"
                    else -> "少花 ¥${Money.formatCents(delta)}"
                }
                Text("剔除非日常支出后，$label", Modifier.padding(top = 12.dp), color = tint)
            }
        }
    }
    val change = data.categories.find { it.categoryId == selected }
    if (change != null) {
        CategoryDetail(change, names[change.categoryId] ?: UNKNOWN_CATEGORY_NAME, data.comparable) { selected = null }
    } else if (showAll) {
        CategoryList(data, names, { selected = it }, { showAll = false })
    }
}
