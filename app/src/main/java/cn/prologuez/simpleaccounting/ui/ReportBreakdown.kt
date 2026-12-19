package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.ReportDimension
import cn.prologuez.simpleaccounting.domain.ReportShare
import cn.prologuez.simpleaccounting.domain.formatBasisPoints
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.scaled
import cn.prologuez.simpleaccounting.ui.theme.tabularFigures
import kotlin.math.abs
import kotlin.math.atan2

@Composable
internal fun BreakdownCard(
    state: ReportUiState,
    onDimensionChange: (ReportDimension) -> Unit,
    onShareTypeChange: (EntryType) -> Unit,
) {
    ReportCard(title = "分类报表") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(3.dp.scaled()),
        ) {
            SegmentButton(
                label = "分类",
                selected = state.dimension == ReportDimension.CATEGORY,
                onClick = { onDimensionChange(ReportDimension.CATEGORY) },
                modifier = Modifier.weight(1f),
            )
            SegmentButton(
                label = "标签",
                selected = state.dimension == ReportDimension.TAG,
                onClick = { onDimensionChange(ReportDimension.TAG) },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(14.dp.scaled()))

        if (state.aggregate.shares.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(190.dp.scaled()),
                contentAlignment = Alignment.Center,
            ) {
                DonutChart(shares = emptyList())
            }
        } else {
            DonutChart(shares = state.aggregate.shares)
            Text(
                text = "拖动旋转，点击区块查看详情",
                style = MaterialTheme.typography.labelSmall,
                color = LocalAppColors.current.secondaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp.scaled()),
            )
        }

        Spacer(modifier = Modifier.height(12.dp.scaled()))
        if (state.filters.type == null) Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(3.dp.scaled()),
        ) {
            SegmentButton(
                label = "支出",
                selected = state.shareType == EntryType.EXPENSE,
                onClick = { onShareTypeChange(EntryType.EXPENSE) },
                modifier = Modifier.weight(1f),
            )
            SegmentButton(
                label = "收入",
                selected = state.shareType == EntryType.INCOME,
                onClick = { onShareTypeChange(EntryType.INCOME) },
                modifier = Modifier.weight(1f),
            )
        }

        val totalCents = state.aggregate.shares.sumOf { it.amountCents }
        if (state.aggregate.shares.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp.scaled()))
            state.aggregate.shares.forEachIndexed { index, share ->
                ShareRow(
                    share = share,
                    color = shareColor(index),
                    fraction = if (totalCents == 0L) 0f else share.amountCents.toFloat() / totalCents,
                )
            }
        } else {
            Text(
                text = "当前收支类型与筛选条件下暂无数据",
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppColors.current.secondaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp.scaled()),
            )
        }
    }
}

@Composable
private fun SegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(34.dp.scaled())
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                LocalAppColors.current.secondaryText
            },
        )
    }
}

@Composable
private fun DonutChart(shares: List<ReportShare>) {
    val total = shares.sumOf { it.amountCents }
    var rotation by remember(shares) { mutableFloatStateOf(0f) }
    var selectedId by remember(shares) { mutableStateOf(shares.firstOrNull()?.id) }

    LaunchedEffect(shares) {
        if (shares.none { it.id == selectedId }) selectedId = shares.firstOrNull()?.id
    }
    val selected = shares.firstOrNull { it.id == selectedId }
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(196.dp.scaled())
                .pointerInput(shares) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var lastX = down.position.x
                        var horizontalDrag = 0f
                        var dragged = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!dragged && total > 0L && shares.isNotEmpty()) {
                                    val centerX = size.width / 2f
                                    val centerY = size.height / 2f
                                    val dx = change.position.x - centerX
                                    val dy = change.position.y - centerY
                                    val angle = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
                                    val normalized = (angle - (-90f + rotation) + 720f) % 360f
                                    var accumulated = 0f
                                    val match = shares.firstOrNull {
                                        val sweep = it.amountCents.toFloat() / total.toFloat() * 360f
                                        val hit = normalized >= accumulated &&
                                            normalized < accumulated + sweep
                                        accumulated += sweep
                                        hit
                                    }
                                    if (match != null) selectedId = match.id
                                }
                                break
                            }
                            val deltaX = change.position.x - lastX
                            lastX = change.position.x
                            horizontalDrag += deltaX
                            if (abs(horizontalDrag) >= DRAG_START_PX) {
                                dragged = true
                                rotation = (rotation + deltaX / 2.2f) % 360f
                                change.consume()
                            }
                        }
                    }
                },
        ) {
            val strokeWidth = 34.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            if (shares.isEmpty() || total <= 0L) {
                drawArc(
                    color = emptyColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(strokeWidth),
                )
            } else {
                var start = -90f + rotation
                shares.forEachIndexed { index, share ->
                    val sweep = share.amountCents.toFloat() / total.toFloat() * 360f
                    drawArc(
                        color = if (selected == null || share.id == selected.id) {
                            shareColor(index)
                        } else {
                            shareColor(index).copy(alpha = 0.45f)
                        },
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(strokeWidth),
                    )
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = selected?.name ?: "暂无数据",
                style = MaterialTheme.typography.labelMedium,
                color = LocalAppColors.current.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(112.dp.scaled()),
                textAlign = TextAlign.Center,
            )
            Text(
                text = selected?.let { formatBasisPoints(it.basisPoints) } ?: "—",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ShareRow(
    share: ReportShare,
    color: Color,
    fraction: Float,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp.scaled()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp.scaled())
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = share.name.take(1),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
        Spacer(modifier = Modifier.width(10.dp.scaled()))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = share.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = Money.formatCents(share.amountCents),
                    style = MaterialTheme.typography.bodyMedium.tabularFigures(),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp.scaled())
                        .clip(CircleShape),
                    color = color,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(modifier = Modifier.width(8.dp.scaled()))
                Text(
                    text = formatBasisPoints(share.basisPoints),
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalAppColors.current.secondaryText,
                )
            }
        }
    }
}

private val shareColors = listOf(
    Color(0xFFF2A93B),
    Color(0xFF5B8DEF),
    Color(0xFF66B57A),
    Color(0xFFE26D7A),
    Color(0xFF9A78D1),
    Color(0xFF42A5A8),
    Color(0xFFD9895B),
    Color(0xFF7E9B52),
    Color(0xFFB66FA5),
    Color(0xFF6B84C5),
)

private fun shareColor(index: Int): Color = shareColors[index % shareColors.size]

private const val DRAG_START_PX = 8f
