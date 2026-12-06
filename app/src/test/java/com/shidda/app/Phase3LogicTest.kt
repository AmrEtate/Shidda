package com.shidda.app

import com.shidda.app.domain.ImageCompression
import com.shidda.app.domain.RoutineBuilding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 3 unit tests: photo compression sizing + save-as-routine defaults. */
class Phase3LogicTest {

    @Test fun `small photo is not resized`() {
        assertEquals(800 to 600, ImageCompression.scaledSize(800, 600))
        assertFalse(ImageCompression.needsCompression(800, 600))
    }

    @Test fun `wide camera photo scales longest side to 1080`() {
        assertEquals(1080 to 810, ImageCompression.scaledSize(4000, 3000))
        assertTrue(ImageCompression.needsCompression(4000, 3000))
    }

    @Test fun `tall photo scales longest side to 1080`() {
        assertEquals(810 to 1080, ImageCompression.scaledSize(3000, 4000))
    }

    @Test fun `executed sets become target sets`() {
        assertEquals(4, RoutineBuilding.targetSetsFor(4))
    }

    @Test fun `no logged sets fall back to 3`() {
        assertEquals(3, RoutineBuilding.targetSetsFor(0))
    }

    @Test fun `reps range is min to max`() {
        assertEquals(8 to 12, RoutineBuilding.targetRepsRange(listOf(10, 8, 12)))
        assertEquals(null, RoutineBuilding.targetRepsRange(emptyList()))
    }
}
