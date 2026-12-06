package com.shidda.app.domain

/**
 * Phase 3 (point 2) — saving a free session as a routine, pure logic.
 * Exercises are copied in the session's order. Each exercise's
 * [RoutineDayExercise.targetSets] defaults to the number of sets
 * actually executed in the session; when no set was logged for an
 * exercise, the default is [DEFAULT_TARGET_SETS] (3) so the new
 * routine is still usable. Target reps default to the min..max reps
 * actually logged, or null when nothing was logged.
 */
object RoutineBuilding {
    const val DEFAULT_TARGET_SETS = 3

    fun targetSetsFor(executedSetCount: Int): Int =
        if (executedSetCount > 0) executedSetCount else DEFAULT_TARGET_SETS

    fun targetRepsRange(repsLogged: List<Int>): Pair<Int, Int>? {
        if (repsLogged.isEmpty()) return null
        return repsLogged.min() to repsLogged.max()
    }
}
