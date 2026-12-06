package com.shidda.app.domain

/**
 * Phase 2 — pure validation for the exercise editor, unit-testable.
 * Rules: a name is required (Arabic, trimmed), and at least one
 * primary muscle is required. Everything else is optional.
 */
object ExerciseValidation {

    sealed interface Result {
        data object Valid : Result
        data class Invalid(val reason: String) : Result
    }

    fun validateFull(
        nameAr: String,
        primaryMuscleIds: Set<Long>,
        secondaryMuscleIds: Set<Long>,
    ): Result {
        if (nameAr.isBlank()) return Result.Invalid("اسم التمرين مطلوب")
        if (primaryMuscleIds.isEmpty()) {
            return Result.Invalid("اختار عضلة أساسية واحدة على الأقل")
        }
        if (primaryMuscleIds.intersect(secondaryMuscleIds).isNotEmpty()) {
            return Result.Invalid("عضلة لا تكون أساسية وثانوية معًا")
        }
        return Result.Valid
    }

    /** Library list filtering, pure so the ViewModel stays thin. */
    fun filterExercises(
        names: List<String>,
        query: String,
    ): List<String> {
        val q = query.trim()
        if (q.isEmpty()) return names
        return names.filter { it.contains(q) }
    }
}
