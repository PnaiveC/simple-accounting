package cn.prologuez.simpleaccounting.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PlanTest {
    private val day = LocalDate.of(2026, 5, 1).toEpochDay()
    private val year = Plan(1, "年度", 1000000, day - 120, day + 244, true)
    private val trip = Plan(2, "旅行", 700000, day, day + 5, false, 1)
    private fun entry(id: Long, amount: Long, plan: Long, original: Long? = null) =
        EntryRecord(id, EntryType.EXPENSE, amount, 1, "", LocalDate.ofEpochDay(day), 0, 0,
            refundOf = original, planId = plan)

    @Test fun reserveAndRelease() {
        val entries = listOf(entry(1, 400000, 1))
        fun result(date: Long) = year.balance(listOf(year, trip), entries, date)
        assertEquals(600000L, result(day).remaining)
        assertEquals(-100000L, result(day + 5).free)
        assertEquals(600000L, result(day + 6).free)
        assertEquals(500000L, year.balance(listOf(year, trip), entries + entry(2, 100000, 2), day).remaining)
    }

    @Test fun unconfiguredMonthAndCategoryLimits() {
        val entries = listOf(entry(1, 3500, 0).copy(isOneTimeExpense = true), entry(2, 1200, 1),
            entry(3, 1000, -1), entry(4, 500, 0, 1))
        val date = LocalDate.ofEpochDay(day)
        val state = cn.prologuez.simpleaccounting.ui.buildMonthOverview(
            java.time.YearMonth.from(date), date, entries,
            categories = listOf(Category(1, "餐饮", EntryType.EXPENSE)), limits = mapOf(1L to 10000L))
        assertFalse(state.hasBudget)
        assertEquals(5200L, state.totals.netCents)
        assertEquals(3000L, state.living.budgetSpent)
        assertEquals(3000L, state.categoryLimits.single().spent)
        val filter = ReportFilters(type = EntryType.EXPENSE, planId = 1, categoryIds = setOf(1L))
        val row = ReportEntry(2, EntryType.EXPENSE, 1200, 1, date, emptySet(), planId = 1)
        assertTrue(filter.matches(row))
        assertFalse(filter.matches(row.copy(planId = 0)))
        assertFalse(filter.matches(row.copy(categoryId = 2)))
    }

    @Test fun invalidHierarchy() {
        validatePlans(listOf(year, trip))
        assertTrue(runCatching { validatePlans(listOf(year.copy(parent = 1))) }.isFailure)
        assertTrue(runCatching { validatePlans(listOf(year, trip.copy(end = year.end + 1))) }.isFailure)
        assertTrue(runCatching { validatePlans(listOf(year, trip, trip.copy(id = 3, parent = 2))) }.isFailure)
    }

    @Test fun independentPlans() {
        val entries = listOf(entry(1,90000,0), entry(2,40000,1), entry(3,30000,2),
            entry(4,10000,-1), entry(5,5000,2,3))
        assertEquals(165000L, entries.netExpense())
        assertEquals(90000L, entries.filter { it.planId == 0L }.netExpense())
        assertEquals(25000L, trip.balance(listOf(trip), entries, day).spent)
        assertEquals(40000L, year.balance(listOf(year), entries, day).spent)
    }
}
