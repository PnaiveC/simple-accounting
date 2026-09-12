package cn.prologuez.simpleaccounting.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class SpacingTest {

    @Test
    fun `小号字体不压缩间距`() {
        assertEquals(1f, spacingScaleForFontScale(0.85f), 0.001f)
        assertEquals(1f, spacingScaleForFontScale(1f), 0.001f)
    }

    @Test
    fun `字体放大时间距跟着放大`() {
        assertEquals(1.15f, spacingScaleForFontScale(1.15f), 0.001f)
        assertEquals(1.3f, spacingScaleForFontScale(1.3f), 0.001f)
    }

    @Test
    fun `间距放大有上限，避免超大字体把界面撑爆`() {
        assertEquals(MAX_SPACING_SCALE, spacingScaleForFontScale(2f), 0.001f)
        assertEquals(MAX_SPACING_SCALE, spacingScaleForFontScale(3f), 0.001f)
    }
}
