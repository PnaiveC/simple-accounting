package cn.prologuez.simpleaccounting.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 语义色：界面不直接使用具体颜色值，统一从这里取，便于以后换主题。
 *
 * 收支配色沿用用户偏好（收入红、支出绿），但**颜色只作辅助**：
 * 界面上必须同时给出 +/- 符号与文字，避免色觉障碍用户无法区分。
 * 两种颜色都压低了饱和度，长时间看不刺眼。
 */
@Immutable
data class AppColors(
    val income: Color,
    val expense: Color,
    /** 预算剩余 ≤25% 时的提示文字色（橙） */
    val budgetLowText: Color,
    /** 预算剩余 ≤25% 时的进度条颜色（黄） */
    val budgetLowBar: Color,
    /** 预算超支时的文字与进度条颜色（深橙） */
    val budgetOverspent: Color,
    /** 列表左滑露出的「删除」按钮底色 */
    val deleteAction: Color,
    /** 次要文字（空态提示等） */
    val secondaryText: Color,
)

val LightAppColors = AppColors(
    income = Color(0xFFB2564E),
    expense = Color(0xFF57685C),
    budgetLowText = Color(0xFFE65100),
    budgetLowBar = Color(0xFFF9A825),
    budgetOverspent = Color(0xFFBF360C),
    deleteAction = Color(0xFFC62828),
    secondaryText = Color(0xFF5F6368),
)

val DarkAppColors = AppColors(
    income = Color(0xFFE0A8A1),
    expense = Color(0xFFA9BFB0),
    budgetLowText = Color(0xFFFFB74D),
    budgetLowBar = Color(0xFFFFD54F),
    budgetOverspent = Color(0xFFFF8A65),
    deleteAction = Color(0xFFC62828),
    secondaryText = Color(0xFFB0B4BA),
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
