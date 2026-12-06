package com.shidda.app

import com.shidda.app.domain.RpeRir
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4 unit tests: RPE/RIR equivalence hints and validation. */
class Phase4LogicTest {

    @Test fun `RPE 10 implies RIR 0`() {
        assertEquals(0, RpeRir.rirForRpe(10))
        assertEquals(1, RpeRir.rirForRpe(9))
        assertEquals(2, RpeRir.rirForRpe(8))
    }

    @Test fun `RIR 0 implies RPE 10`() {
        assertEquals(10, RpeRir.rpeForRir(0))
        assertEquals(9, RpeRir.rpeForRir(1))
    }

    @Test fun `out of range values give no hint`() {
        assertNull(RpeRir.rirForRpe(11))
        assertNull(RpeRir.rirForRpe(0))
        assertNull(RpeRir.rpeForRir(11))
    }

    @Test fun `hint text shows equivalence when only one is set`() {
        assertEquals("RPE 9 ≈ RIR 1", RpeRir.hintText(9, null))
        assertEquals("RIR 2 ≈ RPE 8", RpeRir.hintText(null, 2))
        assertNull(RpeRir.hintText(null, null))
    }

    @Test fun `matching pair sums to 10`() {
        assertTrue(RpeRir.hintText(8, 2)?.contains("✓") == true)
    }

    @Test fun `validation ranges`() {
        assertTrue(RpeRir.isValidRpe(1))
        assertTrue(RpeRir.isValidRpe(10))
        assertFalse(RpeRir.isValidRpe(0))
        assertFalse(RpeRir.isValidRpe(11))
        assertTrue(RpeRir.isValidRir(0))
        assertTrue(RpeRir.isValidRpe(null))
    }

    @Test fun `weight step is 2_5 kg`() {
        assertEquals(2.5, RpeRir.WEIGHT_STEP_KG, 0.0)
    }
}
