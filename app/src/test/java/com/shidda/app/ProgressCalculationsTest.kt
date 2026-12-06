package com.shidda.app

import com.shidda.app.domain.ProgressCalculations
import org.junit.Assert.assertEquals
import org.junit.Test

/** Phase 1 unit tests for the pure calculations (run with `./gradlew testDebugUnitTest`). */
class ProgressCalculationsTest {

    @Test fun `set volume is weight times reps`() {
        assertEquals(1000.0, ProgressCalculations.setVolume(100.0, 10), 0.001)
    }

    @Test fun `epley 1rm for 100kg x 10 is about 133`() {
        assertEquals(133.33, ProgressCalculations.estimatedOneRepMax(100.0, 10), 0.01)
    }

    @Test fun `epley 1rm for a single is the weight itself`() {
        assertEquals(120.0, ProgressCalculations.estimatedOneRepMax(120.0, 1), 0.001)
    }

    @Test fun `rpe 10 hints rir 0 and rpe 8 hints rir 2`() {
        assertEquals(0, ProgressCalculations.rirHintForRpe(10))
        assertEquals(2, ProgressCalculations.rirHintForRpe(8))
    }

    @Test fun `no previous best means any completed set is a pr`() {
        assertEquals(true, ProgressCalculations.isMaxWeightPr(60.0, null))
    }
}
