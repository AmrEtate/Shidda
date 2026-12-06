package com.shidda.app.domain

/**
 * Phase 4 — RPE / RIR hint logic, pure and unit-testable.
 * Both are optional and independent in the database; the UI shows only
 * a visual equivalence hint, never forces one from the other:
 * RPE 10 ≈ RIR 0, RPE 9 ≈ RIR 1, RPE 8 ≈ RIR 2, … (RIR ≈ 10 − RPE).
 */
object RpeRir {
    const val MIN_RPE = 1
    const val MAX_RPE = 10
    const val MIN_RIR = 0
    const val MAX_RIR = 10

    fun isValidRpe(value: Int?): Boolean = value == null || value in MIN_RPE..MAX_RPE
    fun isValidRir(value: Int?): Boolean = value == null || value in MIN_RIR..MAX_RIR

    /** RIR implied by an RPE, or null when the RPE is out of range. */
    fun rirForRpe(rpe: Int?): Int? = rpe?.takeIf { it in MIN_RPE..MAX_RPE }?.let { MAX_RPE - it }

    /** RPE implied by an RIR, or null when the RIR is out of range. */
    fun rpeForRir(rir: Int?): Int? = rir?.takeIf { it in MIN_RIR..MAX_RIR }?.let { MAX_RPE - it }

    /** One-line hint shown under the RPE/RIR fields, or null. */
    fun hintText(rpe: Int?, rir: Int?): String? = when {
        rpe != null && rir == null -> rirForRpe(rpe)?.let { "RPE $rpe ≈ RIR $it" }
        rir != null && rpe == null -> rpeForRir(rir)?.let { "RIR $rir ≈ RPE $it" }
        rpe != null && rir != null -> if (rpe + rir == MAX_RPE) "RPE $rpe + RIR $rir = 10 ✓" else "RPE $rpe و RIR $rir غير متطابقين (المجموع عادة 10)"
        else -> null
    }

    /** Quick weight step for the one-hand ± buttons (kg). */
    const val WEIGHT_STEP_KG = 2.5
}
