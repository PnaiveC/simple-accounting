package cn.prologuez.simpleaccounting.domain

import androidx.room.Entity
import java.time.LocalDate
import java.time.YearMonth

@Entity(tableName = "scenes", primaryKeys = ["month", "planId"])
data class Scene(
    val month: String,
    val planId: Long,
    val start: Long,
    val end: Long,
    val preselect: Boolean,
    val exclude: Boolean,
    val original: Long,
    val suggested: Long,
    val confirmed: Long, // 0 keeps the existing monthly budget
)

fun suggestion(base: Long, days: Int, away: Long) =
    (base * (days - away) + days / 2) / days

fun validateScenes(scenes: List<Scene>, plans: List<Plan>, budgets: Map<String, Long>) {
    val index = plans.associateBy { it.id }
    scenes.groupBy { it.month }.forEach { (key, rows) ->
        val month = YearMonth.parse(key)
        require(rows.distinctBy { it.planId }.size == rows.size)
        require(rows.count { it.confirmed > 0 } <= 1)
        require(rows.sortedBy { it.start }.zipWithNext().all { (a, b) -> a.end < b.start })
        rows.forEach {
            val plan = index.getValue(it.planId)
            require(!plan.annual && plan.covers(it.start) && plan.covers(it.end))
            require(it.start >= month.atDay(1).toEpochDay() && it.end <= month.atEndOfMonth().toEpochDay() && it.start <= it.end)
            require(it.original in 0..Money.MAX_CENTS && it.confirmed in 0..Money.MAX_CENTS)
            require(it.suggested == suggestion(it.original, month.lengthOfMonth(), it.end - it.start + 1))
            require(it.confirmed == 0L || (it.original > 0 && budgets[key] == it.confirmed))
            require(it.preselect || it.exclude || it.confirmed > 0)
        }
    }
}

fun List<Scene>.defaultPlan(date: LocalDate) =
    firstOrNull { it.preselect && date.toEpochDay() in it.start..it.end }?.planId ?: 0L

data class LivingCost(val days: Int, val daily: Long, val projected: Long)

fun livingCost(month: YearMonth, today: LocalDate, scenes: List<Scene>, rows: List<EntryRecord>): LivingCost? {
    val normal = (1..month.lengthOfMonth()).map(month::atDay).filter { date ->
        date <= today && scenes.none { it.exclude && date.toEpochDay() in it.start..it.end }
    }.toSet()
    val days = normal.size
    if (days == 0) return null
    val spent = rows.filter { it.planId == 0L && it.date in normal }.netExpense().coerceAtLeast(0)
    return LivingCost(days, (spent + days / 2) / days, (spent * month.lengthOfMonth() + days / 2) / days)
}
