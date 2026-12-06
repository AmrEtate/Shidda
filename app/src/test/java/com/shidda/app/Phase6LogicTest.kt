package com.shidda.app

import com.shidda.app.domain.PrEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 6 unit tests: PR computation from completed sets only. */
class Phase6LogicTest {

    private fun set(id: Long, session: Long, day: Long, weight: Double, reps: Int) =
        PrEngine.CompletedSet(id, session, day, weight, reps)

    @Test fun `empty sets give no PRs`() {
        val summary = PrEngine.computePrs(emptyList())
        assertNull(summary.maxWeightKg)
        assertNull(summary.est1RmKg)
        assertEquals(0, summary.totalCompletedSets)
    }

    @Test fun `max weight and est 1RM come from the best completed set`() {
        val summary = PrEngine.computePrs(
            listOf(set(1, 1, 1000, 60.0, 10), set(2, 1, 1000, 70.0, 5)),
        )
        assertEquals(70.0, summary.maxWeightKg!!, 0.0)
        // Epley: 60*(1+10/30)=80 vs 70*(1+5/30)=81.67 -> set 2 wins.
        assertEquals(81.67, summary.est1RmKg!!, 0.01)
        assertEquals(2, summary.totalCompletedSets)
    }

    @Test fun `max session volume picks the biggest session`() {
        val summary = PrEngine.computePrs(
            listOf(
                set(1, 1, 1000, 60.0, 10), // 600
                set(2, 2, 2000, 80.0, 10), // 800
                set(3, 2, 2000, 80.0, 8), // 640 -> session 2 total 1440
            ),
        )
        assertEquals(1440.0, summary.maxSessionVolumeKg!!, 0.0)
        assertEquals(2L, summary.maxSessionVolumeSessionId)
    }

    @Test fun `recompute after deleting the record set drops the PR`() {
        val before = PrEngine.computePrs(
            listOf(set(1, 1, 1000, 100.0, 5), set(2, 1, 1000, 60.0, 10)),
        )
        assertEquals(100.0, before.maxWeightKg!!, 0.0)
        // Simulate deleting set 1 (the record): recompute from the rest.
        val after = PrEngine.computePrs(listOf(set(2, 1, 1000, 60.0, 10)))
        assertEquals(60.0, after.maxWeightKg!!, 0.0)
    }

    @Test fun `progress points are one per session in time order`() {
        val points = PrEngine.progressPoints(
            listOf(
                set(1, 2, 2000, 70.0, 8),
                set(2, 1, 1000, 60.0, 10),
                set(3, 1, 1000, 62.5, 8),
            ),
        )
        assertEquals(2, points.size)
        assertEquals(1000L, points[0].startedAt)
        assertEquals(62.5, points[0].maxWeightKg, 0.0)
        assertEquals(1100.0, points[0].totalVolumeKg, 0.0)
    }

    @Test fun `single session gives a single progress point`() {
        val points = PrEngine.progressPoints(listOf(set(1, 1, 1000, 60.0, 10)))
        assertEquals(1, points.size)
        assertEquals(60.0, points[0].maxWeightKg, 0.0)
    }

    @Test fun `live detection beats previous best only when heavier`() {
        assertTrue(PrEngine.isNewMaxWeight(72.5, 70.0))
        assertTrue(PrEngine.isNewMaxWeight(70.0, null))
        assertEquals(false, PrEngine.isNewMaxWeight(70.0, 70.0))
        assertEquals(false, PrEngine.isNewMaxWeight(65.0, 70.0))
    }
}
