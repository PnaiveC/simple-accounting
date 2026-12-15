package cn.prologuez.simpleaccounting.domain

import java.time.format.DateTimeFormatter

/**
 * CSV 备份内容（T8）：日期、类型、分类、描述、金额。
 *
 * 纯函数，不依赖 Android API，方便用 JVM 单测覆盖字段转义与金额符号。
 * 金额用 ASCII 负号，保证表格软件会按数字处理；类型列同时给出中文方向。
 */
object EntryCsv {

    const val HEADER: String = "日期,类型,分类,描述,金额,预算归属"
    const val UNKNOWN_CATEGORY_NAME: String = "未分类"

    private val DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun build(
        entries: List<EntryRecord>,
        categoryNames: Map<Long, String>,
        unknownCategoryName: String = UNKNOWN_CATEGORY_NAME,
        plans: List<Plan> = emptyList(),
    ): String {
        val lines = entries
            .sortedWith(compareBy<EntryRecord> { it.date }.thenBy { it.id })
            .map { entry ->
                listOf(
                    entry.date.format(DATE_FORMAT),
                    entry.returnKind?.label ?: entry.type.label(),
                    categoryNames[entry.categoryId] ?: unknownCategoryName,
                    entry.refundOf?.let { "原支出 #$it" } ?: entry.note,
                    entry.signedAmountText(),
                    if (entry.type == EntryType.INCOME) "" else if (entry.planId > 0)
                        "#${entry.planId} ${plans.label(entry.planId)}" else plans.label(entry.planId),
                ).joinToString(",") { it.csvField() }
            }

        return buildString {
            append(HEADER)
            lines.forEach {
                append('\n')
                append(it)
            }
        }
    }

    private fun EntryRecord.signedAmountText(): String = when (type) {
        EntryType.INCOME -> Money.formatCents(amountCents)
        EntryType.EXPENSE -> if (refundOf != null) Money.formatCents(amountCents) else "-${Money.formatCents(amountCents)}"
    }

    private fun EntryType.label(): String = when (this) {
        EntryType.EXPENSE -> "支出"
        EntryType.INCOME -> "收入"
    }

    /** 标准 CSV 转义：包含逗号、引号或换行时整体加引号，内部引号翻倍。 */
    private fun String.csvField(): String {
        val escaped = replace("\"", "\"\"")
        return if (escaped.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"$escaped\""
        } else {
            escaped
        }
    }
}
