package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.data.repository.CategoryCatalog
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.testing.InMemoryLastUsedCategoryStore
import cn.prologuez.simpleaccounting.testing.InMemoryLedger
import cn.prologuez.simpleaccounting.testing.InMemoryThemeModeStore
import cn.prologuez.simpleaccounting.testing.MainDispatcherRule
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * 设置面板的 ViewModel：CSV 导出的内容口径。跑在 JVM 上（内存账本 adapter）。
 */
class SettingsViewModelTest {
    @Test fun themeChoicesMatchStoredModes() {
        org.junit.Assert.assertEquals(listOf("跟随系统", "浅色", "深色"),
            cn.prologuez.simpleaccounting.domain.ThemeMode.entries.map { it.displayLabel })
    }


    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val ledger = InMemoryLedger()
    private val catalog = CategoryCatalog(ledger.categories, InMemoryLastUsedCategoryStore())

    @Test
    fun `导出内容含日期类型分类描述金额`() = runBlocking {
        val expenseCategoryId = requireNotNull(catalog.defaultCategoryId(EntryType.EXPENSE))
        ledger.entries.add(
            type = EntryType.EXPENSE,
            amountCents = 3_200L,
            categoryId = expenseCategoryId,
            occurredOn = LocalDate.of(2026, 9, 12),
            note = "午饭",
        )

        val viewModel = SettingsViewModel(
            themeModeStore = InMemoryThemeModeStore(),
            entryRepository = ledger.entries,
            categoryCatalog = catalog,
        )

        val csv = viewModel.buildCsv()

        assertTrue(csv.startsWith("日期,类型,分类,描述,金额"))
        assertTrue(csv.contains("2026-09-12,支出,其它,午饭,-32.00"))
    }
}
