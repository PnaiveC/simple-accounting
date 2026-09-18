package cn.prologuez.simpleaccounting.ui

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.DataStoreLastUsedCategoryStore
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.domain.EntryType
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 表单 ViewModel 的行为：打开时重置、编辑时回填、保存后记住分类。
 *
 * 这里专门覆盖过一个真实 bug：ViewModel 跟着 Activity 存活，保存后再点「＋」
 * 会复用上一次的「已完成」状态，表单一闪而过。
 */
@RunWith(AndroidJUnit4::class)
class EntryFormViewModelTest {

    private lateinit var database: SimpleAccountingDatabase
    private lateinit var entryRepository: EntryRepository
    private lateinit var categoryRepository: CategoryRepository
    private lateinit var viewModel: EntryFormViewModel

    private val today = LocalDate.of(2026, 9, 11)
    private var nowMillis = 1_000L

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        entryRepository = EntryRepository(database.entryDao(), now = { nowMillis })
        categoryRepository = CategoryRepository(database.categoryDao())
        categoryRepository.ensureSeeded()
        viewModel = EntryFormViewModel(
            entryRepository = entryRepository,
            categoryRepository = categoryRepository,
            lastUsedCategoryStore = DataStoreLastUsedCategoryStore(
                ApplicationProvider.getApplicationContext(),
            ),
            today = { today },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `新建表单默认支出与其它分类，日期为今天`() = runBlocking {
        viewModel.open(null)
        val state = awaitState { !it.isLoading }

        assertFalse(state.isEditing)
        assertEquals(EntryType.EXPENSE, state.type)
        // 「上次用过的分类」是持久化的，会被别的用例写过，所以这里只校验选中的是支出分类
        val selectedName = state.categories.first { it.id == state.selectedCategoryId }.name
        assertTrue(selectedName in listOf("吃饭", "娱乐", "交通", "生活", "其它"))
        assertEquals(today, state.date)
        assertEquals("", state.amountInput)
    }

    @Test
    fun `保存后再次打开是干净的新表单`() = runBlocking {
        viewModel.open(null)
        awaitState { !it.isLoading }
        viewModel.onKey(KeypadKey.THREE)
        viewModel.onKey(KeypadKey.TWO)
        viewModel.onNoteChange("午饭")
        viewModel.onSave()
        awaitState { it.isFinished }

        // 第二次打开：不能继承上一次的金额、描述与「已完成」标记
        viewModel.open(null)
        val reopened = awaitState { !it.isLoading }

        assertFalse(reopened.isFinished)
        assertEquals("", reopened.amountInput)
        assertEquals("", reopened.note)
    }

    @Test
    fun `编辑已有账目时回填并去掉金额尾零`() = runBlocking {
        val id = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 3_250L,
            categoryId = categoryIdOf("交通"),
            occurredOn = LocalDate.of(2026, 9, 3),
            note = "地铁",
        )

        viewModel.open(id)
        val state = awaitState { !it.isLoading }

        assertTrue(state.isEditing)
        assertEquals("32.5", state.amountInput)
        assertEquals("地铁", state.note)
        assertEquals(LocalDate.of(2026, 9, 3), state.date)
    }

    @Test
    fun `编辑已有账目时显示添加时间与最后更新时间`() = runBlocking {
        val id = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 3_250L,
            categoryId = categoryIdOf("交通"),
            occurredOn = LocalDate.of(2026, 9, 3),
        )
        nowMillis = 2_000L
        entryRepository.update(
            entryId = id,
            type = EntryType.EXPENSE,
            amountCents = 3_250L,
            categoryId = categoryIdOf("交通"),
            occurredOn = LocalDate.of(2026, 9, 3),
            note = "地铁",
        )

        viewModel.open(id)
        val state = awaitState { !it.isLoading }

        assertEquals(1_000L, state.createdAtMillis)
        assertEquals(2_000L, state.updatedAtMillis)
    }

    @Test
    fun `可以新增与删除分类`() = runBlocking {
        viewModel.open(null)
        awaitState { !it.isLoading }

        viewModel.onAddCategory("咖啡")
        val added = awaitState { state -> state.categories.any { it.name == "咖啡" } }
        val addedId = added.categories.first { it.name == "咖啡" }.id
        assertEquals(addedId, added.selectedCategoryId)

        viewModel.onDeleteCategory(addedId)
        val deleted = awaitState { state -> state.categories.none { it.id == addedId } }

        assertTrue(deleted.categories.isNotEmpty())
    }

    @Test
    fun `编辑已归档分类的历史账目时仍显示原分类名`() = runBlocking {
        val foodId = categoryIdOf("吃饭")
        val id = entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 3_250L,
            categoryId = foodId,
            occurredOn = LocalDate.of(2026, 9, 3),
        )
        categoryRepository.archive(foodId)

        viewModel.open(id)
        val state = awaitState { !it.isLoading }

        val option = state.categories.first { it.id == foodId }
        assertTrue(option.isArchived)
        assertEquals("吃饭（已删除）", option.displayName)
        assertNotNull(state.selectedCategoryId)
    }

    @Test
    fun `保存后记住分类，下次新建默认选中它`() = runBlocking {
        viewModel.open(null)
        awaitState { !it.isLoading }
        val entertainmentId = categoryIdOf("娱乐")
        viewModel.onCategorySelect(entertainmentId)
        viewModel.onKey(KeypadKey.SIX)
        viewModel.onKey(KeypadKey.EIGHT)
        viewModel.onSave()
        awaitState { it.isFinished }

        viewModel.open(null)
        val reopened = awaitState { !it.isLoading }

        assertEquals(entertainmentId, reopened.selectedCategoryId)
    }

    @Test
    fun `看历史月份时新增，日期默认落在那个月`() = runBlocking {
        viewModel.open(null, defaultDate = LocalDate.of(2026, 8, 11))
        val state = awaitState { !it.isLoading }

        assertEquals(LocalDate.of(2026, 8, 11), state.date)
        assertEquals(today, state.today)
    }

    @Test
    fun `今天按钮把日期切回今天`() = runBlocking {
        viewModel.open(null, defaultDate = LocalDate.of(2026, 8, 11))
        awaitState { !it.isLoading }

        viewModel.onToday()

        assertEquals(today, viewModel.state.value.date)
    }

    private suspend fun categoryIdOf(name: String): Long =
        categoryRepository.categoriesOf(EntryType.EXPENSE)
            .first { it.name == name }
            .id

    private suspend fun awaitState(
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

    private companion object {
        const val WAIT_ATTEMPTS = 100
        const val WAIT_STEP_MS = 50L
    }
}
