package cn.prologuez.simpleaccounting.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp

/**
 * 间距随系统字体缩放。
 *
 * 文字用的是 sp，会随系统字体放大；而间距、控件高度写的是 dp，默认**不跟着变**。
 * 结果是字体一大，行与行、区块与区块之间就显得拥挤。这里把间距按同一个比例放大。
 *
 * 只放大不缩小（小号字体本来就比大号宽松），并封顶 [MAX_SPACING_SCALE]，
 * 避免超大字体把界面撑到需要滚动很远。
 */
fun spacingScaleForFontScale(fontScale: Float): Float =
    fontScale.coerceIn(1f, MAX_SPACING_SCALE)

const val MAX_SPACING_SCALE = 1.35f

@Immutable
data class AppSpacing(val scale: Float)

val LocalAppSpacing = staticCompositionLocalOf { AppSpacing(scale = 1f) }

/** 把 dp 间距按当前字体缩放放大。 */
@Composable
fun Dp.scaled(): Dp = this * LocalAppSpacing.current.scale
