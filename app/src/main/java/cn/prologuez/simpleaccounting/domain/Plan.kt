package cn.prologuez.simpleaccounting.domain

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

// Entry planId: 0 = monthly living expenses, -1 = explicitly excluded.
@Entity(tableName = "plans")
data class Plan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val cents: Long,
    val start: Long,
    val end: Long,
    val annual: Boolean,
    val parent: Long = 0,
    val archived: Boolean = false,
) {
    fun covers(day: Long) = day in start..end
}

fun validatePlans(plans: List<Plan>) {
    val index = plans.associateBy { it.id }
    require(index.size == plans.size)
    plans.forEach { p ->
        require(p.id > 0 && p.cents in 1..Money.MAX_CENTS && p.name.isNotBlank() && p.name.length <= 32)
        val first = LocalDate.ofEpochDay(p.start)
        val last = LocalDate.ofEpochDay(p.end)
        require(first <= last && first.year >= 1 && last.year <= 9999)
        if (p.annual) require(first.dayOfYear == 1 && last == first.plusYears(1).minusDays(1))
        if (p.parent != 0L) {
            val root = requireNotNull(index[p.parent])
            require(root.annual && root.parent == 0L && root.covers(p.start) && root.covers(p.end))
            require(!root.archived || p.archived)
        }
    }
}

fun List<Plan>.label(id: Long) = when (id) {
    0L -> "月生活费"
    -1L -> "不纳入预算"
    else -> find { it.id == id }?.name ?: "预算 #$id"
}

fun List<EntryRecord>.netExpense() = filter { it.type == EntryType.EXPENSE }
    .sumOf { if (it.refundOf == null) it.amountCents else -it.amountCents }

data class Balance(val rows: List<EntryRecord>, val remaining: Long, val reserved: Map<String, Long>) {
    val spent = rows.netExpense().coerceAtLeast(0)
    val free = remaining - reserved.values.sum()
}

fun Plan.balance(plans: List<Plan>, entries: List<EntryRecord>, day: Long): Balance {
    val children = plans.filter { it.parent == id }
    val ids = children.map { it.id }.toSet() + id
    val rows = entries.filter { it.planId in ids && it.date.toEpochDay() <= day }
    val reserved = children.filter { !it.archived && it.end >= day }.associate { child ->
        val used = rows.filter { it.planId == child.id }.netExpense().coerceAtLeast(0)
        "${child.name} #${child.id}" to (child.cents - used).coerceAtLeast(0)
    }.filterValues { it > 0 }
    return Balance(rows, cents - rows.netExpense().coerceAtLeast(0), reserved)
}
