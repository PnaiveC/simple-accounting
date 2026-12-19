package cn.prologuez.simpleaccounting.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.ui.theme.AppColors
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.scaled
import cn.prologuez.simpleaccounting.ui.theme.tabularFigures
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun EntryList(
    state: HomeUiState,
    openBudget: () -> Unit,
    selectedIds: Set<Long>,
    openedRowId: Long,
    onAction: (MonthListAction) -> Unit,
) {
    val rows = state.rows
    val today = state.asOfDate
    val selectionMode = selectedIds.isNotEmpty()
    // 同一天只显示一次日期：分组标题写日期，组内从分类图标开始
    var toggled by rememberSaveable(today, state.month) { mutableStateOf(longArrayOf()) }
    val groups = remember(rows) { groupEntriesByDate(rows) }
    val listState = rememberLazyListState()

    // 一滚动就等于离开了那一行：把展开的删除收回去
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) onAction(MonthListAction.Dismissed)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    ) {
        if (!selectionMode) {
            item(key = "summary") {
                LedgerSummary(state, openBudget)
                state.visibleInsight?.let { SpendingInsightRow(it, state.month) }
            }
        }
        if (state.isEmpty) item { EmptyHint(monthLabel = formatMonthLabel(state.month)) }
        groups.forEach { group ->
            val day = group.date.toEpochDay()
            val expanded = group.date.expandedByDefault(today) xor (day in toggled)
            item(key = "date-$day") {
                DateGroupHeader(group, today, expanded) {
                    onAction(MonthListAction.Dismissed)
                    toggled = if (day in toggled) toggled.filterNot { it == day }.toLongArray() else toggled + day
                }
            }
            if (!expanded) return@forEach
            items(items = group.rows, key = { it.id }) { row ->
                EntryRowItem(
                    row = row,
                    isOpen = row.id == openedRowId,
                    isSelectionMode = selectionMode,
                    isSelected = row.id in selectedIds,
                    onClick = { onAction(MonthListAction.RowTapped(row.id)) },
                    onLongPress = { onAction(MonthListAction.RowLongPressed(row.id)) },
                    onDelete = { onAction(MonthListAction.DeleteRequested(row.id)) },
                    onDragSettled = { offsetPx, openWidthPx ->
                        onAction(MonthListAction.RowDragSettled(row.id, offsetPx, openWidthPx))
                    },
                    onSwipeRight = { distancePx, thresholdPx ->
                        onAction(MonthListAction.RowSwipeRight(distancePx, thresholdPx))
                    },
                )
            }
        }
    }
}

@Composable
private fun DateGroupHeader(group: EntryGroup, today: LocalDate, expanded: Boolean, toggle: () -> Unit) {
    val label = formatDateHeaderLabel(group.date, today)
    val hint = if (group.date > today) "未发生" else label.substringAfter(" ", "")
    HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().clickable(onClickLabel = if (expanded) "收起" else "展开", onClick = toggle)
        .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text(label.substringBefore(" "), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (hint.isNotEmpty()) Text("  $hint", style = MaterialTheme.typography.bodySmall,
            color = LocalAppColors.current.secondaryText)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            if (!expanded) group.daySummary().forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        Text(if (expanded) "  ▾" else "  ▸", color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * 一行账目：分类图标 + 分类 / 描述 + 带符号金额。
 *
 * - 左滑露出「删除」（把行内容左移，动作按钮在右侧底层）
 * - 长按进入多选态，右侧出现选择按钮，行内容跟着左移让位
 * - 日期已经在分组标题里，行内只留占位宽度，保证分类文字对齐
 *
 * 多选态下不响应左滑，避免两种手势打架。
 */
@Composable
private fun EntryRowItem(
    row: EntryRow,
    isOpen: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onDelete: () -> Unit,
    /** 拖动结束：把落点交给月度列表交互 module，由它判定该展开还是收回 */
    onDragSettled: (offsetPx: Float, openWidthPx: Float) -> Unit,
    /** 从原位右滑：把累计距离与阈值交给 module，由它判定要不要打开设置 */
    onSwipeRight: (distancePx: Float, thresholdPx: Float) -> Unit,
) {
    val appColors = LocalAppColors.current
    val actionWidth = ACTION_WIDTH.scaled()
    // 左滑只露出一个「删除」块，可滑动的距离就是它的宽度
    val actionsWidthPx = with(LocalDensity.current) { actionWidth.toPx() }
    val offset = remember { Animatable(0f) }
    var rightDragDistance by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val rightSwipeThresholdPx = with(LocalDensity.current) { RIGHT_SWIPE_THRESHOLD.toPx() }
    // 拖动回调挂在 key 只有 isSelectionMode 的 pointerInput 上，用最新值避免读到旧状态
    val currentIsOpen by rememberUpdatedState(isOpen)

    // 状态说这一行该展开 / 该收回、或进入选择态时，把它挪到位
    LaunchedEffect(isOpen, isSelectionMode) {
        offset.animateTo(if (isOpen && !isSelectionMode) -actionsWidthPx else 0f)
    }

    Box(modifier = Modifier.fillMaxWidth().clipToBounds()) {
        // 底层：左滑后露出的删除动作（编辑直接点单元格进入，不再重复放一个按钮）
        Row(
            modifier = Modifier.matchParentSize().then(
                if (!isOpen || isSelectionMode) Modifier.clearAndSetSemantics {} else Modifier,
            ),
            horizontalArrangement = Arrangement.End,
        ) {
            SwipeActionButton(
                label = "删除",
                background = appColors.deleteAction,
                width = actionWidth,
                onClick = onDelete,
            )
        }

        // 上层：账目内容 + 底部分隔线，左滑时整体左移
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(isSelectionMode) {
                    if (isSelectionMode) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { rightDragDistance = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            if (dragAmount > 0f && offset.value == 0f) {
                                // 从原位右滑：累计到阈值就交给 module 去开设置
                                rightDragDistance += dragAmount
                            } else {
                                rightDragDistance = 0f
                                scope.launch {
                                    offset.snapTo(
                                        (offset.value + dragAmount).coerceIn(-actionsWidthPx, 0f),
                                    )
                                }
                            }
                        },
                        onDragEnd = {
                            val distance = rightDragDistance
                            val landed = offset.value
                            rightDragDistance = 0f
                            if (distance >= rightSwipeThresholdPx) {
                                scope.launch { offset.snapTo(0f) }
                                onSwipeRight(distance, rightSwipeThresholdPx)
                            } else {
                                // 展开还是收回由 module 说了算
                                onDragSettled(landed, actionsWidthPx)
                                // 状态没变时（例如半开残留）这里按当前状态自己归位
                                scope.launch {
                                    offset.animateTo(
                                        if (currentIsOpen && !isSelectionMode) -actionsWidthPx else 0f,
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            rightDragDistance = 0f
                            onDragSettled(offset.value, actionsWidthPx)
                            scope.launch {
                                offset.animateTo(
                                    if (currentIsOpen && !isSelectionMode) -actionsWidthPx else 0f,
                                )
                            }
                        },
                    )
                }
                .pointerInput(isSelectionMode, isOpen) {
                    detectTapGestures(
                        onTap = {
                            // 点展开的那一行收回、点其它行打开账目，都由月度列表交互 module 判定
                            onClick()
                        },
                        onLongPress = {
                            if (isSelectionMode) onClick() else onLongPress()
                        },
                    )
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 7.dp.scaled()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryIcon(categoryName = row.categoryName)
                Spacer(modifier = Modifier.width(10.dp.scaled()))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = row.categoryName, style = MaterialTheme.typography.bodyMedium)
                    if (row.planId != 0L) Text(planName(row.planId), style = MaterialTheme.typography.labelSmall)
                    if (row.note.isNotBlank()) {
                        Text(
                            text = row.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = appColors.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp.scaled()))
                Text(
                    text = row.signedAmountText(),
                    style = MaterialTheme.typography.titleMedium.tabularFigures(),
                    fontWeight = FontWeight.SemiBold,
                    color = if (row.refundOf != null) MaterialTheme.colorScheme.primary else row.type.amountColor(appColors),
                )
                if (isSelectionMode) {
                    Spacer(modifier = Modifier.width(12.dp.scaled()))
                    SelectionIndicator(selected = isSelected)
                }
            }
            HorizontalDivider(Modifier.padding(start = 46.dp.scaled()), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
        }
    }
}

@Composable
private fun SwipeActionButton(
    label: String,
    background: Color,
    width: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(width)
            .padding(vertical = 6.dp.scaled()),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(background)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun SelectionIndicator(selected: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(24.dp.scaled())
            .clip(CircleShape)
            .background(if (selected) accent else Color.Transparent)
            .border(
                width = 2.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outline,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Text(
                text = "✓",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
private fun EmptyHint(monthLabel: String) {
    Text(
        text = "$monthLabel 还没有账目，点底部「＋」记一笔",
        style = MaterialTheme.typography.bodyMedium,
        color = LocalAppColors.current.secondaryText,
        modifier = Modifier.padding(top = 24.dp.scaled()),
    )
}

/** 首帧直接显示主页骨架，不用人为延时或开屏动画遮挡数据库读取。 */
@Composable
internal fun LoadingSkeleton() {
    Column(modifier = Modifier.padding(top = 16.dp.scaled())) {
        Text(
            text = "勤开源，俭节流",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "正在整理本月账目…",
            style = MaterialTheme.typography.bodySmall,
            color = LocalAppColors.current.secondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp.scaled(), bottom = 8.dp.scaled()),
        )
        repeat(3) { index ->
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
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Spacer(modifier = Modifier.width(12.dp.scaled()))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (index % 2 == 0) 0.42f else 0.58f)
                            .height(14.dp.scaled())
                            .clip(RoundedCornerShape(7.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Spacer(modifier = Modifier.height(7.dp.scaled()))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.28f)
                            .height(10.dp.scaled())
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                    )
                }
                Box(
                    modifier = Modifier
                        .width(72.dp.scaled())
                        .height(16.dp.scaled())
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
            }
            HorizontalDivider(Modifier.padding(start = 46.dp.scaled()), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
        }
    }
}
private fun EntryType.amountColor(appColors: AppColors): Color = when (this) {
    EntryType.INCOME -> appColors.income
    EntryType.EXPENSE -> appColors.expense
}

/** 左滑露出的删除按钮宽度：只放一个按钮，做窄一点，避免一整块大红影响观感。 */
private val ACTION_WIDTH = 56.dp

/** 内容区从原位右滑打开设置的触发距离（标题区不参与）。 */
private val RIGHT_SWIPE_THRESHOLD = 72.dp
