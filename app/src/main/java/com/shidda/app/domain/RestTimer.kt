package com.shidda.app.domain

/**
 * Phase 5 (point 1) — rest-timer math, pure and unit-testable.
 *
 * The timer is NEVER a counter in memory. It is a single end instant
 * on [android.os.SystemClock.elapsedRealtime] (monotonic, keeps running
 * through Doze / screen-off). Every tick recomputes
 * `remaining = endElapsed - elapsedRealtime()`, so even if the OS
 * delays a tick in battery saver, the displayed time jumps to the
 * correct value and the finish fires on time — the timer never drifts
 * by a second per tick.
 */
object RestTimer {
    const val DEFAULT_REST_SECONDS = 90
    const val ADD_15_SECONDS = 15
    const val ADD_30_SECONDS = 30
    const val MIN_REST_SECONDS = 15
    const val MAX_REST_SECONDS = 600

    /** End instant for a timer started now with [durationSeconds]. */
    fun endElapsedFromNow(nowElapsedMs: Long, durationSeconds: Int): Long =
        nowElapsedMs + durationSeconds * 1000L

    /** Whole seconds left, never negative. */
    fun remainingSeconds(endElapsedMs: Long, nowElapsedMs: Long): Long =
        ((endElapsedMs - nowElapsedMs) / 1000L).coerceAtLeast(0L)

    fun isFinished(endElapsedMs: Long, nowElapsedMs: Long): Boolean =
        nowElapsedMs >= endElapsedMs

    fun clampDuration(seconds: Int): Int = seconds.coerceIn(MIN_REST_SECONDS, MAX_REST_SECONDS)

    fun format(seconds: Long): String {
        val minutes = seconds / 60
        val secs = seconds % 60
        return "%d:%02d".format(minutes, secs)
    }
}
