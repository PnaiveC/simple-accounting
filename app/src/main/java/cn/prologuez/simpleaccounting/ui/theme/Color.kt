package cn.prologuez.simpleaccounting.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 语义色：界面不直接使用具体颜色值，统一从这里取，便于以后换主题。
 *
 * 收支配色沿用用户偏好（收入红、支出绿），但**颜色只作辅助**：
 * 界面上必须同时给出 +/- 符号与文字，避免色觉障碍用户无法区分。
 */
@Immutable
data class AppColors(
    val income: Color,
    val expense: Color,
    /** 预算不足 30% 时的警示色 */
    val budgetWarning: Color,
    /** 预算不足 10% 时的告警色 */
    val budgetDanger: Color,
    /** 列表左滑露出的「编辑」按钮底色 */
    val editAction: Color,
    /** 列表左滑露出的「删除」按钮底色 */
    val deleteAction: Color,
    /** 次要文字（空态提示等） */
    val secondaryText: Color,
)

val LightAppColors = AppColors(
    income = Color(0xFFC62828),
    expense = Color(0xFF2E7D32),
    budgetWarning = Color(0xFFB26A00),
    budgetDanger = Color(0xFFB3261E),
    editAction = Color(0xFFF9A825),
    deleteAction = Color(0xFFC62828),
    secondaryText = Color(0xFF5F6368),
)

val DarkAppColors = AppColors(
    income = Color(0xFFEF9A9A),
    expense = Color(0xFFA5D6A7),
    budgetWarning = Color(0xFFFFB74D),
    budgetDanger = Color(0xFFF2B8B5),
    editAction = Color(0xFFB28704),
    deleteAction = Color(0xFFC62828),
    secondaryText = Color(0xFFB0B4BA),
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
