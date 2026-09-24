package cn.prologuez.simpleaccounting.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 分类规则：可选项、已删附件、默认选中。纯函数，跑在 JVM 上（S4）。
 */
class CategoryRulesTest {

    private val expense = EntryType.EXPENSE
    private val income = EntryType.INCOME

    @Test
    fun `只列当前收支类型里未归档的分类`() {
        val categories = listOf(
            category(id = 1L, name = "吃饭"),
            category(id = 2L, name = "工资", type = income),
            category(id = 3L, name = "旧分类", archived = true),
        )

        val options = categoryOptions(categories, expense)

        assertEquals(listOf("吃饭"), options.map { it.name })
    }

    @Test
    fun `可选项按 sortOrder 再按 id 排`() {
        val categories = listOf(
            category(id = 3L, name = "其它", sortOrder = 2),
            category(id = 2L, name = "交通", sortOrder = 1),
            category(id = 1L, name = "吃饭", sortOrder = 0),
        )

        val options = categoryOptions(categories, expense)

        assertEquals(listOf("吃饭", "交通", "其它"), options.map { it.name })
    }

    @Test
    fun `当前选中项已归档时作为只读附件追加在末尾`() {
        val categories = listOf(
            category(id = 1L, name = "吃饭"),
            category(id = 9L, name = "旧分类", archived = true),
        )

        val options = categoryOptions(categories, expense, selectedCategoryId = 9L)

        assertEquals(listOf(1L, 9L), options.map { it.id })
        val attached = options.last()
        assertTrue(attached.isArchived)
        assertEquals("旧分类（已删除）", attached.displayName)
    }

    @Test
    fun `选中的分类仍可用时不做任何追加`() {
        val categories = listOf(category(id = 1L, name = "吃饭"))

        val options = categoryOptions(categories, expense, selectedCategoryId = 1L)

        assertEquals(listOf(1L), options.map { it.id })
    }

    @Test
    fun `归档后分类不再出现在可选项里`() {
        val before = listOf(category(id = 1L, name = "吃饭"), category(id = 2L, name = "咖啡"))
        val after = listOf(category(id = 1L, name = "吃饭"), category(id = 2L, name = "咖啡", archived = true))

        assertEquals(listOf("吃饭", "咖啡"), categoryOptions(before, expense).map { it.name })
        assertEquals(listOf("吃饭"), categoryOptions(after, expense).map { it.name })
    }

    @Test
    fun `默认选中优先上次用过的分类`() {
        val categories = listOf(
            category(id = 1L, name = "吃饭"),
            category(id = 3L, name = "其它", sortOrder = 1),
        )

        assertEquals(1L, defaultCategoryId(categories, expense, lastUsedCategoryId = 1L))
    }

    @Test
    fun `上次没用过就用兜底的其它`() {
        val categories = listOf(
            category(id = 1L, name = "吃饭"),
            category(id = 3L, name = "其它", sortOrder = 1),
        )

        assertEquals(3L, defaultCategoryId(categories, expense))
        // 上次用过的那个已被归档（或压根不在）：同样退回「其它」
        assertEquals(3L, defaultCategoryId(categories, expense, lastUsedCategoryId = 9L))
    }

    @Test
    fun `没有其它这个兜底分类时用该类型的第一个`() {
        val categories = listOf(
            category(id = 2L, name = "交通", sortOrder = 1),
            category(id = 1L, name = "吃饭", sortOrder = 0),
        )

        assertEquals(1L, defaultCategoryId(categories, expense))
    }

    @Test
    fun `该类型一个分类都没有时返回 null`() {
        val categories = listOf(category(id = 1L, name = "工资", type = income))

        assertNull(defaultCategoryId(categories, expense))
        assertEquals(emptyList<CategoryOption>(), categoryOptions(categories, expense))
    }

    private fun category(
        id: Long,
        name: String,
        type: EntryType = expense,
        archived: Boolean = false,
        sortOrder: Int = 0,
    ) = Category(id = id, name = name, type = type, isArchived = archived, sortOrder = sortOrder)
}
