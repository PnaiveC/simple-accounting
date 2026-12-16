package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.budgetLevelOf
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.MonthTotals
import cn.prologuez.simpleaccounting.domain.budgetRemainingPercent
import cn.prologuez.simpleaccounting.domain.budgetUsedFraction
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.tabularFigures

internal enum class LedgerTab(val label: String) {
    BOOK("账本"), BUDGET("预算"), REVIEW("复盘"), PROFILE("我的")
}

@Composable
internal fun LedgerNavigation(current: LedgerTab, select: (LedgerTab) -> Unit, add: () -> Unit) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        LedgerTab.entries.forEach { tab ->
            if (tab == LedgerTab.REVIEW) {
                FilledIconButton(add, Modifier.size(52.dp).semantics { contentDescription = "记一笔" }) {
                    Text("＋", style = MaterialTheme.typography.headlineMedium)
                }
            }
            val active = tab == current
            val tint = if (active) MaterialTheme.colorScheme.primary else LocalAppColors.current.secondaryText
            Column(
                Modifier.weight(1f).heightIn(min = 48.dp).selectable(active, role = Role.Tab) { select(tab) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Canvas(Modifier.size(22.dp)) {
                    val w = size.width
                    val stroke = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round)
                    fun line(x: Float, y: Float, a: Float, b: Float) =
                        drawLine(tint, Offset(x*w, y*w), Offset(a*w, b*w), stroke.width, StrokeCap.Round)
                    when (tab) {
                        LedgerTab.BOOK -> {
                            drawRoundRect(tint, Offset(.16f*w,.1f*w), Size(.68f*w,.8f*w),
                                androidx.compose.ui.geometry.CornerRadius(.09f*w), style = stroke)
                            line(.19f,.68f,.82f,.68f)
                            line(.36f,.32f,.62f,.32f)
                        }
                        LedgerTab.BUDGET -> {
                            line(.2f,.85f,.2f,.56f)
                            line(.5f,.85f,.5f,.15f)
                            line(.8f,.85f,.8f,.34f)
                        }
                        LedgerTab.REVIEW -> {
                            line(.08f,.8f,.4f,.44f)
                            line(.4f,.44f,.62f,.58f)
                            line(.62f,.58f,.92f,.17f)
                        }
                        LedgerTab.PROFILE -> {
                            drawCircle(tint, .19f*w, Offset(.5f*w,.28f*w), style = stroke)
                            drawArc(tint, 180f, 180f, false, Offset(.14f*w,.59f*w), Size(.72f*w,.64f*w), style = stroke)
                        }
                    }
                }
                Text(tab.label, color = tint, style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

internal fun MonthTotals.balanceLabel() =
    (if (balanceCents < 0) "−" else "") + Money.formatCents(balanceCents)

@Composable
internal fun LedgerSummary(state: HomeUiState, openBudget: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val spent = state.living.budgetSpent
    val remaining = state.budgetCents - spent
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(colors.primaryContainer).clickable(onClick = openBudget).padding(16.dp)) {
        Text("${state.month.monthValue} 月净支出", style = MaterialTheme.typography.labelLarge)
        if (state.totals.returnedCents > 0) {
            Text(state.totals.returnBreakdown(), style = MaterialTheme.typography.bodySmall)
        }
        Text(netText(state.totals.netCents), style = MaterialTheme.typography.headlineLarge.tabularFigures(),
            fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("收入  ${state.totals.incomeText()}  ", color = LocalAppColors.current.income)
            Text("收支结余  ${state.totals.balanceLabel()}")
        }
        Spacer(Modifier.height(14.dp))
        if (state.hasBudget) {
            Text("预算已用 ${100 - budgetRemainingPercent(state.budgetCents, spent)}%",
                style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 4.dp))
            LinearProgressIndicator(
                progress = { budgetUsedFraction(state.budgetCents, spent) },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                color = if (remaining < 0) LocalAppColors.current.budgetOverspent else colors.primary,
                trackColor = colors.onPrimaryContainer.copy(alpha = .12f),
            )
            Spacer(Modifier.height(8.dp))
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (state.hasBudget) "日常预算 · ${budgetStatusText(remaining)}  ›  " else "＋ 设置预算",
                color = if (state.hasBudget && remaining < 0) LocalAppColors.current.budgetOverspent else colors.primary,
                style = MaterialTheme.typography.labelLarge)
            state.pace.dailyAvailable?.let {
                Text("明日起日均 ¥${Money.formatCents(it)}", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun BudgetGauge(state: HomeUiState) {
    val spent = state.living.budgetSpent
    val remaining = state.budgetCents - spent
    val tint = budgetLevelColor(budgetLevelOf(state.budgetCents, spent))
    val track = MaterialTheme.colorScheme.surfaceVariant
    val marker = MaterialTheme.colorScheme.onSurface
    val pace = state.pace
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.widthIn(max = 126.dp).fillMaxWidth().aspectRatio(2f)) {
                val stroke = Stroke(9.dp.toPx(), cap = StrokeCap.Round)
                val radius = size.width / 2 - stroke.width
                val center = Offset(size.width / 2, size.height - stroke.width / 2)
                fun arc(fraction: Float, color: androidx.compose.ui.graphics.Color) =
                    drawArc(color, 180f, 180f * fraction, false,
                        center - Offset(radius, radius), Size(radius * 2, radius * 2), style = stroke)
                arc(1f, track)
                if (spent > 0) arc(budgetUsedFraction(state.budgetCents, spent), tint)
                val angle = Math.PI * (1.0 + pace.elapsed.toDouble() / pace.days)
                val direction = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
                drawLine(marker, center + direction * (radius - stroke.width),
                    center + direction * (radius + stroke.width), 2.dp.toPx())
            }
            Text(if (remaining < 0) "已超支" else "剩余", color = tint, style = MaterialTheme.typography.bodySmall)
            Text("¥${Money.formatCents(remaining)}", color = tint,
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text("总额  ¥${Money.formatCents(state.budgetCents)}")
            Text("已用  ¥${Money.formatCents(spent)}", color = tint)
            Text("用量 ${100 - budgetRemainingPercent(state.budgetCents, spent)}%", color = tint)
            Text("刻度 · 已过 ${pace.elapsed}/${pace.days} 天", style = MaterialTheme.typography.bodySmall)
        }
    }
    if (state.living.returnedCents > 0) {
        Text("回款按原单抵扣 · 日常净支出 ${netText(state.living.netCents)}", style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(12.dp))
}
