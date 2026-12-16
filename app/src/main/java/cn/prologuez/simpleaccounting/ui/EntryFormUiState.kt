package cn.prologuez.simpleaccounting.ui

import cn.prologuez.simpleaccounting.domain.CategoryOption
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import cn.prologuez.simpleaccounting.domain.TagOption
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 自绘数字键盘的按键。
 *
 * 用自绘键盘而不是系统输入法：进入「记一笔」金额输入永远可用，
 * 不受输入法弹收、遮挡、不同机型键盘高度差异影响。
 */
enum class KeypadKey(val label: String, val digit: Int? = null) {
    ONE("1", 1),
    TWO("2", 2),
    THREE("3", 3),
    FOUR("4", 4),
    FIVE("5", 5),
    SIX("6", 6),
    SEVEN("7", 7),
    EIGHT("8", 8),
    NINE("9", 9),
    DOT("."),
    ZERO("0", 0),
    BACKSPACE("⌫"),
}

/**
 * 金额输入规则（纯函数，便于单测）。
 *
 * 约束：整数最多 9 位、小数最多 2 位、不允许前导 0、小数点只能有一个。
 */
object AmountInput {

    const val MAX_INTEGER_DIGITS = 9
    const val MAX_FRACTION_DIGITS = 2

    fun applyKey(current: String, key: KeypadKey): String = when (key) {
        KeypadKey.BACKSPACE -> current.dropLast(1)
        KeypadKey.DOT -> applyDot(current)
        else -> applyDigit(current, requireNotNull(key.digit) { "非数字按键：$key" })
    }

    private fun applyDot(current: String): String = when {
        current.contains('.') -> current
        current.isEmpty() -> "0."
        else -> "$current."
    }

    private fun applyDigit(current: String, digit: Int): String {
        val dotIndex = current.indexOf('.')
        if (dotIndex >= 0) {
            val fraction = current.substring(dotIndex + 1)
            return if (fraction.length >= MAX_FRACTION_DIGITS) current else current + digit
        }
        if (current.length >= MAX_INTEGER_DIGITS) return current
        return when (current) {
            "" -> digit.toString()
            "0" -> if (digit == 0) "0" else digit.toString()
            else -> current + digit
        }
    }
}

/**
 * 「记一笔 / 编辑」表单状态。
 */
data class EntryFormUiState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = true,
    val type: EntryType = EntryType.EXPENSE,
    val amountInput: String = "",
    val note: String = "",
    val date: LocalDate = LocalDate.now(),
    /** 打开表单那天的日期，用于「切回今天」按钮与判断当前日期是否不是今天 */
    val today: LocalDate = LocalDate.now(),
    val categories: List<CategoryOption> = emptyList(),
    val selectedCategoryId: Long? = null,
    val tags: List<TagOption> = emptyList(),
    val selectedTagIds: Set<Long> = emptySet(),
    /** 编辑时展示的录入时间与最后修改时间（epoch millis）。 */
    val createdAtMillis: Long? = null,
    val updatedAtMillis: Long? = null,
    /** 分类管理里的错误提示，例如名称重复或不能删掉最后一个分类。 */
    val categoryError: String? = null,
    val tagError: String? = null,
    val errorMessage: String? = null,
    val isOneTimeExpense: Boolean = false,
    val planId: Long = 0,
    val editingId: Long? = null,
    val isSaving: Boolean = false,
) {
    /** 输入换算成的分数；空或非法时为 null。 */
    val amountCents: Long? get() = Money.parseYuanToCents(amountInput)

    /** 金额显示文本：没输入时显示 0.00，避免一片空白。 */
    val amountText: String get() = amountInput.ifEmpty { "0.00" }

    /**
     * 金额提示：输入到一半（如 `12.`）不报错，确定非法时才提示。
     */
    val amountError: String? get() = when {
        amountInput.isEmpty() -> null
        amountInput.endsWith(".") -> null
        amountCents != null -> null
        else -> "金额要大于 0，且最多两位小数"
    }

    val canSave: Boolean
        get() = !isLoading && !isSaving && date <= today &&
            amountCents != null && selectedCategoryId != null
}

private val ENTRY_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** 表单里的记录时间显示。传入 zone 便于用固定时区做纯函数测试。 */
fun formatEntryTime(
    millis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String = Instant.ofEpochMilli(millis).atZone(zoneId).format(ENTRY_TIME_FORMAT)

/** 窄高或大字时优先留出表单空间，可手动展开键盘。 */
internal fun showKeypadInitially(heightDp: Int, fontScale: Float) = heightDp >= 540 * fontScale.coerceAtLeast(1f)
