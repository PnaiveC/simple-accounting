package cn.prologuez.simpleaccounting.ui

import androidx.lifecycle.SavedStateHandle

import cn.prologuez.simpleaccounting.data.repository.CategoryCatalog
import cn.prologuez.simpleaccounting.data.repository.EntryFormSaver
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.testing.InMemoryLastUsedCategoryStore
import cn.prologuez.simpleaccounting.testing.InMemoryLedger
import cn.prologuez.simpleaccounting.testing.MainDispatcherRule
import java.time.LocalDate
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test

/**
 * 表单 ViewModel 的行为：打开时重置、编辑时回填、保存后记住分类。
 *
 * 这里专门覆盖过一个真实 bug：ViewModel 跟着 Activity 存活，保存后再点「＋」
 * 会复用上一次的「已完成」状态，表单一闪而过。
 *
 * S1 之后跑在 JVM 上（内存账本 adapter），不必起模拟器。
 */
class EntryFormViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val today = LocalDate.of(2026, 9, 11)
    private var nowMillis = 1_000L

    private val ledger = InMemoryLedger(now = { nowMillis })
    private val catalog = CategoryCatalog(ledger.categories, InMemoryLastUsedCategoryStore())

    private fun entryFormViewModel(
        saver: EntryFormSaver = ledger.entryFormSaver,
        savedState: SavedStateHandle = SavedStateHandle(),
        scenes: List<cn.prologuez.simpleaccounting.domain.Scene> = emptyList(),
    ) = EntryFormViewModel(
        entryRepository = ledger.entries,
        categoryCatalog = catalog,
        tagRepository = ledger.tags,
        entryFormSaver = saver,
        loadScenes = { scenes },
        today = { today },
        savedState = savedState,
    )

    @Test
    fun `场景按日期预选且手动改选优先`() = runBlocking {
        val day = today.toEpochDay()
        val scene = cn.prologuez.simpleaccounting.domain.Scene("2026-09", 8, day, day, true, false, 0, 0, 0)
        val form = entryFormViewModel(scenes = listOf(scene))
        form.open(null)
        awaitState(form) { !it.isLoading }
        assertEquals(8L, form.state.value.planId)
        form.onDateChange(today.minusDays(1))
        assertEquals(0L, form.state.value.planId)
        form.selectPlan(-1)
        form.onDateChange(today)
        assertEquals(-1L, form.state.value.planId)
    }

    @Test
    fun `新建表单默认支出与其它分类，日期为今天`() = runBlocking {
        val viewModel = opened(null)

        assertFalse(viewModel.state.value.isEditing)
        assertEquals(EntryType.EXPENSE, viewModel.state.value.type)
        // 「上次用过的分类」是持久化的，会被别的用例写过，所以这里只校验选中的是支出分类
        val state = viewModel.state.value
        val selectedName = state.categories.first { it.id == state.selectedCategoryId }.name
        assertTrue(selectedName in listOf("吃饭", "娱乐", "交通", "生活", "其它"))
        assertEquals(today, state.date)
        assertEquals("", state.amountInput)
    }

    @Test
    fun `从保存状态重新创建表单可继续编辑未提交草稿`() = runBlocking {
        val savedState = SavedStateHandle()
        val tagId = ledger.tags.add("差旅")
        val first = entryFormViewModel(savedState = savedState)
        first.open(null)
        awaitState(first) { !it.isLoading }
        first.onKey(KeypadKey.SEVEN)
        first.onNoteChange("尚未提交")
        first.onDateChange(today.minusDays(1))
        first.onTagToggle(tagId)
        first.onOneTimeExpenseChange(true)

        val recreated = entryFormViewModel(savedState = savedState)
        recreated.restore(null, today)
        val draft = awaitState(recreated) { !it.isLoading }
        assertEquals("7", draft.amountInput)
        assertEquals("尚未提交", draft.note)
        assertEquals(today.minusDays(1), draft.date)
        assertEquals(setOf(tagId), draft.selectedTagIds)
        assertTrue(draft.isOneTimeExpense)
        assertTrue(ledger.entries.getAll().isEmpty())

        recreated.close()
        val reopened = entryFormViewModel(savedState = savedState)
        reopened.restore(null, today)
        assertEquals("", awaitState(reopened) { !it.isLoading }.amountInput)
    }

    @Test
    fun `将来日期无法录入，既有将来账目可打开后纠正`() = runBlocking {
        val future = today.plusDays(1)
        val category = requireNotNull(catalog.defaultCategoryId(EntryType.EXPENSE))
        val id = ledger.entries.add(EntryType.EXPENSE, 100L, category, future)
        val form = opened(id)
        assertFalse(form.state.value.canSave)
        form.onToday()
        form.onDateChange(future)
        assertEquals(today, form.state.value.date)
        assertTrue(form.state.value.canSave)
    }

    @Test
    fun `保存后再次打开是干净的新表单，也不会再收到完成事件`() = runBlocking {
        val viewModel = opened(null)
        val finished = mutableListOf<Unit>()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.finished.collect { finished += it }
        }

        viewModel.onKey(KeypadKey.THREE)
        viewModel.onKey(KeypadKey.TWO)
        viewModel.onNoteChange("午饭")
        viewModel.onSave()
        awaitUntil { finished.size == 1 }

        // 第二次打开：不能继承上一次的金额、描述，也不该再冒出一次「完成」
        viewModel.open(null)
        val reopened = awaitState(viewModel) { !it.isLoading }
        delay(WAIT_STEP_MS * 2)

        assertEquals(1, finished.size)
        assertEquals("", reopened.amountInput)
        assertEquals("", reopened.note)
        collector.cancel()
    }

    @Test
    fun `保存进行中拒绝重复点击且失败后可以重试`() = runBlocking {
        val firstAttempt = CompletableDeferred<Unit>()
        var calls = 0
        val viewModel = entryFormViewModel(EntryFormSaver { draft ->
            calls++
            if (calls == 1) {
                firstAttempt.await()
                error("写入失败")
            }
            ledger.entryFormSaver.save(draft)
        })
        viewModel.open(null)
        awaitState(viewModel) { !it.isLoading }
        viewModel.onKey(KeypadKey.FIVE)
        viewModel.onOneTimeExpenseChange(true)
        viewModel.onSave()
        viewModel.onSave()
        assertTrue(viewModel.state.value.isSaving)
        firstAttempt.complete(Unit)
        val failure = awaitState(viewModel) { it.errorMessage != null }
        assertEquals("5", failure.amountInput)
        assertTrue(failure.isOneTimeExpense)
        assertTrue(failure.canSave)
        assertEquals(1, calls)

        val finished = CompletableDeferred<Unit>()
        val collector = launch { viewModel.finished.collect { finished.complete(Unit) } }
        viewModel.onSave()
        awaitUntil { finished.isCompleted }
        assertTrue(ledger.entries.getAll().single().isOneTimeExpense)
        assertEquals(2, calls)
        collector.cancel()
    }

    @Test
    fun `编辑回填一次性支出切为收入后清除标记`() = runBlocking {
        val category = requireNotNull(catalog.defaultCategoryId(EntryType.EXPENSE))
        val id = ledger.entries.add(EntryType.EXPENSE, 500L, category, today, isOneTimeExpense = true)
        val viewModel = opened(id)
        assertTrue(viewModel.state.value.isOneTimeExpense)
        viewModel.onTypeChange(EntryType.INCOME)
        assertFalse(awaitState(viewModel) { it.type == EntryType.INCOME }.isOneTimeExpense)
        viewModel.onTypeChange(EntryType.EXPENSE)
        assertFalse(awaitState(viewModel) { it.type == EntryType.EXPENSE }.isOneTimeExpense)
    }

    @Test
    fun `编辑已有账目时回填并去掉金额尾零`() = runBlocking {
        val id = ledger.entries.add(
            type = EntryType.EXPENSE,
            amountCents = 3_250L,
            categoryId = categoryIdOf("交通"),
            occurredOn = LocalDate.of(2026, 9, 3),
            note = "地铁",
        )

        val viewModel = opened(id)
        val state = awaitState(viewModel) { !it.isLoading }

        assertTrue(state.isEditing)
        assertEquals("32.5", state.amountInput)
        assertEquals("地铁", state.note)
        assertEquals(LocalDate.of(2026, 9, 3), state.date)
    }

    @Test
    fun `编辑已有账目时显示添加时间与最后更新时间`() = runBlocking {
        val id = ledger.entries.add(
            type = EntryType.EXPENSE,
            amountCents = 3_250L,
            categoryId = categoryIdOf("交通"),
            occurredOn = LocalDate.of(2026, 9, 3),
        )
        nowMillis = 2_000L
        ledger.entries.update(
            entryId = id,
            type = EntryType.EXPENSE,
            amountCents = 3_250L,
            categoryId = categoryIdOf("交通"),
            occurredOn = LocalDate.of(2026, 9, 3),
            note = "地铁",
        )

        val viewModel = opened(id)
        val state = awaitState(viewModel) { !it.isLoading }

        assertEquals(1_000L, state.createdAtMillis)
        assertEquals(2_000L, state.updatedAtMillis)
    }

    @Test
    fun `可以新建标签并为账目多选多个标签`() = runBlocking {
        val viewModel = opened(null)
        val finished = mutableListOf<Unit>()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.finished.collect { finished += it }
        }

        viewModel.onAddTag("出差")
        viewModel.onAddTag("聚餐")
        val withTags = awaitState(viewModel) {
            it.tags.map { tag -> tag.name }.containsAll(listOf("出差", "聚餐"))
        }
        val tripId = withTags.tags.first { it.name == "出差" }.id
        val mealId = withTags.tags.first { it.name == "聚餐" }.id
        if (tripId !in withTags.selectedTagIds) viewModel.onTagToggle(tripId)
        if (mealId !in withTags.selectedTagIds) viewModel.onTagToggle(mealId)

        viewModel.onKey(KeypadKey.ONE)
        viewModel.onKey(KeypadKey.ZERO)
        viewModel.onKey(KeypadKey.ZERO)
        viewModel.onSave()
        awaitUntil { finished.size == 1 }

        val saved = ledger.entries.getAll().single()
        assertEquals(setOf(tripId, mealId), ledger.tags.tagIdsForEntry(saved.id))
        collector.cancel()
    }

    @Test
    fun `编辑已有账目时回填多标签，归档标签仍明确标记`() = runBlocking {
        val tripId = ledger.tags.add("出差")
        val mealId = ledger.tags.add("聚餐")
        val id = ledger.entries.add(
            type = EntryType.EXPENSE,
            amountCents = 3_250L,
            categoryId = categoryIdOf("交通"),
            occurredOn = LocalDate.of(2026, 9, 3),
        )
        ledger.tags.replaceEntryTags(id, setOf(tripId, mealId))
        ledger.tags.archive(mealId)

        val viewModel = opened(id)
        val state = awaitState(viewModel) { !it.isLoading }

        assertEquals(setOf(tripId, mealId), state.selectedTagIds)
        assertEquals("聚餐（已删除）", state.tags.first { it.id == mealId }.displayName)
    }

    @Test
    fun `可以新增与删除分类`() = runBlocking {
        val viewModel = opened(null)

        viewModel.onAddCategory("咖啡")
        val added = awaitState(viewModel) { state -> state.categories.any { it.name == "咖啡" } }
        val addedId = added.categories.first { it.name == "咖啡" }.id
        assertEquals(addedId, added.selectedCategoryId)

        viewModel.onDeleteCategory(addedId)
        val deleted = awaitState(viewModel) { state -> state.categories.none { it.id == addedId } }

        assertTrue(deleted.categories.isNotEmpty())
    }

    @Test
    fun `编辑已归档分类的历史账目时仍显示原分类名`() = runBlocking {
        val foodId = categoryIdOf("吃饭")
        val id = ledger.entries.add(
            type = EntryType.EXPENSE,
            amountCents = 3_250L,
            categoryId = foodId,
            occurredOn = LocalDate.of(2026, 9, 3),
        )
        ledger.categories.archive(foodId)

        val viewModel = opened(id)
        val state = awaitState(viewModel) { !it.isLoading }

        val option = state.categories.first { it.id == foodId }
        assertTrue(option.isArchived)
        assertEquals("吃饭（已删除）", option.displayName)
        assertNotNull(state.selectedCategoryId)
    }

    @Test
    fun `保存后记住分类，下次新建默认选中它`() = runBlocking {
        val viewModel = opened(null)
        val finished = mutableListOf<Unit>()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.finished.collect { finished += it }
        }

        val entertainmentId = categoryIdOf("娱乐")
        viewModel.onCategorySelect(entertainmentId)
        viewModel.onKey(KeypadKey.SIX)
        viewModel.onKey(KeypadKey.EIGHT)
        viewModel.onSave()
        awaitUntil { finished.size == 1 }

        viewModel.open(null)
        val reopened = awaitState(viewModel) { !it.isLoading }

        assertEquals(entertainmentId, reopened.selectedCategoryId)
        collector.cancel()
    }

    @Test
    fun `看历史月份时新增，日期默认落在那个月`() = runBlocking {
        val viewModel = opened(null, defaultDate = LocalDate.of(2026, 8, 11))

        assertEquals(LocalDate.of(2026, 8, 11), viewModel.state.value.date)
        assertEquals(today, viewModel.state.value.today)
    }

    @Test
    fun `今天按钮把日期切回今天`() = runBlocking {
        val viewModel = opened(null, defaultDate = LocalDate.of(2026, 8, 11))

        viewModel.onToday()

        assertEquals(today, viewModel.state.value.date)
    }

    /** 打开表单并等分类加载完：除了「保存后再次打开」那条，其余用例都是这个开头。 */
    private suspend fun opened(
        targetEntryId: Long?,
        defaultDate: LocalDate = today,
    ): EntryFormViewModel {
        val viewModel = entryFormViewModel()
        viewModel.open(targetEntryId, defaultDate)
        awaitState(viewModel) { !it.isLoading }
        return viewModel
    }

    /** 分类名 → id：顺带走一次分类模块，保证默认分类已经写入。 */
    private suspend fun categoryIdOf(name: String): Long =
        catalog.optionsFor(EntryType.EXPENSE)
            .first { it.name == name }
            .id

    private suspend fun awaitState(
        viewModel: EntryFormViewModel,
        predicate: (EntryFormUiState) -> Boolean,
    ): EntryFormUiState {
        repeat(WAIT_ATTEMPTS) {
            val state = viewModel.state.value
            if (predicate(state)) return state
            delay(WAIT_STEP_MS)
        }
        fail("等待表单状态超时：${viewModel.state.value}")
        error("unreachable")
    }

    private suspend fun awaitUntil(predicate: () -> Boolean) {
        repeat(WAIT_ATTEMPTS) {
            if (predicate()) return
            delay(WAIT_STEP_MS)
        }
        fail("等待条件超时")
    }

    private companion object {
        const val WAIT_ATTEMPTS = 100
        const val WAIT_STEP_MS = 50L
    }
}
