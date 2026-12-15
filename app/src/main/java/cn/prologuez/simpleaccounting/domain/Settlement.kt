package cn.prologuez.simpleaccounting.domain

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.YearMonth

@Entity(tableName = "settlements")
data class Settlement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val label: String,
    val start: Long,
    val end: Long,
    val amount: Long,
    val spent: Long,
    val pooled: Boolean = false,
    val created: Long = 0,
) {
    val difference get() = amount - spent
    val contribution get() = if (pooled) difference else 0L
    val key get() = planId to start
    fun matches(other: Settlement) = key == other.key && end == other.end &&
        amount == other.amount && spent == other.spent
}

fun YearMonth.review(amount: Long, spent: Long) = Settlement(
    planId = 0, label = "月生活费", start = atDay(1).toEpochDay(), end = atEndOfMonth().toEpochDay(),
    amount = amount, spent = spent,
)

fun Plan.review(spent: Long) = Settlement(
    planId = id, label = name, start = start, end = end, amount = cents, spent = spent,
)

fun List<Settlement>.poolBalance(): Long =
    groupBy { it.key }.values.fold(0L) { sum, versions ->
        Math.addExact(sum, versions.maxBy { it.id }.contribution)
    }

fun validateSettlements(history: List<Settlement>, plans: List<Plan>, months: Set<String>) {
    val index = plans.associateBy { it.id }
    require(history.distinctBy { it.id }.size == history.size)
    history.forEach {
        require(it.id > 0 && it.created > 0 && it.amount in 1..Money.MAX_CENTS && it.spent >= 0)
        // A backup can travel across time zones. Reject only periods still open even at UTC+14.
        val latestDay = java.time.Instant.ofEpochMilli(it.created)
            .atZone(java.time.ZoneOffset.ofHours(14)).toLocalDate()
        require(it.end < latestDay.toEpochDay())
        require(it.label.isNotBlank() && it.label.length <= 32)
        if (it.planId == 0L) {
            val month = YearMonth.from(LocalDate.ofEpochDay(it.start))
            require(month.toString() in months && it.matches(month.review(it.amount, it.spent)))
        } else {
            val plan = index.getValue(it.planId)
            require(plan.parent == 0L && it.start == plan.start && it.end == plan.end)
        }
    }
    history.poolBalance()
}
