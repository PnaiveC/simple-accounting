package cn.prologuez.simpleaccounting.data.repository

import androidx.room.withTransaction
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.ReturnKind
import java.time.LocalDate

data class ReturnHistory(val original: EntryEntity, val items: List<EntryEntity>) {
    val remaining = original.amountCents - items.sumOf { it.amountCents }

    init {
        require(original.type == EntryType.EXPENSE.code && original.refundOf == null)
        require(remaining >= 0) { "累计回款不能超过原支出" }
        require(items.all {
            it.refundOf == original.id && it.type == original.type && it.categoryId == original.categoryId &&
                it.planId == original.planId && it.isOneTimeExpense == original.isOneTimeExpense && it.occurredOn >= original.occurredOn &&
                it.amountCents > 0 && ReturnKind.entries.any { kind -> kind.code == it.returnKind }
        })
    }
}

class Returns(private val db: SimpleAccountingDatabase) {
    private val dao = db.entryDao()

    suspend fun history(id: Long) = db.withTransaction {
        ReturnHistory(requireNotNull(dao.getById(id)), dao.returnsFor(id))
    }

    suspend fun add(original: EntryEntity, cents: Long, day: LocalDate, kind: ReturnKind) = db.withTransaction {
        val current = history(original.id)
        require(current.original == original) { "原单已变化，请重新打开" }
        require(cents in 1..current.remaining) { "金额超过剩余可收金额" }
        require(day.toEpochDay() >= original.occurredOn && day <= LocalDate.now()) { "请选择原单至今天的到账日期" }
        val now = System.currentTimeMillis()
        dao.insert(original.copy(id = 0, refundOf = original.id, amountCents = cents,
            occurredOn = day.toEpochDay(), note = "", returnKind = kind.code, createdAt = now, updatedAt = now))
    }
}
