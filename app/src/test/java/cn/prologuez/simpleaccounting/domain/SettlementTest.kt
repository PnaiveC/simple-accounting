package cn.prologuez.simpleaccounting.domain

import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class SettlementTest {
    private val june = YearMonth.of(2025, 6).review(200000, 172600).copy(id = 1, pooled = true)
    private val july = YearMonth.of(2025, 7).review(200000, 227400).copy(id = 2, pooled = true)

    @Test fun signedPoolUsesOnlyLatestChoiceForEachPeriod() {
        assertEquals(27400L, listOf(june).poolBalance())
        assertEquals(-27400L, listOf(july).poolBalance())
        assertEquals(0L, listOf(july, june).poolBalance())
        assertEquals(27400L, listOf(june, july, july.copy(id = 3, pooled = false)).poolBalance())
        assertEquals(100L, listOf(june.copy(id = 3, spent = 172500), july, june).poolBalance())
    }

    @Test fun childCannotBeSettledSeparately() {
        val child = Plan(2, "游戏", 50000, june.start, june.end, false, parent = 1)
        assertTrue(runCatching {
            validateSettlements(listOf(child.review(0).copy(id = 1, created = 1)), listOf(child), emptySet())
        }.isFailure)
    }
}
