package cn.prologuez.simpleaccounting

import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class ReminderTest {
    @Test fun completeDaysAndCooldown() {
        assertFalse(suggest(10, null, 0, 0, 0))
        assertFalse(suggest(10, 8, 0, 0, 0))
        assertTrue(suggest(10, 7, 0, 0, 0))
        assertFalse(suggest(50, 7, 7, 24, 1))
        assertFalse(suggest(23, 15, 7, 24, 1))
        assertTrue(suggest(24, 15, 7, 24, 1))
        assertFalse(suggest(53, 30, 15, 54, 2))
        assertTrue(suggest(54, 30, 15, 54, 2))
        assertFalse(suggest(100, 60, 30, 84, 3))
    }

    @Test fun dailyDedupAndSkip() {
        assertTrue(shouldNotify(3, 3, 2, null, true))
        assertTrue(shouldNotify(3, 3, 2, 3, false))
        assertFalse(shouldNotify(3, 3, 2, 3, true))
        assertFalse(shouldNotify(3, 3, 3, null, false))
        assertFalse(shouldNotify(3, 2, 1, null, false))
    }

    @Test fun localClockAcrossDstAndMidnight() {
        val now = ZonedDateTime.parse("2026-03-07T21:00-05:00[America/New_York]")
        assertEquals(now.plusDays(1), nextAlarm(now, 1260))
        assertEquals(now.plusMinutes(1), nextAlarm(now, 1261))
        assertEquals(now.plusHours(3), nextAlarm(now, 0))
    }
}
