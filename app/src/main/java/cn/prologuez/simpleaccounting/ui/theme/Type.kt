package cn.prologuez.simpleaccounting.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle

val AppTypography = Typography()

/**
 * 金额文字用等宽数字（tabular figures），个位、十位跨行严格对齐。
 *
 * 只改数字宽度，不动字号与字重，所以列表里上下两条金额能对齐成一条竖线。
 */
fun TextStyle.tabularFigures(): TextStyle = copy(fontFeatureSettings = "tnum")
