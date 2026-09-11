package cn.prologuez.simpleaccounting.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.prologuez.simpleaccounting.SimpleAccountingApp
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.MonthTotals
import cn.prologuez.simpleaccounting.ui.theme.AppColors
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.SimpleAccountingTheme
import java.time.LocalDate
import java.time.YearMonth

/** 表单状态：-1 表示不在记一笔界面，0 表示新建，>0 表示编辑对应 id 的账目。 */
private const val FORM_CLOSED = -1L
private const val FORM_NEW_ENTRY = 0L

/**
 * 有状态入口：当月列表与合计取自 [HomeViewModel]，数据来自本地数据库。
 *
 * 设置入口（齿轮 -> T7）尚未接线，暂时给「开发中」提示，避免点了没反应。
 */
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as SimpleAccountingApp).container
    }
    val viewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.factory(
            entryRepository = container.entryRepository,
            categoryRepository = container.categoryRepository,
        ),
    )
    val state by viewModel.uiState.collectAsState()

    var formEntryId by rememberSaveable { mutableLongStateOf(FORM_CLOSED) }

    if (formEntryId != FORM_CLOSED) {
        EntryFormScreen(
            entryId = formEntryId.takeIf { it != FORM_NEW_ENTRY },
            onClose = { formEntryId = FORM_CLOSED },
            modifier = modifier,
        )
        return
    }

    HomeContent(
        state = state,
        onSettingsClick = { context.showPlaceholderTip("设置界面将在 T7 实现") },
        onAddClick = { formEntryId = FORM_NEW_ENTRY },
        onEntryClick = { formEntryId = it },
        modifier = modifier,
    )
}

/** 无状态内容：只根据 [state] 渲染，预览与以后的截图测试都可以直接喂数据。 */
@Composable
private fun HomeContent(
    state: HomeUiState,
    onSettingsClick: () -> Unit,
    onAddClick: () -> Unit,
    onEntryClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            HomeTopBar(
                month = formatMonthLabel(state.month),
                onSettingsClick = onSettingsClick,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Text(text = "＋", style = MaterialTheme.typography.headlineSmall)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            MonthSummary(totals = state.totals)
            HorizontalDivider(modifier = Modifier.padding(top = 12.dp))

            // 中间区域吃掉剩余高度：底部预留区因此始终贴底
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                // 首次读取期间留白，避免先闪一下「本月还没有账目」
                if (!state.isLoading) {
                    if (state.isEmpty) {
                        EmptyHint()
                    } else {
                        EntryList(rows = state.rows, onEntryClick = onEntryClick)
                    }
                }
            }

            ReservedBottomArea()
        }
    }
}

/**
 * 顶部栏：月份居中，齿轮固定在左侧，底部用分隔线与内容区隔开。
 *
 * 用 statusBarsPadding() 避让系统状态栏，否则顶栏内容会与状态栏（时间、电量）重叠。
 */
@Composable
private fun HomeTopBar(
    month: String,
    onSettingsClick: () -> Unit,
) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp),
        ) {
            Text(
                text = month,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.align(Alignment.Center),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
                    .clickable(onClick = onSettingsClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "⚙", style = MaterialTheme.typography.titleLarge)
            }
        }
        HorizontalDivider()
    }
}

/**
 * 月度收支合计：收入、支出各占一行（不并排）。
 */
@Composable
private fun MonthSummary(totals: MonthTotals) {
    val appColors = LocalAppColors.current
    Column(modifier = Modifier.padding(top = 16.dp)) {
        SummaryLine(label = "收入", value = totals.incomeText(), color = appColors.income)
        SummaryLine(label = "支出", value = totals.expenseText(), color = appColors.expense)
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = LocalAppColors.current.secondaryText,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@Composable
private fun EntryList(
    rows: List<EntryRow>,
    onEntryClick: (Long) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(items = rows, key = { it.id }) { row ->
            EntryRowItem(row = row, onClick = { onEntryClick(row.id) })
        }
    }
}

/**
 * 一行账目：日期 + 分类 / 描述 + 带符号金额。点击进入编辑（T5）。
 */
@Composable
private fun EntryRowItem(
    row: EntryRow,
    onClick: () -> Unit,
) {
    val appColors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = formatDateLabel(row.date),
            style = MaterialTheme.typography.labelMedium,
            color = appColors.secondaryText,
            modifier = Modifier.width(48.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = row.categoryName, style = MaterialTheme.typography.bodyLarge)
            if (row.note.isNotBlank()) {
                Text(
                    text = row.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = appColors.secondaryText,
                )
            }
        }
        Text(
            text = row.signedAmountText(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = row.type.amountColor(appColors),
        )
    }
}

@Composable
private fun EmptyHint() {
    Text(
        text = "本月还没有账目，点右下角「＋」记一笔",
        style = MaterialTheme.typography.bodyMedium,
        color = LocalAppColors.current.secondaryText,
        modifier = Modifier.padding(top = 24.dp),
    )
}

/**
 * 底部预留区：左侧预算栏、右侧规划栏的位置。
 *
 * v1 不实现这两块，但先把高度占住并把 FAB 的位置让开，
 * 避免 v1.1 加预算栏时整页布局返工（见 plan.md 的【补充】）。
 */
@Composable
private fun ReservedBottomArea() {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(RESERVED_BOTTOM_HEIGHT)
                .padding(start = 16.dp, end = 88.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .dashedBorder(color = MaterialTheme.colorScheme.outlineVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "预算栏 · 规划栏（v1.1）",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalAppColors.current.secondaryText,
                )
            }
        }
    }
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

private fun EntryType.amountColor(appColors: AppColors): Color = when (this) {
    EntryType.INCOME -> appColors.income
    EntryType.EXPENSE -> appColors.expense
}

private val RESERVED_BOTTOM_HEIGHT = 96.dp

/** 临时提示：正式功能接入后（T7）删除。 */
private fun Context.showPlaceholderTip(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

@Preview(showBackground = true)
@Composable
private fun HomeContentPreview() {
    SimpleAccountingTheme {
        HomeContent(
            state = HomeUiState(
                month = YearMonth.of(2026, 9),
                totals = MonthTotals(incomeCents = 800_000L, expenseCents = 12_345L),
                rows = listOf(
                    EntryRow(
                        id = 3L,
                        date = LocalDate.of(2026, 9, 11),
                        categoryName = "吃饭",
                        note = "午饭",
                        type = EntryType.EXPENSE,
                        amountCents = 3_200L,
                    ),
                    EntryRow(
                        id = 2L,
                        date = LocalDate.of(2026, 9, 10),
                        categoryName = "交通",
                        note = "地铁",
                        type = EntryType.EXPENSE,
                        amountCents = 600L,
                    ),
                    EntryRow(
                        id = 1L,
                        date = LocalDate.of(2026, 9, 1),
                        categoryName = "其它",
                        note = "工资",
                        type = EntryType.INCOME,
                        amountCents = 800_000L,
                    ),
                ),
            ),
            onSettingsClick = {},
            onAddClick = {},
            onEntryClick = {},
        )
    }
}
