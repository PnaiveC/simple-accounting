package cn.prologuez.simpleaccounting.data

import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.MoneyFlow
import cn.prologuez.simpleaccounting.domain.MonthTotals
import cn.prologuez.simpleaccounting.domain.calculateMonthTotals

fun EntryEntity.toEntryType(): EntryType = EntryType.fromCode(type)

fun List<EntryEntity>.toMonthTotals(): MonthTotals =
    calculateMonthTotals(map { MoneyFlow(type = it.toEntryType(), amountCents = it.amountCents) })
