package cn.prologuez.simpleaccounting.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 月度列表的交互规则：选择态、左滑展开、待确认删除。
 *
 * 全部跑在 JVM 上，不需要模拟器（见 docs/adr/0001）。
 * 原来 SelectionTest 的两条用例（勾选 / 重复勾选）也并在这里。
 */
class MonthListInteractionTest {

    /** 删除块宽度：不关心真实密度，只要一个大于 0 的宽度 */
    private val openWidthPx = 168f

    private fun reduce(state: MonthListState, action: MonthListAction) = reduceMonthList(state, action)

    @Test
    fun `点一行是打开那条账目`() {
        val transition = reduce(MonthListState(), MonthListAction.RowTapped(7L))

        assertEquals(MonthListEffect.OpenEntry(7L), transition.effect)
    }

    @Test
    fun `点已经展开的那一行只收回，不打开账目`() {
        val transition = reduce(MonthListState(openedRowId = 7L), MonthListAction.RowTapped(7L))

        assertNull(transition.effect)
        assertEquals(NO_ROW, transition.state.openedRowId)
    }

    @Test
    fun `长按进入选择态并顺手收回展开的行`() {
        val transition = reduce(MonthListState(openedRowId = 3L), MonthListAction.RowLongPressed(7L))

        assertTrue(transition.state.isSelectionMode)
        assertEquals(setOf(7L), transition.state.selectedIds)
        assertEquals(NO_ROW, transition.state.openedRowId)
    }

    @Test
    fun `选择态下点击是勾选与取消勾选，不打开账目`() {
        var state = reduce(MonthListState(), MonthListAction.RowLongPressed(1L)).state
        state = reduce(state, MonthListAction.RowTapped(2L)).state
        assertEquals(setOf(1L, 2L), state.selectedIds)

        val transition = reduce(state, MonthListAction.RowTapped(2L))
        assertNull(transition.effect)
        assertEquals(setOf(1L), transition.state.selectedIds)

        state = reduce(transition.state, MonthListAction.RowTapped(1L)).state
        assertTrue(state.selectedIds.isEmpty())
        assertFalse(state.isSelectionMode)
    }

    @Test
    fun `长按已选中的一条会取消勾选`() {
        val transition = reduce(
            MonthListState(selectedIds = setOf(1L, 2L)),
            MonthListAction.RowLongPressed(1L),
        )

        assertEquals(setOf(2L), transition.state.selectedIds)
    }

    @Test
    fun `重复勾选同一条不会重复计数`() {
        var state = reduce(MonthListState(), MonthListAction.RowLongPressed(7L)).state
        state = reduce(state, MonthListAction.RowLongPressed(7L)).state

        assertTrue(state.selectedIds.isEmpty())
    }

    @Test
    fun `左滑滑过一半才算展开`() {
        val transition = reduce(
            MonthListState(),
            MonthListAction.RowDragSettled(5L, -openWidthPx, openWidthPx),
        )

        assertEquals(5L, transition.state.openedRowId)
    }

    @Test
    fun `左滑没过一半收回`() {
        val transition = reduce(
            MonthListState(openedRowId = 5L),
            MonthListAction.RowDragSettled(5L, -openWidthPx / 4f, openWidthPx),
        )

        assertEquals(NO_ROW, transition.state.openedRowId)
    }

    @Test
    fun `展开新的一行会收掉旧的那一行`() {
        val transition = reduce(
            MonthListState(openedRowId = 5L),
            MonthListAction.RowDragSettled(6L, -openWidthPx, openWidthPx),
        )

        assertEquals(6L, transition.state.openedRowId)
    }

    @Test
    fun `选择态下左滑被忽略`() {
        val transition = reduce(
            MonthListState(openedRowId = 5L, selectedIds = setOf(9L)),
            MonthListAction.RowDragSettled(6L, -openWidthPx, openWidthPx),
        )

        assertEquals(5L, transition.state.openedRowId)
    }

    @Test
    fun `左滑露出的删除先进待确认删除`() {
        val transition = reduce(MonthListState(openedRowId = 5L), MonthListAction.DeleteRequested(5L))

        assertEquals(setOf(5L), transition.state.pendingDeleteIds)
        assertTrue(transition.state.hasPendingDelete)
        assertEquals(NO_ROW, transition.state.openedRowId)
        assertNull(transition.effect)
    }

    @Test
    fun `操作条的删除把选中的一批放进待确认删除`() {
        val transition = reduce(
            MonthListState(selectedIds = setOf(1L, 2L)),
            MonthListAction.SelectionDeleteRequested,
        )

        assertEquals(setOf(1L, 2L), transition.state.pendingDeleteIds)
        assertEquals(setOf(1L, 2L), transition.state.selectedIds)
    }

    @Test
    fun `没有选中任何一条时操作条的删除不做事`() {
        val transition = reduce(MonthListState(), MonthListAction.SelectionDeleteRequested)

        assertTrue(transition.state.pendingDeleteIds.isEmpty())
        assertNull(transition.effect)
    }

    @Test
    fun `确认删除输出一次性事件并清场`() {
        val state = MonthListState(
            openedRowId = 5L,
            selectedIds = setOf(1L, 2L),
            pendingDeleteIds = setOf(1L, 2L),
        )

        val transition = reduce(state, MonthListAction.DeleteConfirmed)

        assertEquals(MonthListEffect.DeleteEntries(setOf(1L, 2L)), transition.effect)
        assertEquals(MonthListState(), transition.state)
    }

    @Test
    fun `没有待删项时确认删除不输出事件`() {
        val transition = reduce(MonthListState(), MonthListAction.DeleteConfirmed)

        assertNull(transition.effect)
        assertEquals(MonthListState(), transition.state)
    }

    @Test
    fun `取消删除只清待确认，选择态留着`() {
        val transition = reduce(
            MonthListState(selectedIds = setOf(1L), pendingDeleteIds = setOf(1L)),
            MonthListAction.DeleteDismissed,
        )

        assertTrue(transition.state.pendingDeleteIds.isEmpty())
        assertEquals(setOf(1L), transition.state.selectedIds)
    }

    @Test
    fun `点开别的账目会收掉展开的那一行`() {
        val transition = reduce(MonthListState(openedRowId = 5L), MonthListAction.RowTapped(6L))

        assertEquals(MonthListEffect.OpenEntry(6L), transition.effect)
        assertEquals(NO_ROW, transition.state.openedRowId)
    }

    @Test
    fun `点列表以外的地方收回展开的行，不动选择与待确认`() {
        val state = MonthListState(
            openedRowId = 5L,
            selectedIds = setOf(1L),
            pendingDeleteIds = setOf(9L),
        )

        val transition = reduce(state, MonthListAction.Dismissed)

        assertEquals(NO_ROW, transition.state.openedRowId)
        assertEquals(setOf(1L), transition.state.selectedIds)
        assertEquals(setOf(9L), transition.state.pendingDeleteIds)
        assertNull(transition.effect)
    }

    @Test
    fun `内容区右滑越过阈值打开设置并收回展开的行`() {
        val transition = reduce(
            MonthListState(openedRowId = 5L),
            MonthListAction.RowSwipeRight(distancePx = 80f, thresholdPx = 72f),
        )

        assertEquals(MonthListEffect.OpenSettings, transition.effect)
        assertEquals(NO_ROW, transition.state.openedRowId)
    }

    @Test
    fun `内容区右滑没到阈值什么都不发生`() {
        val transition = reduce(
            MonthListState(),
            MonthListAction.RowSwipeRight(distancePx = 40f, thresholdPx = 72f),
        )

        assertNull(transition.effect)
        assertEquals(MonthListState(), transition.state)
    }

    @Test
    fun `换月清掉展开、选择与待确认`() {
        val state = MonthListState(
            openedRowId = 5L,
            selectedIds = setOf(1L),
            pendingDeleteIds = setOf(1L),
        )

        val transition = reduce(state, MonthListAction.MonthChanged)

        assertEquals(MonthListState(), transition.state)
        assertNull(transition.effect)
    }
}
