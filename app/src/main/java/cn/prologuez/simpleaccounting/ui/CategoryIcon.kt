package cn.prologuez.simpleaccounting.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import cn.prologuez.simpleaccounting.ui.theme.LocalAppColors
import cn.prologuez.simpleaccounting.ui.theme.scaled

/** 分类小图标：吃饭 / 交通 / 娱乐 / 生活 / 其它，认不出的一律走「其它」。 */
private enum class CategoryGlyph {
    MEAL,
    TRANSPORT,
    FUN,
    LIFE,
    OTHER,
}

/**
 * 分类图标：浅色圆形 + 细线图形。
 *
 * 图形是代码画的细线（不引额外图标库），统一用次要文字色，金额才是视觉焦点。
 */
@Composable
fun CategoryIcon(
    categoryName: String,
    modifier: Modifier = Modifier,
) {
    val glyph = remember(categoryName) { glyphFor(categoryName) }
    val tint = LocalAppColors.current.secondaryText

    Box(
        modifier = modifier
            .size(ICON_BOX.scaled())
            .clip(RoundedCornerShape(50))
            .background(when (glyph) {
                CategoryGlyph.MEAL -> Color(0xFF8DC851)
                CategoryGlyph.TRANSPORT -> Color(0xFF74A9E9)
                CategoryGlyph.FUN -> Color(0xFFBB8CE4)
                CategoryGlyph.LIFE -> Color(0xFFEDAC6C)
                CategoryGlyph.OTHER -> MaterialTheme.colorScheme.secondary
            }.copy(alpha = 0.19f)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(GLYPH_SIZE.scaled())) {
            drawGlyph(glyph = glyph, color = tint)
        }
    }
}

private fun glyphFor(categoryName: String): CategoryGlyph = when {
    categoryName.contains("吃") || categoryName.contains("饭") || categoryName.contains("餐") ->
        CategoryGlyph.MEAL
    categoryName.contains("交") || categoryName.contains("通") || categoryName.contains("车") ->
        CategoryGlyph.TRANSPORT
    categoryName.contains("娱") || categoryName.contains("乐") || categoryName.contains("玩") ->
        CategoryGlyph.FUN
    categoryName.contains("生") || categoryName.contains("活") || categoryName.contains("家") ->
        CategoryGlyph.LIFE
    else -> CategoryGlyph.OTHER
}

/** 画布是正方形，坐标全部按边长比例算，放大字体时不会走形。 */
private fun DrawScope.drawGlyph(glyph: CategoryGlyph, color: Color) {
    val side = size.minDimension
    val stroke = Stroke(width = side * 0.09f)
    val center = Offset(side / 2f, side / 2f)

    when (glyph) {
        // 碗 + 筷子：下半圆碗身，上面两根斜筷
        CategoryGlyph.MEAL -> {
            val bowlSize = side * 0.62f
            drawArc(
                color = color,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset((side - bowlSize) / 2f, side * 0.30f),
                size = Size(bowlSize, bowlSize),
                style = stroke,
            )
            drawLine(
                color = color,
                start = Offset(side * 0.22f, side * 0.24f),
                end = Offset(side * 0.62f, side * 0.06f),
                strokeWidth = stroke.width,
            )
            drawLine(
                color = color,
                start = Offset(side * 0.34f, side * 0.28f),
                end = Offset(side * 0.74f, side * 0.10f),
                strokeWidth = stroke.width,
            )
        }
        // 公交车：圆角车身 + 两个轮子
        CategoryGlyph.TRANSPORT -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(side * 0.16f, side * 0.16f),
                size = Size(side * 0.68f, side * 0.50f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * 0.16f),
                style = stroke,
            )
            drawLine(
                color = color,
                start = Offset(side * 0.16f, side * 0.46f),
                end = Offset(side * 0.84f, side * 0.46f),
                strokeWidth = stroke.width,
            )
            drawCircle(color = color, radius = side * 0.07f, center = Offset(side * 0.33f, side * 0.74f))
            drawCircle(color = color, radius = side * 0.07f, center = Offset(side * 0.67f, side * 0.74f))
        }
        // 音符：娱乐
        CategoryGlyph.FUN -> {
            drawCircle(color = color, radius = side * 0.13f, center = Offset(side * 0.34f, side * 0.72f))
            drawLine(
                color = color,
                start = Offset(side * 0.47f, side * 0.72f),
                end = Offset(side * 0.47f, side * 0.20f),
                strokeWidth = stroke.width,
            )
            val flag = Path().apply {
                moveTo(side * 0.47f, side * 0.20f)
                quadraticTo(side * 0.82f, side * 0.26f, side * 0.72f, side * 0.48f)
            }
            drawPath(path = flag, color = color, style = stroke)
        }
        // 房子：生活
        CategoryGlyph.LIFE -> {
            val roof = Path().apply {
                moveTo(side * 0.14f, side * 0.48f)
                lineTo(side * 0.50f, side * 0.18f)
                lineTo(side * 0.86f, side * 0.48f)
            }
            drawPath(path = roof, color = color, style = stroke)
            drawRoundRect(
                color = color,
                topLeft = Offset(side * 0.26f, side * 0.48f),
                size = Size(side * 0.48f, side * 0.34f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * 0.08f),
                style = stroke,
            )
        }
        // 其它：一个圆点
        CategoryGlyph.OTHER -> {
            drawCircle(color = color, radius = side * 0.30f, center = center, style = stroke)
            drawCircle(color = color, radius = side * 0.10f, center = center)
        }
    }
}

private val ICON_BOX = 30.dp
private val GLYPH_SIZE = 16.dp
