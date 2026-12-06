package com.shidda.app.domain

import kotlin.math.roundToInt

/**
 * Phase 1 pure calculations — no Android dependencies, unit-testable.
 * Volume = weight x reps. 1RM estimate uses Epley.
 */
object ProgressCalculations {

    /** Volume of one set, in kg. */
    fun setVolume(weightKg: Double, reps: Int): Double = weightKg * reps

    /** Total volume of a list of (weight, reps) sets. */
    fun totalVolume(sets: List<Pair<Double, Int>>): Double =
        sets.sumOf { (w, r) -> w * r }

    /**
     * Estimated 1RM (Epley): weight * (1 + reps / 30).
     * reps = 1 returns the weight itself; reps <= 0 returns 0.
     */
    fun estimatedOneRepMax(weightKg: Double, reps: Int): Double {
        if (reps <= 0 || weightKg <= 0.0) return 0.0
        if (reps == 1) return weightKg
        return weightKg * (1.0 + reps / 30.0)
    }

    /** A new PR when the set beats the previous best on that measure. */
    fun isMaxWeightPr(weightKg: Double, previousBestWeightKg: Double?): Boolean =
        previousBestWeightKg == null || weightKg > previousBestWeightKg

    fun isVolumePr(volume: Double, previousBestVolume: Double?): Boolean =
        previousBestVolume == null || volume > previousBestVolume

    /** RPE <-> RIR hint shown in the UI only (approximate, never enforced). */
    fun rirHintForRpe(rpe: Int): Int? = when (rpe) {
        10 -> 0
        9 -> 1
        8 -> 2
        7 -> 3
        else -> null
    }

    fun rpeHintForRir(rir: Int): Int? = when (rir) {
        0 -> 10
        1 -> 9
        2 -> 8
        3 -> 7
        else -> null
    }

    fun formatWeight(weightKg: Double): String {
        val rounded = (weightKg * 10).roundToInt() / 10.0
        return if (rounded == rounded.toInt().toDouble()) "${rounded.toInt()}" else "$rounded"
    }
}
