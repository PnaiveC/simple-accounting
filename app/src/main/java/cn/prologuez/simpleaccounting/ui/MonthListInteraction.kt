package cn.prologuez.simpleaccounting.ui

/**
 * 月度列表的交互：选择态、左滑展开、待确认删除。
 *
 * 这里只有规则——状态是不变值，规则是纯函数，没有 Compose、没有数据库。
 * 界面把「点了哪一行 / 长按 / 拖动结束时的位置」翻译成 [MonthListAction] 喂进来，
 * 再把返回的 state 渲染出去；一次性结果走 [MonthListEffect]。
 * 这样这些规则能直接跑在 `src/test` 的 JVM 用例里，不必上模拟器（见 `docs/adr/0001`）。
 */

/** 没有展开任何一行。 */
internal const val NO_ROW = -1L

/** 月度列表此刻的交互状态。 */
data class MonthListState(
    /** 左滑展开的那一行；[NO_ROW] 表示没有 */
    val openedRowId: Long = NO_ROW,
    /** 选择态里被选中的账目 */
    val selectedIds: Set<Long> = emptySet(),
    /** 待确认删除的账目：已经在二次确认里等着点头 */
    val pendingDeleteIds: Set<Long> = emptySet(),
) {
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()

    val hasPendingDelete: Boolean get() = pendingDeleteIds.isNotEmpty()
}

/** 界面能发起的动作。 */
sealed interface MonthListAction {
    data class RowTapped(val id: Long) : MonthListAction

    data class RowLongPressed(val id: Long) : MonthListAction

    /** 拖动结束：[offsetPx] 是落点（0 为原位，负数为向左展开），[openWidthPx] 是删除块宽度 */
    data class RowDragSettled(
        val id: Long,
        val offsetPx: Float,
        val openWidthPx: Float,
    ) : MonthListAction

    /** 从原位右滑：[distancePx] 是累计距离，[thresholdPx] 是打开设置面板的阈值 */
    data class RowSwipeRight(val distancePx: Float, val thresholdPx: Float) : MonthListAction

    /** 左滑露出的删除块被点了 */
    data class DeleteRequested(val id: Long) : MonthListAction

    /** 点了列表以外的地方（或列表的空白处）：展开的那一行该收回了 */
    data object Dismissed : MonthListAction

    /** 多选态底部操作条的「删除」 */
    data object SelectionDeleteRequested : MonthListAction

    data object SelectionCancelled : MonthListAction

    data object DeleteConfirmed : MonthListAction

    data object DeleteDismissed : MonthListAction

    /** 换了月份：展开与选择都要清掉 */
    data object MonthChanged : MonthListAction
}

/** 一次性结果：调用方消费完就没了，不留在 state 里。 */
sealed interface MonthListEffect {
    /** 打开某条账目去编辑 */
    data class OpenEntry(val id: Long) : MonthListEffect

    /** 内容区右滑越过阈值，要打开设置面板 */
    data object OpenSettings : MonthListEffect

    /** 二次确认点过头了：这批账目可以删了 */
    data class DeleteEntries(val ids: Set<Long>) : MonthListEffect
}

data class MonthListTransition(
    val state: MonthListState,
    val effect: MonthListEffect? = null,
)

/**
 * 月度列表的全部交互规则。
 *
 * - 选择态下点击是勾选 / 取消勾选，不是打开账目；长按同样切换勾选。
 * - 左滑滑过一半才算展开，同时只允许一行为此状态；选择态下不响应左滑。
 * - 打开别的账目、点空白处，都会把展开的行收回。
 * - 删除一律先进「待确认删除」，点头才输出一次 [MonthListEffect.DeleteEntries]。
 */
fun reduceMonthList(state: MonthListState, action: MonthListAction): MonthListTransition = when (action) {
    is MonthListAction.RowTapped ->
        when {
            state.isSelectionMode ->
                MonthListTransition(state.copy(selectedIds = toggleSelection(state.selectedIds, action.id)))

            // 点已经展开的那一行先收回，不打开账目
            state.openedRowId == action.id -> MonthListTransition(state.copy(openedRowId = NO_ROW))

            // 打开别的账目：顺手把展开的行收回，免得回到列表时它还半开着
            else -> MonthListTransition(
                state.copy(openedRowId = NO_ROW),
                MonthListEffect.OpenEntry(action.id),
            )
        }

    is MonthListAction.RowLongPressed ->
        if (state.isSelectionMode) {
            MonthListTransition(state.copy(selectedIds = toggleSelection(state.selectedIds, action.id)))
        } else {
            MonthListTransition(
                state.copy(openedRowId = NO_ROW, selectedIds = setOf(action.id)),
            )
        }

    is MonthListAction.RowDragSettled ->
        if (state.isSelectionMode) {
            MonthListTransition(state)
        } else {
            val open = action.openWidthPx > 0f && action.offsetPx <= -action.openWidthPx / 2f
            MonthListTransition(state.copy(openedRowId = if (open) action.id else NO_ROW))
        }

    is MonthListAction.RowSwipeRight ->
        if (action.thresholdPx > 0f && action.distancePx >= action.thresholdPx) {
            MonthListTransition(state.copy(openedRowId = NO_ROW), MonthListEffect.OpenSettings)
        } else {
            MonthListTransition(state)
        }

    is MonthListAction.DeleteRequested ->
        MonthListTransition(
            state.copy(openedRowId = NO_ROW, pendingDeleteIds = setOf(action.id)),
        )

    MonthListAction.Dismissed ->
        MonthListTransition(state.copy(openedRowId = NO_ROW))

    MonthListAction.SelectionDeleteRequested ->
        if (state.selectedIds.isEmpty()) {
            MonthListTransition(state)
        } else {
            MonthListTransition(state.copy(pendingDeleteIds = state.selectedIds))
        }

    MonthListAction.SelectionCancelled ->
        MonthListTransition(state.copy(selectedIds = emptySet()))

    MonthListAction.DeleteConfirmed ->
        if (state.pendingDeleteIds.isEmpty()) {
            MonthListTransition(state)
        } else {
            MonthListTransition(
                state.copy(
                    openedRowId = NO_ROW,
                    selectedIds = emptySet(),
                    pendingDeleteIds = emptySet(),
                ),
                MonthListEffect.DeleteEntries(state.pendingDeleteIds),
            )
        }

    MonthListAction.DeleteDismissed ->
        MonthListTransition(state.copy(pendingDeleteIds = emptySet()))

    MonthListAction.MonthChanged -> MonthListTransition(MonthListState())
}

/** 选择态下点 / 长按同一条：在「选中」与「取消选中」之间切换。 */
internal fun toggleSelection(selected: Set<Long>, id: Long): Set<Long> =
    if (id in selected) selected - id else selected + id
