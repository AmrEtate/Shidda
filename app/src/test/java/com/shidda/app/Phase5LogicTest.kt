package com.shidda.app

import com.shidda.app.domain.RestTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 5 unit tests: elapsedRealtime-based timer math. */
class Phase5LogicTest {

    @Test fun `remaining is computed from the end instant, not a counter`() {
        val end = RestTimer.endElapsedFromNow(1_000L, 90)
        assertEquals(90_000L, end - 1_000L)
        assertEquals(90, RestTimer.remainingSeconds(end, 1_000L))
        // A delayed tick (e.g. Doze) jumps straight to the true value.
        assertEquals(30, RestTimer.remainingSeconds(end, 61_000L))
        assertEquals(0, RestTimer.remainingSeconds(end, 200_000L))
    }

    @Test fun `timer finishes exactly at the end instant`() {
        val end = RestTimer.endElapsedFromNow(0L, 60)
        assertFalse(RestTimer.isFinished(end, 59_999L))
        assertTrue(RestTimer.isFinished(end, 60_000L))
    }

    @Test fun `format is mm colon ss`() {
        assertEquals("1:30", RestTimer.format(90))
        assertEquals("0:05", RestTimer.format(5))
        assertEquals("10:00", RestTimer.format(600))
    }

    @Test fun `duration is clamped to 15 to 600 seconds`() {
        assertEquals(15, RestTimer.clampDuration(5))
        assertEquals(600, RestTimer.clampDuration(900))
        assertEquals(90, RestTimer.clampDuration(90))
    }
}
