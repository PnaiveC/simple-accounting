package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.CategoryOption
import cn.prologuez.simpleaccounting.domain.EntryType
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryFormUiStateTest {
    @Test fun keyboardReservesSpaceForFields() {
        org.junit.Assert.assertTrue(showKeypadInitially(640, 1f))
        org.junit.Assert.assertFalse(showKeypadInitially(480, 1f))
        org.junit.Assert.assertFalse(showKeypadInitially(640, 1.3f))
    }


    private val ready = EntryFormUiState(
        isLoading = false,
        categories = listOf(CategoryOption(1L, "吃饭"), CategoryOption(5L, "其它")),
        selectedCategoryId = 5L,
    )

    @Test
    fun `没输入金额时显示 0_00 且不能保存`() {
        assertEquals("0.00", ready.amountText)
        assertNull(ready.amountError)
        assertFalse(ready.canSave)
    }

    @Test
    fun `输入合法金额后可以保存`() {
        val state = ready.copy(amountInput = "32.5")

        assertEquals(3250L, state.amountCents)
        assertEquals("32.5", state.amountText)
        assertNull(state.amountError)
        assertTrue(state.canSave)
    }

    @Test
    fun `还没输完小数时不报错，输成非法值才提示`() {
        assertNull(ready.copy(amountInput = "12.").amountError)

        val invalid = ready.copy(amountInput = "0")
        assertEquals("金额要大于 0，且最多两位小数", invalid.amountError)
        assertFalse(invalid.canSave)
    }

    @Test
    fun `没有选中分类时不能保存`() {
        val state = ready.copy(amountInput = "10", selectedCategoryId = null)

        assertFalse(state.canSave)
    }

    @Test
    fun `读取数据期间不能保存`() {
        val state = ready.copy(amountInput = "10", isLoading = true)

        assertFalse(state.canSave)
    }

    @Test
    fun `收支类型切换不影响金额合法性`() {
        val state = ready.copy(amountInput = "10", type = EntryType.INCOME)

        assertTrue(state.canSave)
    }

    @Test
    fun `记录时间按本地时区显示到分钟`() {
        assertEquals(
            "2026-09-18 14:32",
            formatEntryTime(
                millis = 1_789_713_120_000L,
                zoneId = ZoneId.of("Asia/Shanghai"),
            ),
        )
    }

    @Test
    fun `已删除分类在编辑时带明确标记`() {
        val option = CategoryOption(id = 7L, name = "旧分类", isArchived = true)

        assertEquals("旧分类（已删除）", option.displayName)
    }
}
