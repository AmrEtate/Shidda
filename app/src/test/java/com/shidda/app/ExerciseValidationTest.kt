package com.shidda.app

import com.shidda.app.domain.ExerciseValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 2 unit tests for the exercise editor validation. */
class ExerciseValidationTest {

    @Test fun `blank name is invalid`() {
        val result = ExerciseValidation.validateFull("   ", setOf(1L), emptySet())
        assertTrue(result is ExerciseValidation.Result.Invalid)
    }

    @Test fun `no primary muscle is invalid`() {
        val result = ExerciseValidation.validateFull("بنش", emptySet(), setOf(1L))
        assertTrue(result is ExerciseValidation.Result.Invalid)
    }

    @Test fun `same muscle primary and secondary is invalid`() {
        val result = ExerciseValidation.validateFull("بنش", setOf(1L), setOf(1L))
        assertTrue(result is ExerciseValidation.Result.Invalid)
    }

    @Test fun `name plus one primary muscle is valid`() {
        val result = ExerciseValidation.validateFull("بنش", setOf(1L), setOf(2L))
        assertEquals(ExerciseValidation.Result.Valid, result)
    }
}
