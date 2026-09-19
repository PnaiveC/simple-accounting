package cn.prologuez.simpleaccounting.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** 列表里按日期分组后的一组账目。 */
data class EntryGroup(
    val date: LocalDate,
    val rows: List<EntryRow>,
)

private val DATE_LABEL_FORMAT = DateTimeFormatter.ofPattern("MM-dd")
private val FULL_DATE_LABEL_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd")

/**
 * 按日期分组。
 *
 * 入参已经按日期倒序排好，`groupBy` 的迭代顺序保持插入顺序，所以分组后依然是最新在上。
 */
fun groupEntriesByDate(rows: List<EntryRow>): List<EntryGroup> =
    rows.groupBy { it.date }.map { (date, dayRows) -> EntryGroup(date = date, rows = dayRows) }

/**
 * 分组标题：今天 / 昨天 / 09-17。
 *
 * 跨年时补上年份，否则「01-05」看不出是哪一年。
 */
fun formatDateHeaderLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "${date.format(DATE_LABEL_FORMAT)} 今天"
    today.minusDays(1) -> "${date.format(DATE_LABEL_FORMAT)} 昨天"
    else -> if (date.year == today.year) {
        date.format(DATE_LABEL_FORMAT)
    } else {
        date.format(FULL_DATE_LABEL_FORMAT)
    }
}
