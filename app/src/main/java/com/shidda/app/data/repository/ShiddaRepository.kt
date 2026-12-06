package com.shidda.app.data.repository

import com.shidda.app.data.db.Equipment
import com.shidda.app.data.db.Exercise
import com.shidda.app.data.db.ExerciseEquipment
import com.shidda.app.data.db.ExercisePrimaryMuscle
import com.shidda.app.data.db.ExerciseSecondaryMuscle
import com.shidda.app.data.db.ExerciseStatus
import com.shidda.app.data.db.GymSet
import com.shidda.app.data.db.MuscleGroup
import com.shidda.app.data.db.PersonalRecord
import com.shidda.app.data.db.RecordType
import com.shidda.app.domain.PrEngine
import com.shidda.app.domain.ProgressCalculations
import com.shidda.app.data.db.MuscleRegion
import com.shidda.app.data.db.MuscleSubgroup
import com.shidda.app.data.db.Routine
import com.shidda.app.data.db.RoutineDay
import com.shidda.app.data.db.RoutineDayExercise
import com.shidda.app.data.db.SessionExercise
import com.shidda.app.data.db.SessionSource
import com.shidda.app.data.db.ShiddaDatabase
import com.shidda.app.data.db.WorkoutSession
import kotlinx.coroutines.flow.Flow

/**
 * Phase 2 repository — ViewModels talk to this, never to DAOs directly.
 * The archiving rule is enforced at the DAO level; this class only
 * exposes archive/restore, never a delete for exercises.
 *
 * Safety rules applied here:
 *  * Muscle taxonomy is never hard-deleted: deactivate only (isActive=0).
 *    Exercises linked to a deactivated node keep their rows.
 *  * Custom equipment can be deleted ONLY when no exercise uses it;
 *    otherwise [deleteEquipmentIfUnused] returns false and the caller
 *    shows "مستخدمة في تمارين" instead of breaking links.
 */
class ShiddaRepository(private val db: ShiddaDatabase) {

    suspend fun seedIfEmpty() = ShiddaDatabase.seedIfEmpty(db)

    // --- Library -----------------------------------------------------------

    fun activeExercisesFlow(): Flow<List<Exercise>> = db.exerciseDao().getActiveFlow()
    fun archivedExercisesFlow(): Flow<List<Exercise>> = db.exerciseDao().getArchivedFlow()

    suspend fun activeExercises(): List<Exercise> = db.exerciseDao().getActiveExercises()
    suspend fun archivedExercises(): List<Exercise> = db.exerciseDao().getArchived()
    suspend fun allExercises(): List<Exercise> = db.exerciseDao().getAllExercises()

    suspend fun searchExercises(query: String, includeArchived: Boolean): List<Exercise> =
        if (includeArchived) db.exerciseDao().searchAll(query)
        else db.exerciseDao().searchActive(query)

    suspend fun exercisesBySubgroup(subgroupId: Long): List<Exercise> =
        db.exerciseDao().getBySubgroup(subgroupId)

    suspend fun exercisesByEquipment(equipmentId: Long): List<Exercise> =
        db.exerciseDao().getByEquipment(equipmentId)

    suspend fun getExercise(id: Long): Exercise? = db.exerciseDao().getById(id)

    suspend fun getExerciseDetail(id: Long): ExerciseDetail? {
        val exercise = db.exerciseDao().getById(id) ?: return null
        return ExerciseDetail(
            exercise = exercise,
            primaryMuscles = db.exerciseDao().getPrimarySubgroups(id),
            secondaryMuscles = db.exerciseDao().getSecondarySubgroups(id),
            equipment = db.exerciseDao().getEquipmentForExercise(id),
        )
    }

    suspend fun archiveExercise(id: Long) = db.exerciseDao().archive(id)
    suspend fun restoreExercise(id: Long) = db.exerciseDao().restore(id)

    /**
     * Save a new exercise or update an existing one, replacing its
     * muscle / equipment links atomically. Returns the exercise id.
     * Caller must have validated the name + at least one primary muscle.
     */
    suspend fun saveExercise(
        exercise: Exercise,
        primaryMuscleIds: Set<Long>,
        secondaryMuscleIds: Set<Long>,
        equipmentIds: Set<Long>,
    ): Long {
        val dao = db.exerciseDao()
        val id = if (exercise.id == 0L) {
            dao.insert(exercise.copy(status = ExerciseStatus.ACTIVE))
        } else {
            dao.update(exercise.copy(updatedAt = System.currentTimeMillis()))
            exercise.id
        }
        dao.clearPrimaryMuscles(id)
        dao.clearSecondaryMuscles(id)
        dao.clearEquipment(id)
        dao.setPrimaryMuscles(primaryMuscleIds.map { ExercisePrimaryMuscle(id, it) })
        dao.setSecondaryMuscles(secondaryMuscleIds.map { ExerciseSecondaryMuscle(id, it) })
        dao.setEquipment(equipmentIds.map { ExerciseEquipment(id, it) })
        return id
    }

    suspend fun editorData(id: Long): ExerciseEditorData? {
        val exercise = db.exerciseDao().getById(id) ?: return null
        return ExerciseEditorData(
            exercise = exercise,
            primaryIds = db.exerciseDao().getPrimarySubgroupIds(id).toSet(),
            secondaryIds = db.exerciseDao().getSecondarySubgroupIds(id).toSet(),
            equipmentIds = db.exerciseDao().getEquipmentIds(id).toSet(),
        )
    }

    // --- Muscle tree ---------------------------------------------------------

    suspend fun muscleTree(): MuscleTree {
        val regions = db.muscleDao().getAllRegions()
        val groups = db.muscleDao().getAllGroups()
        val subgroups = db.muscleDao().getAllSubgroups()
        return MuscleTree(regions, groups, subgroups)
    }

    suspend fun activeMuscleTree(): MuscleTree {
        val regions = db.muscleDao().getActiveRegions()
        val groups = regions.flatMap { db.muscleDao().getGroupsForRegion(it.id) }
        val subgroups = groups.flatMap { db.muscleDao().getSubgroupsForGroup(it.id) }
        return MuscleTree(regions, groups, subgroups)
    }

    suspend fun subgroupName(id: Long): String? = db.muscleDao().getSubgroupById(id)?.nameAr
    suspend fun subgroupsByIds(ids: List<Long>): List<MuscleSubgroup> =
        if (ids.isEmpty()) emptyList() else db.muscleDao().getSubgroupsByIds(ids)

    suspend fun addRegion(nameAr: String, nameEn: String?): Long {
        val order = (db.muscleDao().maxRegionOrder() ?: -1) + 1
        return db.muscleDao().insertRegion(
            MuscleRegion(nameAr = nameAr.trim(), nameEn = nameEn?.trim()?.ifBlank { null },
                sortOrder = order, isCustom = true),
        )
    }

    suspend fun addGroup(regionId: Long, nameAr: String, nameEn: String?): Long {
        val order = (db.muscleDao().maxGroupOrder(regionId) ?: -1) + 1
        return db.muscleDao().insertGroup(
            MuscleGroup(regionId = regionId, nameAr = nameAr.trim(),
                nameEn = nameEn?.trim()?.ifBlank { null }, sortOrder = order, isCustom = true),
        )
    }

    suspend fun addSubgroup(
        groupId: Long,
        nameAr: String,
        nameEn: String?,
        synonymsAr: String?,
        synonymsEn: String?,
    ): Long {
        val order = (db.muscleDao().maxSubgroupOrder(groupId) ?: -1) + 1
        return db.muscleDao().insertSubgroup(
            MuscleSubgroup(groupId = groupId, nameAr = nameAr.trim(),
                nameEn = nameEn?.trim()?.ifBlank { null },
                synonymsAr = synonymsAr?.trim()?.ifBlank { null },
                synonymsEn = synonymsEn?.trim()?.ifBlank { null },
                sortOrder = order, isCustom = true),
        )
    }

    suspend fun renameRegion(id: Long, nameAr: String, nameEn: String?) {
        val old = db.muscleDao().getRegionById(id) ?: return
        db.muscleDao().updateRegion(old.copy(nameAr = nameAr.trim(), nameEn = nameEn?.trim()?.ifBlank { null }))
    }

    suspend fun renameGroup(id: Long, nameAr: String, nameEn: String?) {
        val old = db.muscleDao().getGroupById(id) ?: return
        db.muscleDao().updateGroup(old.copy(nameAr = nameAr.trim(), nameEn = nameEn?.trim()?.ifBlank { null }))
    }

    suspend fun renameSubgroup(
        id: Long,
        nameAr: String,
        nameEn: String?,
        synonymsAr: String?,
        synonymsEn: String?,
    ) {
        val old = db.muscleDao().getSubgroupById(id) ?: return
        db.muscleDao().updateSubgroup(
            old.copy(
                nameAr = nameAr.trim(),
                nameEn = nameEn?.trim()?.ifBlank { null },
                synonymsAr = synonymsAr?.trim()?.ifBlank { null },
                synonymsEn = synonymsEn?.trim()?.ifBlank { null },
            ),
        )
    }

    /** Safe delete = deactivate only. Built-in and custom alike. */
    suspend fun deactivateRegion(id: Long) = db.muscleDao().deactivateRegion(id)
    suspend fun deactivateGroup(id: Long) = db.muscleDao().deactivateGroup(id)
    suspend fun deactivateSubgroup(id: Long) = db.muscleDao().deactivateSubgroup(id)

    suspend fun reactivateRegion(id: Long) {
        val old = db.muscleDao().getRegionById(id) ?: return
        db.muscleDao().updateRegion(old.copy(isActive = true))
    }

    suspend fun reactivateGroup(id: Long) {
        val old = db.muscleDao().getGroupById(id) ?: return
        db.muscleDao().updateGroup(old.copy(isActive = true))
    }

    suspend fun reactivateSubgroup(id: Long) {
        val old = db.muscleDao().getSubgroupById(id) ?: return
        db.muscleDao().updateSubgroup(old.copy(isActive = true))
    }

    // --- Equipment -----------------------------------------------------------

    suspend fun allEquipment(): List<Equipment> = db.equipmentDao().getAll()

    suspend fun addCustomEquipment(nameAr: String, nameEn: String?): Long {
        val order = (db.equipmentDao().maxOrder() ?: -1) + 1
        return db.equipmentDao().insert(
            Equipment(nameAr = nameAr.trim(), nameEn = nameEn?.trim()?.ifBlank { null },
                isBuiltin = false, isCustom = true, sortOrder = order),
        )
    }

    suspend fun renameEquipment(id: Long, nameAr: String, nameEn: String?) {
        val old = db.equipmentDao().getById(id) ?: return
        db.equipmentDao().update(old.copy(nameAr = nameAr.trim(), nameEn = nameEn?.trim()?.ifBlank { null }))
    }

    /** True if deleted. False when the equipment is used by any exercise. */
    suspend fun deleteEquipmentIfUnused(id: Long): Boolean {
        if (db.equipmentDao().usageCount(id) > 0) return false
        db.equipmentDao().deleteById(id)
        return true
    }

    suspend fun equipmentUsageCount(id: Long): Int = db.equipmentDao().usageCount(id)

    // --- Stats & PRs (Phase 6) ---------------------------------------------

    private suspend fun completedSets(exerciseId: Long): List<PrEngine.CompletedSet> =
        db.statsDao().getCompletedSetsForExercise(exerciseId).map {
            PrEngine.CompletedSet(it.setId, it.sessionId, it.startedAt, it.weightKg, it.reps)
        }

    /**
     * Phase 6 (rule 1) — recompute the PR cache for one exercise from
     * the completed sets. Called after ANY set edit/delete/toggle, so
     * a corrected weight or a deleted record-breaking set can never
     * leave a phantom PR behind.
     */
    suspend fun recomputePrs(exerciseId: Long): PrEngine.PrSummary {
        val sets = completedSets(exerciseId)
        val summary = PrEngine.computePrs(sets)
        db.statsDao().deleteRecordsForExercise(exerciseId)
        val now = System.currentTimeMillis()
        summary.maxWeightKg?.let {
            db.statsDao().insertRecord(
                PersonalRecord(exerciseId = exerciseId, type = RecordType.MAX_WEIGHT, value = it,
                    weightKg = it, reps = 0, achievedAt = now),
            )
        }
        summary.est1RmKg?.let {
            db.statsDao().insertRecord(
                PersonalRecord(exerciseId = exerciseId, type = RecordType.EST_1RM, value = it,
                    weightKg = 0.0, reps = 0, achievedAt = now),
            )
        }
        summary.maxSessionVolumeKg?.let {
            db.statsDao().insertRecord(
                PersonalRecord(exerciseId = exerciseId, type = RecordType.MAX_VOLUME, value = it,
                    weightKg = 0.0, reps = 0, sessionId = summary.maxSessionVolumeSessionId, achievedAt = now),
            )
        }
        return summary
    }

    /**
     * Live PR check, called right after a set is marked completed.
     * Compares the set against the PRs BEFORE it (the set itself is
     * excluded from the baseline). Returns the new PRs, if any.
     */
    suspend fun checkNewPrs(set: GymSet, exerciseId: Long, sessionId: Long): List<PrEvent> {
        val all = completedSets(exerciseId)
        val before = all.filter { it.setId != set.id }
        val beforeSummary = PrEngine.computePrs(before)
        val events = mutableListOf<PrEvent>()
        if (PrEngine.isNewMaxWeight(set.weightKg, beforeSummary.maxWeightKg)) {
            events += PrEvent(RecordType.MAX_WEIGHT, set.weightKg, "أثقل وزن")
        }
        if (PrEngine.isNewEst1Rm(set.weightKg, set.reps, beforeSummary.est1RmKg)) {
            events += PrEvent(
                RecordType.EST_1RM,
                ProgressCalculations.estimatedOneRepMax(set.weightKg, set.reps),
                "أفضل 1RM تقديري",
            )
        }
        val sessionVolume = all.filter { it.sessionId == sessionId }.sumOf { it.weightKg * it.reps }
        if (PrEngine.isNewSessionVolume(sessionVolume, beforeSummary.maxSessionVolumeKg)) {
            events += PrEvent(RecordType.MAX_VOLUME, sessionVolume, "أعلى حجم جلسة")
        }
        if (events.isNotEmpty()) {
            // Mark the set as a PR set and refresh the cache.
            db.sessionDao().updateSet(set.copy(isPr = true))
            recomputePrs(exerciseId)
        }
        return events
    }

    suspend fun exerciseStats(exerciseId: Long): ExerciseStats? {
        val exercise = db.exerciseDao().getById(exerciseId) ?: return null
        val sets = completedSets(exerciseId)
        val summary = PrEngine.computePrs(sets)
        return ExerciseStats(
            exercise = exercise,
            prs = summary,
            progressPoints = PrEngine.progressPoints(sets),
            records = db.statsDao().getRecords(exerciseId),
        )
    }

    /** Weekly summary: sets + volume per primary muscle subgroup, completed only. */
    suspend fun weeklyMuscleSummary(weekStartMillis: Long): List<WeeklyMuscleSummary> {
        val rows = db.statsDao().weeklySetsByMuscle(weekStartMillis)
        return rows.mapNotNull { row ->
            val subgroup = db.muscleDao().getSubgroupById(row.subgroupId) ?: return@mapNotNull null
            WeeklyMuscleSummary(
                subgroupId = row.subgroupId,
                subgroupNameAr = subgroup.nameAr,
                setCount = row.setCount,
                volumeKg = row.volume,
            )
        }.sortedByDescending { it.volumeKg }
    }

    // --- Phrases (Phase 7) -------------------------------------------------

    fun allPhrasesFlow(): Flow<List<com.shidda.app.data.db.ReminderPhrase>> =
        db.reminderPhraseDao().getAllFlow()

    suspend fun addCustomPhrase(textAr: String, category: com.shidda.app.data.db.PhraseCategory): Long {
        require(textAr.isNotBlank()) { "نص العبارة مطلوب" }
        return db.reminderPhraseDao().insert(
            com.shidda.app.data.db.ReminderPhrase(
                category = category, textAr = textAr.trim(), isBuiltin = false, isEnabled = true,
            ),
        )
    }

    suspend fun updatePhrase(phrase: com.shidda.app.data.db.ReminderPhrase) =
        db.reminderPhraseDao().update(phrase)

    suspend fun togglePhraseEnabled(id: Long, enabled: Boolean) {
        val old = db.reminderPhraseDao().getById(id) ?: return
        db.reminderPhraseDao().update(old.copy(isEnabled = enabled))
    }

    /** Only custom phrases can be deleted; builtin ones can only be disabled. */
    suspend fun deleteCustomPhrase(id: Long) = db.reminderPhraseDao().deleteCustom(id)

    /** A random seeded PR phrase for the celebration dialog. */
    suspend fun randomPrPhrase(): String? {
        val phrases = db.reminderPhraseDao().getByCategory(com.shidda.app.data.db.PhraseCategory.PR)
        return phrases.randomOrNull()?.textAr
    }

    // --- Routines (Phase 3) ----------------------------------------------------

    fun routinesFlow(): Flow<List<Routine>> = db.routineDao().getAllFlow()
    suspend fun allRoutines(): List<Routine> = db.routineDao().getAll()
    suspend fun getRoutine(id: Long): Routine? = db.routineDao().getById(id)

    suspend fun createRoutine(nameAr: String, description: String = ""): Long {
        require(nameAr.isNotBlank()) { "اسم الجدول مطلوب" }
        return db.routineDao().insert(Routine(nameAr = nameAr.trim(), description = description.trim()))
    }

    suspend fun renameRoutine(id: Long, nameAr: String, description: String = "") {
        val old = db.routineDao().getById(id) ?: return
        db.routineDao().update(old.copy(nameAr = nameAr.trim(), description = description.trim(), updatedAt = System.currentTimeMillis()))
    }

    /**
     * Delete a saved template. Sessions already run from it are NOT
     * deleted: their routine link is detached first, so history stays.
     */
    suspend fun deleteRoutine(id: Long) {
        db.routineDao().detachSessionsFromRoutine(id)
        db.routineDao().deleteRoutine(id)
    }

    suspend fun routineDays(routineId: Long): List<RoutineDay> = db.routineDao().getDays(routineId)

    suspend fun addDay(routineId: Long, nameAr: String): Long {
        val order = (db.routineDao().maxDayOrder(routineId) ?: -1) + 1
        return db.routineDao().insertDay(RoutineDay(routineId = routineId, dayOrder = order, nameAr = nameAr.trim()))
    }

    suspend fun renameDay(dayId: Long, nameAr: String) {
        val old = db.routineDao().getDayById(dayId) ?: return
        db.routineDao().updateDay(old.copy(nameAr = nameAr.trim()))
    }

    suspend fun deleteDay(dayId: Long) = db.routineDao().deleteDay(dayId)

    suspend fun dayExercises(dayId: Long): List<RoutineDayExercise> = db.routineDao().getDayExercises(dayId)

    suspend fun addExerciseToDay(
        dayId: Long,
        exerciseId: Long,
        targetSets: Int? = null,
        targetRepsMin: Int? = null,
        targetRepsMax: Int? = null,
        restSeconds: Int? = null,
    ): Long {
        val position = (db.routineDao().maxPositionForDay(dayId) ?: -1) + 1
        return db.routineDao().insertDayExercise(
            RoutineDayExercise(
                routineDayId = dayId, exerciseId = exerciseId, position = position,
                targetSets = targetSets, targetRepsMin = targetRepsMin,
                targetRepsMax = targetRepsMax, restSeconds = restSeconds,
            ),
        )
    }

    suspend fun updateDayExercise(item: RoutineDayExercise) = db.routineDao().updateDayExercise(item)
    suspend fun removeExerciseFromDay(id: Long) = db.routineDao().deleteDayExercise(id)

    /** Reorder exercises inside a day; positions are rewritten 0..n. */
    suspend fun reorderDayExercises(dayId: Long, orderedIds: List<Long>) {
        val items = db.routineDao().getDayExercises(dayId)
        val byId = items.associateBy { it.id }
        orderedIds.forEachIndexed { index, id ->
            byId[id]?.let { db.routineDao().updateDayExercise(it.copy(position = index)) }
        }
    }

    suspend fun routineDetail(routineId: Long): RoutineDetail? {
        val routine = db.routineDao().getById(routineId) ?: return null
        val days = db.routineDao().getDays(routineId).map { day ->
            DayDetail(day, db.routineDao().getDayExercises(day.id))
        }
        return RoutineDetail(routine, days)
    }

    // --- Sessions (Phase 3) ------------------------------------------------------

    /**
     * Start a session from a routine day. The day's exercises are COPIED
     * into session_exercises with their snapshot names — the session
     * owns its copy from this moment on.
     */
    suspend fun startSessionFromDay(routineId: Long, dayId: Long, title: String): Long {
        val day = db.routineDao().getDayById(dayId) ?: error("اليوم غير موجود")
        val items = db.routineDao().getDayExercises(dayId)
        val sessionId = db.sessionDao().insertSession(
            WorkoutSession(
                routineId = routineId, routineDayId = dayId,
                title = title.ifBlank { day.nameAr }, source = SessionSource.ROUTINE,
            ),
        )
        items.forEachIndexed { index, item ->
            val exercise = db.exerciseDao().getById(item.exerciseId) ?: return@forEachIndexed
            val sessionExerciseId = db.sessionDao().insertSessionExercise(
                SessionExercise(
                    sessionId = sessionId, exerciseId = item.exerciseId,
                    position = index, restSecondsOverride = item.restSeconds,
                    snapshotNameAr = exercise.nameAr,
                ),
            )
            // Pre-create the target number of empty sets against the real
            // session exercise, so the session screen can be filled in
            // directly (Phase 4 refines set logging).
            val sets = item.targetSets ?: 3
            repeat(sets) { n ->
                db.sessionDao().insertSet(
                    GymSet(sessionExerciseId = sessionExerciseId, setNumber = n + 1),
                )
            }
        }
        return sessionId
    }

    suspend fun startFreeSession(title: String): Long =
        db.sessionDao().insertSession(
            WorkoutSession(title = title.ifBlank { "جلسة حرة" }, source = SessionSource.FREE),
        )

    suspend fun getSession(id: Long): WorkoutSession? = db.sessionDao().getSessionById(id)

    /** Phase 9 — recent sessions for the Home screen (last workout card). */
    suspend fun recentSessions(limit: Int = 20): List<WorkoutSession> =
        db.sessionDao().getRecentSessions(limit)

    /** Phase 4 (point 3) — resume the unfinished session on launch. */
    suspend fun getActiveSession(): WorkoutSession? = db.sessionDao().getActiveSession()

    /**
     * Phase 4 — last completed performance for one exercise: the most
     * recent completed session's sets, shown beside the input fields.
     * Returns null when the exercise was never done before.
     */
    suspend fun lastPerformance(exerciseId: Long): LastPerformance? {
        val lastExercise = db.sessionDao().getLastSessionExercise(exerciseId) ?: return null
        val session = db.sessionDao().getSessionById(lastExercise.sessionId) ?: return null
        val sets = db.sessionDao().getSetsForSessionExercise(lastExercise.id)
            .filter { it.weightKg > 0 || it.reps > 0 }
        if (sets.isEmpty()) return null
        return LastPerformance(sessionTitle = session.title, startedAt = session.startedAt, sets = sets)
    }

    /** Copy the last completed session's sets into this session exercise. */
    suspend fun copyLastSessionSets(sessionExerciseId: Long, exerciseId: Long): Int {
        val last = lastPerformance(exerciseId) ?: return 0
        val existing = db.sessionDao().getSetsForSessionExercise(sessionExerciseId)
        var nextNumber = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
        var copied = 0
        for (set in last.sets) {
            db.sessionDao().insertSet(
                GymSet(
                    sessionExerciseId = sessionExerciseId, setNumber = nextNumber++,
                    weightKg = set.weightKg, reps = set.reps, rpe = set.rpe, rir = set.rir,
                ),
            )
            copied++
        }
        return copied
    }

    /** Copy the previous set in this exercise (same session). */
    suspend fun copyPreviousSet(sessionExerciseId: Long): Long? {
        val existing = db.sessionDao().getSetsForSessionExercise(sessionExerciseId)
        val last = existing.maxByOrNull { it.setNumber } ?: return null
        if (last.weightKg <= 0 && last.reps <= 0) return null
        return db.sessionDao().insertSet(
            GymSet(
                sessionExerciseId = sessionExerciseId,
                setNumber = last.setNumber + 1,
                weightKg = last.weightKg, reps = last.reps, rpe = last.rpe, rir = last.rir,
            ),
        )
    }

    suspend fun sessionExercises(sessionId: Long): List<SessionExercise> =
        db.sessionDao().getSessionExercises(sessionId)

    suspend fun sessionSets(sessionExerciseId: Long): List<GymSet> =
        db.sessionDao().getSetsForSessionExercise(sessionExerciseId)

    suspend fun addExerciseToSession(sessionId: Long, exerciseId: Long): Long {
        val exercise = db.exerciseDao().getById(exerciseId) ?: error("التمرين غير موجود")
        val position = (db.sessionDao().maxPositionForSession(sessionId) ?: -1) + 1
        return db.sessionDao().insertSessionExercise(
            SessionExercise(
                sessionId = sessionId, exerciseId = exerciseId,
                position = position, snapshotNameAr = exercise.nameAr,
            ),
        )
    }

    /** Remove an exercise from THIS session only — the routine is untouched. */
    suspend fun removeExerciseFromSession(sessionExerciseId: Long) =
        db.sessionDao().deleteSessionExercise(sessionExerciseId)

    suspend fun reorderSessionExercises(sessionId: Long, orderedIds: List<Long>) {
        val items = db.sessionDao().getSessionExercises(sessionId)
        val byId = items.associateBy { it.id }
        orderedIds.forEachIndexed { index, id ->
            byId[id]?.let { db.sessionDao().updateSessionExercise(it.copy(position = index)) }
        }
    }

    suspend fun addSet(sessionExerciseId: Long, weightKg: Double = 0.0, reps: Int = 0): Long {
        val existing = db.sessionDao().getSetsForSessionExercise(sessionExerciseId)
        return db.sessionDao().insertSet(
            GymSet(
                sessionExerciseId = sessionExerciseId,
                setNumber = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1,
                weightKg = weightKg, reps = reps,
            ),
        )
    }

    suspend fun updateSet(set: GymSet) = db.sessionDao().updateSet(set)
    suspend fun deleteSet(setId: Long) = db.sessionDao().deleteSet(setId)

    /** Finish a session: stamp end time, duration and total volume. */
    suspend fun finishSession(sessionId: Long): WorkoutSession? {
        val session = db.sessionDao().getSessionById(sessionId) ?: return null
        val exercises = db.sessionDao().getSessionExercises(sessionId)
        var volume = 0.0
        for (exercise in exercises) {
            val sets = db.sessionDao().getSetsForSessionExercise(exercise.id)
            volume += sets.filter { it.isCompleted }.sumOf { it.weightKg * it.reps }
        }
        val endedAt = System.currentTimeMillis()
        val finished = session.copy(
            endedAt = endedAt,
            durationSeconds = (endedAt - session.startedAt) / 1000,
            totalVolume = volume,
            isCompleted = true,
        )
        db.sessionDao().updateSession(finished)
        return finished
    }

    suspend fun sessionSummary(sessionId: Long): SessionSummary? {
        val session = db.sessionDao().getSessionById(sessionId) ?: return null
        val exercises = db.sessionDao().getSessionExercises(sessionId).map { exercise ->
            val sets = db.sessionDao().getSetsForSessionExercise(exercise.id)
            SessionExerciseSummary(exercise, sets)
        }
        return SessionSummary(session, exercises)
    }

    /**
     * Phase 3 (point 2) — save a free session as a new routine.
     * Exercises are copied in session order. target_sets defaults to
     * the number of sets actually executed; target reps default to the
     * min..max reps logged. A day named "اليوم الأول" is created.
     * Returns the new routine id.
     */
    suspend fun saveSessionAsRoutine(sessionId: Long, routineName: String): Long {
        require(routineName.isNotBlank()) { "اسم الجدول مطلوب" }
        val summary = sessionSummary(sessionId) ?: error("الجلسة غير موجودة")
        val routineId = createRoutine(routineName)
        val dayId = addDay(routineId, "اليوم الأول")
        summary.exercises.forEachIndexed { index, item ->
            val completed = item.sets.count { it.isCompleted }
            val all = item.sets.size
            val executed = if (completed > 0) completed else all
            val reps = item.sets.filter { it.isCompleted }.map { it.reps }.filter { it > 0 }
            val range = com.shidda.app.domain.RoutineBuilding.targetRepsRange(reps)
            db.routineDao().insertDayExercise(
                RoutineDayExercise(
                    routineDayId = dayId,
                    exerciseId = item.sessionExercise.exerciseId,
                    position = index,
                    targetSets = com.shidda.app.domain.RoutineBuilding.targetSetsFor(executed),
                    targetRepsMin = range?.first,
                    targetRepsMax = range?.second,
                ),
            )
        }
        return routineId
    }

    /**
     * Explicit "save session changes back to the routine" (Phase 3 rule):
     * nothing in a session ever updates its routine automatically —
     * this is the ONLY path that writes session order/sets back.
     */
    suspend fun applySessionToRoutine(sessionId: Long) {
        val session = db.sessionDao().getSessionById(sessionId) ?: return
        val dayId = session.routineDayId ?: return
        val exercises = db.sessionDao().getSessionExercises(sessionId)
        // Replace the day's exercises with the session's current order.
        db.routineDao().getDayExercises(dayId).forEach { db.routineDao().deleteDayExercise(it.id) }
        exercises.forEachIndexed { index, item ->
            val sets = db.sessionDao().getSetsForSessionExercise(item.id)
            val executed = sets.count { it.isCompleted }.takeIf { it > 0 } ?: sets.size
            db.routineDao().insertDayExercise(
                RoutineDayExercise(
                    routineDayId = dayId, exerciseId = item.exerciseId, position = index,
                    targetSets = com.shidda.app.domain.RoutineBuilding.targetSetsFor(executed),
                    restSeconds = item.restSecondsOverride,
                ),
            )
        }
        db.routineDao().getById(session.routineId ?: return)?.let {
            db.routineDao().update(it.copy(updatedAt = System.currentTimeMillis()))
        }
    }
}

data class RoutineDetail(
    val routine: Routine,
    val days: List<DayDetail>,
)

data class DayDetail(
    val day: RoutineDay,
    val exercises: List<RoutineDayExercise>,
)

data class SessionSummary(
    val session: WorkoutSession,
    val exercises: List<SessionExerciseSummary>,
)

data class SessionExerciseSummary(
    val sessionExercise: SessionExercise,
    val sets: List<GymSet>,
)

/** One new PR detected live in a session. */
data class PrEvent(
    val type: RecordType,
    val valueKg: Double,
    val labelAr: String,
)

data class ExerciseStats(
    val exercise: com.shidda.app.data.db.Exercise,
    val prs: PrEngine.PrSummary,
    val progressPoints: List<PrEngine.ProgressPoint>,
    val records: List<PersonalRecord>,
)

data class WeeklyMuscleSummary(
    val subgroupId: Long,
    val subgroupNameAr: String,
    val setCount: Int,
    val volumeKg: Double,
)

data class LastPerformance(
    val sessionTitle: String,
    val startedAt: Long,
    val sets: List<GymSet>,
) {
    /** "60×10، 62.5×8" — shown beside the input fields. */
    fun summaryText(): String = sets.joinToString("، ") { set ->
        val weight = if (set.weightKg % 1.0 == 0.0) set.weightKg.toInt().toString() else set.weightKg.toString()
        "$weight×${set.reps}"
    }
}

data class ExerciseDetail(
    val exercise: Exercise,
    val primaryMuscles: List<MuscleSubgroup>,
    val secondaryMuscles: List<MuscleSubgroup>,
    val equipment: List<Equipment>,
)

data class ExerciseEditorData(
    val exercise: Exercise,
    val primaryIds: Set<Long>,
    val secondaryIds: Set<Long>,
    val equipmentIds: Set<Long>,
)

data class MuscleTree(
    val regions: List<MuscleRegion>,
    val groups: List<MuscleGroup>,
    val subgroups: List<MuscleSubgroup>,
) {
    fun groupsFor(regionId: Long): List<MuscleGroup> = groups.filter { it.regionId == regionId }
    fun subgroupsFor(groupId: Long): List<MuscleSubgroup> = subgroups.filter { it.groupId == groupId }
}
