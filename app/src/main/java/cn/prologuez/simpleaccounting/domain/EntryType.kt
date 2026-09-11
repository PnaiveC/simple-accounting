package cn.prologuez.simpleaccounting.domain

/**
 * 收支类型。数据库存 [code] 而不是枚举序号，避免以后调整顺序把历史数据解错。
 */
enum class EntryType(val code: Int) {
    EXPENSE(0),
    INCOME(1),
    ;

    companion object {
        fun fromCode(code: Int): EntryType =
            entries.firstOrNull { it.code == code }
                ?: throw IllegalArgumentException("未知的收支类型：$code")
    }
}
