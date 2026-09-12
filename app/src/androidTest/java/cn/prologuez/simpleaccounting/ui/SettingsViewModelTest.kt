package cn.prologuez.simpleaccounting.ui

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.ThemeModeStore
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.ThemeMode
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsViewModelTest {

    private lateinit var database: SimpleAccountingDatabase
    private lateinit var entryRepository: EntryRepository
    private lateinit var categoryRepository: CategoryRepository
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SimpleAccountingDatabase::class.java,
        ).build()
        entryRepository = EntryRepository(database.entryDao())
        categoryRepository = CategoryRepository(database.categoryDao())
        viewModel = SettingsViewModel(
            themeModeStore = FakeThemeModeStore(),
            entryRepository = entryRepository,
            categoryRepository = categoryRepository,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `导出内容含日期类型分类描述金额`() = runBlocking {
        categoryRepository.ensureSeeded()
        val expenseCategory = requireNotNull(
            categoryRepository.defaultCategoryOf(EntryType.EXPENSE),
        )
        entryRepository.add(
            type = EntryType.EXPENSE,
            amountCents = 3_200L,
            categoryId = expenseCategory.id,
            occurredOn = LocalDate.of(2026, 9, 12),
            note = "午饭",
        )

        val csv = viewModel.buildCsv()

        assertTrue(csv.startsWith("日期,类型,分类,描述,金额"))
        assertTrue(csv.contains("2026-09-12,支出,其它,午饭,-32.00"))
    }

    private class FakeThemeModeStore : ThemeModeStore {
        private val mode = MutableStateFlow(ThemeMode.SYSTEM)
        override val themeMode: StateFlow<ThemeMode> = mode
        override suspend fun setThemeMode(mode: ThemeMode) {
            this.mode.value = mode
        }
    }
}
