package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.text.style.TextOverflow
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
 * 首页底部预算栏（v1.1 的第一项功能）。
 *
 * 两种状态：
 * - 未设置：虚线圆角框 + 大号「＋」+ 灰字「点击添加本月预算」，点开是预算编辑弹窗
 * - 已设置：本月总预算 / 已用占比进度条 / 当前剩余预算（超支时换成 ⚠️ 提示）
 *
 * 阈值配色（plan.md 预算栏「颜色阈值逻辑」）：剩余 >25% 主色，≤25% 橙字黄条，
 * 超支深橙。颜色只作辅助，百分比与剩余金额都是文字，色觉障碍用户也读得出来。
 * 底部加 `navigationBarsPadding()`，手势导航条不会盖住这一栏。
 */
@Composable
fun BudgetBar(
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
                .navigationBarsPadding()
                .padding(
                    start = 16.dp.scaled(),
                    // 给右下角悬浮按钮留出通道，预算栏内容不钻到它下面
                    end = FAB_LANE_WIDTH.scaled(),
                    top = 10.dp.scaled(),
                    bottom = 10.dp.scaled(),
                ),
        ) {
            if (budgetCents > 0L) {
                BudgetSummary(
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
                onClickLabel = "添加本月预算",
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
                text = "点击添加本月预算",
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.secondaryText,
            )
        }
    }
}

/** 已设置预算：总额 + 已用占比 + 进度条 + 剩余（超支时换成 ⚠️ 提示）。整块可点，进编辑弹窗。 */
@Composable
private fun BudgetSummary(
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
                onClickLabel = "修改本月预算",
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "本月总预算：¥${Money.formatCents(budgetCents)}",
                style = MaterialTheme.typography.bodyMedium.tabularFigures(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // 大字号下总额与百分比会贴到一起，留出固定间隙
            Spacer(modifier = Modifier.width(8.dp.scaled()))
            Text(
                text = "已用 ${100 - remainingPercent}%",
                style = MaterialTheme.typography.labelLarge.tabularFigures(),
                color = levelColor,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.height(6.dp.scaled()))
        BudgetProgressBar(
            fraction = budgetUsedFraction(budgetCents, spentCents),
            color = budgetBarColor(level),
        )
        Spacer(modifier = Modifier.height(6.dp.scaled()))
        if (level == BudgetLevel.OVERSPENT) {
            Text(
                text = "⚠ 本月已超支 · 剩余 ¥-${Money.formatCents(-remainingCents)}",
                style = MaterialTheme.typography.bodySmall.tabularFigures(),
                fontWeight = FontWeight.SemiBold,
                color = levelColor,
            )
        } else {
            Text(
                text = "当前剩余预算：¥${Money.formatCents(remainingCents)}",
                style = MaterialTheme.typography.bodySmall.tabularFigures(),
                fontWeight = if (level == BudgetLevel.LOW) FontWeight.SemiBold else FontWeight.Normal,
                color = if (level == BudgetLevel.LOW) levelColor else LocalAppColors.current.secondaryText,
            )
        }
    }
}

/** 进度条：底色轨道 + 按比例填充，超支时满格。 */
@Composable
private fun BudgetProgressBar(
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
private fun BudgetEditorDialog(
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
        title = { Text(text = "本月预算 · $monthLabel") },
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
private fun budgetBarColor(level: BudgetLevel): Color = when (level) {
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

/** 右下角悬浮按钮的通道宽度，与首页预留区保持一致。 */
private val FAB_LANE_WIDTH = 88.dp

private val PROGRESS_HEIGHT = 8.dp

/** 弹窗里的键盘矮一点，避免弹窗整体过高被裁。 */
private val DIALOG_KEY_HEIGHT = 44.dp

