package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.BudgetLevel
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.budgetLevelOf
import cn.prologuez.simpleaccounting.domain.budgetRemainingCents
import cn.prologuez.simpleaccounting.domain.budgetRemainingPercent
import cn.prologuez.simpleaccounting.domain.budgetUsedFraction
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.scaled
import cn.prologuez.simpleaccounting.ui.theme.tabularFigures

/**
 * 预算页月度额度编辑入口。
 *
 * 两种状态：
 * 未设置时提供预算编辑入口，已设置时展示总额、使用率和预算状态。
 *
 * 阈值配色（plan.md 预算栏「颜色阈值逻辑」）：剩余 >25% 主色，≤25% 橙字黄条，
 * 超支深橙。颜色只作辅助，百分比与剩余金额都是文字，色觉障碍用户也读得出来。
 */
@Composable
fun BudgetBar(
    elapsed: Int,
    days: Int,
    monthLabel: String,
    budgetCents: Long,
    spentCents: Long,
    previousBudgetCents: Long,
    onSaveBudget: (Long) -> Unit,
    onClearBudget: () -> Unit,
    onUsePreviousBudget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showEditor by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
        ) {
            if (budgetCents > 0L) {
                BudgetSummary(
                    elapsed = elapsed,
                    days = days,
                    budgetCents = budgetCents,
                    spentCents = spentCents,
                    onClick = { showEditor = true },
                )
            } else {
                EmptyBudgetEntry(onClick = { showEditor = true })
            }
        }
    }

    if (showEditor) {
        BudgetEditorDialog(
            monthLabel = monthLabel,
            budgetCents = budgetCents,
            previousBudgetCents = previousBudgetCents,
            onSave = onSaveBudget,
            onClear = onClearBudget,
            onUsePreviousBudget = onUsePreviousBudget,
            onDismiss = { showEditor = false },
        )
    }
}

/** 未设置预算：虚线圆角框 + 大号「＋」+ 灰字提示。 */
@Composable
private fun EmptyBudgetEntry(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp.scaled())
            .clip(RoundedCornerShape(12.dp))
            .dashedBorder(color = MaterialTheme.colorScheme.outlineVariant)
            .clickable(
                onClickLabel = "设置预算",
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "＋",
                style = MaterialTheme.typography.headlineSmall,
                color = LocalAppColors.current.secondaryText,
            )
            Text(
                text = "设置预算",
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.secondaryText,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetSummary(
    elapsed: Int,
    days: Int,
    budgetCents: Long,
    spentCents: Long,
    onClick: () -> Unit,
) {
    val level = budgetLevelOf(budgetCents, spentCents)
    val remainingCents = budgetRemainingCents(budgetCents, spentCents)
    val remainingPercent = budgetRemainingPercent(budgetCents, spentCents)
    val levelColor = budgetLevelColor(level)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                onClickLabel = "修改预算",
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp.scaled())) {
            Text(
                text = "修改预算  ›",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium.tabularFigures(),
            )
            Text(
                text = "已用 ${100 - remainingPercent}%",
                style = MaterialTheme.typography.labelLarge.tabularFigures(),
                color = levelColor,
            )
        }
        Spacer(modifier = Modifier.height(6.dp.scaled()))
        BudgetProgressBar(
            fraction = budgetUsedFraction(budgetCents, spentCents),
            color = budgetBarColor(level),
        )
        Spacer(modifier = Modifier.height(6.dp.scaled()))
        if (elapsed in 1 until days) {
            Text("时间进度  $elapsed / $days 天 · ${(elapsed * 100 + days / 2) / days}%", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(6.dp))
            BudgetProgressBar(elapsed.toFloat() / days, LocalAppColors.current.secondaryText)
            Spacer(Modifier.height(6.dp))
        }
        Text(
            text = budgetStatusText(remainingCents),
            style = MaterialTheme.typography.bodySmall.tabularFigures(),
            fontWeight = if (level == BudgetLevel.NORMAL) FontWeight.Normal else FontWeight.SemiBold,
            color = if (level == BudgetLevel.NORMAL) LocalAppColors.current.secondaryText else levelColor,
        )
    }
}

/** 进度条：底色轨道 + 按比例填充，超支时满格。 */
@Composable
internal fun BudgetProgressBar(
    fraction: Float,
    color: Color,
) {
    val used = fraction.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(PROGRESS_HEIGHT.scaled())
            .clip(RoundedCornerShape(PROGRESS_HEIGHT / 2))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (used > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(used.coerceAtLeast(0.01f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(PROGRESS_HEIGHT / 2))
                    .background(color),
            )
        }
    }
}

/**
 * 预算编辑弹窗（B4）：复用记一笔的自绘键盘与金额规则。
 *
 * 支持修改、清除，以及在上月设过预算时一键「沿用上月预算」。
 */
@Composable
internal fun BudgetEditorDialog(
    subject: String = "月度预算",
    monthLabel: String,
    budgetCents: Long,
    previousBudgetCents: Long,
    onSave: (Long) -> Unit,
    onClear: () -> Unit,
    onUsePreviousBudget: () -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember {
        mutableStateOf(if (budgetCents > 0L) Money.formatCentsForInput(budgetCents) else "")
    }
    val cents = Money.parseYuanToCents(input)
    val incomplete = input.isEmpty() || input.endsWith(".")
    val error = if (!incomplete && cents == null) "金额要大于 0，且最多两位小数" else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "$subject · $monthLabel", maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // 字体放大时弹窗内容可能超出高度，允许滚动，别被裁掉
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "¥",
                        style = MaterialTheme.typography.headlineSmall,
                        color = LocalAppColors.current.secondaryText,
                        modifier = Modifier.padding(bottom = 4.dp.scaled()),
                    )
                    Spacer(modifier = Modifier.width(6.dp.scaled()))
                    Text(
                        text = input.ifEmpty { "0.00" },
                        style = MaterialTheme.typography.headlineMedium.tabularFigures(),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp.scaled()),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp.scaled()))
                AmountKeypad(
                    onKey = { key -> input = AmountInput.applyKey(input, key) },
                    keyHeight = DIALOG_KEY_HEIGHT,
                )
                if (previousBudgetCents > 0L) {
                    TextButton(
                        onClick = {
                            onUsePreviousBudget()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = "沿用上月预算 ¥${Money.formatCents(previousBudgetCents)}")
                    }
                }
                if (budgetCents > 0L) {
                    TextButton(
                        onClick = {
                            onClear()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "清除预算",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    cents?.let(onSave)
                    onDismiss()
                },
                enabled = cents != null,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

/** 剩余 ≤25% 的文字色：橙，其余用主色。 */
@Composable
private fun budgetLevelColor(level: BudgetLevel): Color = when (level) {
    BudgetLevel.NORMAL -> MaterialTheme.colorScheme.primary
    BudgetLevel.LOW -> LocalAppColors.current.budgetLowText
    BudgetLevel.OVERSPENT -> LocalAppColors.current.budgetOverspent
}

/** 进度条颜色：正常主色 / 预警黄 / 超支深橙。 */
@Composable
internal fun budgetBarColor(level: BudgetLevel): Color = when (level) {
    BudgetLevel.NORMAL -> MaterialTheme.colorScheme.primary
    BudgetLevel.LOW -> LocalAppColors.current.budgetLowBar
    BudgetLevel.OVERSPENT -> LocalAppColors.current.budgetOverspent
}

private fun Modifier.dashedBorder(
    color: Color,
    cornerRadius: Dp = 12.dp,
    strokeWidth: Dp = 1.dp,
): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = Stroke(
            width = strokeWidth.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f),
        ),
    )
}

private val PROGRESS_HEIGHT = 8.dp

/** 弹窗里的键盘矮一点，避免弹窗整体过高被裁。 */
private val DIALOG_KEY_HEIGHT = 44.dp

