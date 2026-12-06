package com.shidda.app

import com.shidda.app.domain.ReminderScheduling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Phase 7 unit tests: scheduling, suitable hours, phrase variety, week start. */
class Phase7LogicTest {

    @Test fun `suitable hours are 9 to 21 exclusive`() {
        assertTrue(ReminderScheduling.isSuitableHour(9))
        assertTrue(ReminderScheduling.isSuitableHour(20))
        assertFalse(ReminderScheduling.isSuitableHour(8))
        assertFalse(ReminderScheduling.isSuitableHour(21))
        assertFalse(ReminderScheduling.isSuitableHour(0))
        assertFalse(ReminderScheduling.isSuitableHour(23))
    }

    @Test fun `delay until next target time is today when still ahead`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 6, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val delay = ReminderScheduling.delayUntilNext(now, 10, 0)
        assertEquals(2 * 60 * 60 * 1000L, delay)
    }

    @Test fun `delay until next target time is tomorrow when already passed`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 6, 11, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val delay = ReminderScheduling.delayUntilNext(now, 10, 0)
        assertEquals(23 * 60 * 60 * 1000L, delay)
    }

    @Test fun `phrase picker never repeats the last one when others exist`() {
        repeat(20) {
            val picked = ReminderScheduling.pickPhraseId(listOf(1L, 2L, 3L), 2L)
            assertTrue(picked == 1L || picked == 3L)
        }
    }

    @Test fun `phrase picker returns the only phrase when it is the last one`() {
        assertEquals(5L, ReminderScheduling.pickPhraseId(listOf(5L), 5L))
        assertEquals(null, ReminderScheduling.pickPhraseId(emptyList(), null))
    }

    @Test fun `week start Saturday for a Sunday`() {
        // Sunday 2026-12-06: week starting Saturday begins 2026-12-05.
        val sunday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 6, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val start = ReminderScheduling.weekStartMillis(sunday, ReminderScheduling.WeekStart.SATURDAY)
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        assertEquals(Calendar.SATURDAY, cal.get(Calendar.DAY_OF_WEEK))
        assertEquals(5, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test fun `week start Monday for a Sunday`() {
        // Sunday 2026-12-06: week starting Monday began 2026-11-30.
        val sunday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 6, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val start = ReminderScheduling.weekStartMillis(sunday, ReminderScheduling.WeekStart.MONDAY)
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        assertEquals(Calendar.MONDAY, cal.get(Calendar.DAY_OF_WEEK))
        assertEquals(30, cal.get(Calendar.DAY_OF_MONTH))
    }
}
