package com.shidda.app.domain

/**
 * Phase 6 — PR engine, pure and unit-testable.
 *
 * Two rules are baked in here and enforced by every caller:
 *
 * 1. COMPLETED SETS ONLY (rule 2): every function takes completed
 *    sets as input. An unfinished set (isCompleted = false) never
 *    counts toward a PR, a chart point, or weekly volume. Callers
 *    must filter at the query level (`s.isCompleted = 1`) AND pass
 *    only completed sets here.
 *
 * 2. RECOMPUTE FROM TRUTH (rule 1): the `personal_records` table is
 *    a cache, never the source of truth. [computePrs] derives the
 *    true PRs from the completed sets themselves, so after an edit
 *    or a delete the repository can wipe the cache and rebuild it —
 *    no phantom PR can survive a corrected weight.
 *
 * PR types: MAX_WEIGHT (heaviest completed set), EST_1RM (best Epley
 * estimate from a completed set), MAX_VOLUME (biggest single-session
 * total volume for the exercise).
 */
object PrEngine {

    data class CompletedSet(
        val setId: Long,
        val sessionId: Long,
        val startedAt: Long,
        val weightKg: Double,
        val reps: Int,
    )

    data class PrSummary(
        val maxWeightKg: Double?,
        val maxWeightSetId: Long?,
        val est1RmKg: Double?,
        val est1RmSetId: Long?,
        val maxSessionVolumeKg: Double?,
        val maxSessionVolumeSessionId: Long?,
        val totalCompletedSets: Int,
        val totalVolumeKg: Double,
    )

    data class ProgressPoint(
        val startedAt: Long,
        val maxWeightKg: Double,
        val totalVolumeKg: Double,
        val est1RmKg: Double,
    )

    fun computePrs(sets: List<CompletedSet>): PrSummary {
        if (sets.isEmpty()) {
            return PrSummary(null, null, null, null, null, null, 0, 0.0)
        }
        val bestWeight = sets.maxByOrNull { it.weightKg }
        val best1Rm = sets.maxByOrNull { ProgressCalculations.estimatedOneRepMax(it.weightKg, it.reps) }
        val volumeBySession = sets.groupBy { it.sessionId }
            .mapValues { (_, sessionSets) -> sessionSets.sumOf { it.weightKg * it.reps } }
        val bestVolume = volumeBySession.maxByOrNull { it.value }
        return PrSummary(
            maxWeightKg = bestWeight?.weightKg,
            maxWeightSetId = bestWeight?.setId,
            est1RmKg = best1Rm?.let { ProgressCalculations.estimatedOneRepMax(it.weightKg, it.reps) },
            est1RmSetId = best1Rm?.setId,
            maxSessionVolumeKg = bestVolume?.value,
            maxSessionVolumeSessionId = bestVolume?.key,
            totalCompletedSets = sets.size,
            totalVolumeKg = sets.sumOf { it.weightKg * it.reps },
        )
    }

    /** One point per completed session, in time order. */
    fun progressPoints(sets: List<CompletedSet>): List<ProgressPoint> =
        sets.groupBy { it.sessionId }
            .map { (sessionId, sessionSets) ->
                ProgressPoint(
                    startedAt = sessionSets.minOf { it.startedAt },
                    maxWeightKg = sessionSets.maxOf { it.weightKg },
                    totalVolumeKg = sessionSets.sumOf { it.weightKg * it.reps },
                    est1RmKg = sessionSets.maxOf { ProgressCalculations.estimatedOneRepMax(it.weightKg, it.reps) },
                )
            }
            .sortedBy { it.startedAt }

    /** Live detection: does [candidate] beat [previousBest] on this measure? */
    fun isNewMaxWeight(candidateWeightKg: Double, previousBest: Double?): Boolean =
        ProgressCalculations.isMaxWeightPr(candidateWeightKg, previousBest)

    fun isNewEst1Rm(candidateWeightKg: Double, candidateReps: Int, previousBest: Double?): Boolean =
        previousBest == null ||
            ProgressCalculations.estimatedOneRepMax(candidateWeightKg, candidateReps) > previousBest

    fun isNewSessionVolume(candidateVolumeKg: Double, previousBest: Double?): Boolean =
        ProgressCalculations.isVolumePr(candidateVolumeKg, previousBest)
}
