package cn.prologuez.simpleaccounting.domain

import java.time.YearMonth

/**
 * 月份的起止 epochDay，供按月查询使用。
 *
 * 账目日期以 `LocalDate.toEpochDay()` 存储（纯本地日期、不含时区），
 * 因此这里用同样的口径换算区间，深夜记账不会被算到前一天或上一个月。
 */
fun YearMonth.firstEpochDay(): Long = atDay(1).toEpochDay()

fun YearMonth.lastEpochDay(): Long = atEndOfMonth().toEpochDay()
