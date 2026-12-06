package com.shidda.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

// Phase 1 DAOs. The archiving rule lives here, not only in the UI:
// there is deliberately NO delete method for Exercise — archiving is
// the only way to remove one from future selection.

@Dao
interface MuscleDao {
    @Query("SELECT * FROM muscle_regions WHERE isActive = 1 ORDER BY sortOrder")
    suspend fun getActiveRegions(): List<MuscleRegion>

    @Query("SELECT * FROM muscle_groups WHERE regionId = :regionId AND isActive = 1 ORDER BY sortOrder")
    suspend fun getGroupsForRegion(regionId: Long): List<MuscleGroup>

    @Query("SELECT * FROM muscle_subgroups WHERE groupId = :groupId AND isActive = 1 ORDER BY sortOrder")
    suspend fun getSubgroupsForGroup(groupId: Long): List<MuscleSubgroup>

    // Phase 2 — management screen needs the whole tree, including
    // deactivated nodes (shown greyed out, never hard-deleted).
    @Query("SELECT * FROM muscle_regions ORDER BY sortOrder")
    suspend fun getAllRegions(): List<MuscleRegion>

    @Query("SELECT * FROM muscle_groups ORDER BY sortOrder")
    suspend fun getAllGroups(): List<MuscleGroup>

    @Query("SELECT * FROM muscle_subgroups ORDER BY sortOrder")
    suspend fun getAllSubgroups(): List<MuscleSubgroup>

    @Query("SELECT * FROM muscle_regions WHERE id = :id")
    suspend fun getRegionById(id: Long): MuscleRegion?

    @Query("SELECT * FROM muscle_groups WHERE id = :id")
    suspend fun getGroupById(id: Long): MuscleGroup?

    @Query("SELECT * FROM muscle_subgroups WHERE id = :id")
    suspend fun getSubgroupById(id: Long): MuscleSubgroup?

    @Query("SELECT * FROM muscle_subgroups WHERE id IN (:ids)")
    suspend fun getSubgroupsByIds(ids: List<Long>): List<MuscleSubgroup>

    @Query("SELECT MAX(sortOrder) FROM muscle_regions")
    suspend fun maxRegionOrder(): Int?

    @Query("SELECT MAX(sortOrder) FROM muscle_groups WHERE regionId = :regionId")
    suspend fun maxGroupOrder(regionId: Long): Int?

    @Query("SELECT MAX(sortOrder) FROM muscle_subgroups WHERE groupId = :groupId")
    suspend fun maxSubgroupOrder(groupId: Long): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRegions(items: List<MuscleRegion>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(items: List<MuscleGroup>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubgroups(items: List<MuscleSubgroup>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRegion(item: MuscleRegion): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(item: MuscleGroup): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubgroup(item: MuscleSubgroup): Long

    @Update suspend fun updateRegion(item: MuscleRegion)
    @Update suspend fun updateGroup(item: MuscleGroup)
    @Update suspend fun updateSubgroup(item: MuscleSubgroup)

    // Safe delete for custom taxonomy only: built-ins are never deleted,
    // only deactivated (isActive = 0). Linked exercises keep their rows.
    @Query("UPDATE muscle_regions SET isActive = 0 WHERE id = :id")
    suspend fun deactivateRegion(id: Long)

    @Query("UPDATE muscle_groups SET isActive = 0 WHERE id = :id")
    suspend fun deactivateGroup(id: Long)

    @Query("UPDATE muscle_subgroups SET isActive = 0 WHERE id = :id")
    suspend fun deactivateSubgroup(id: Long)

    @Query("SELECT COUNT(*) FROM muscle_regions")
    suspend fun regionCount(): Int
}

@Dao
interface EquipmentDao {
    @Query("SELECT * FROM equipment ORDER BY sortOrder")
    suspend fun getAll(): List<Equipment>

    @Query("SELECT * FROM equipment WHERE id = :id")
    suspend fun getById(id: Long): Equipment?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Equipment>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: Equipment): Long

    @Update suspend fun update(item: Equipment)

    @Query("SELECT COUNT(*) FROM equipment")
    suspend fun count(): Int

    @Query("SELECT MAX(sortOrder) FROM equipment")
    suspend fun maxOrder(): Int?

    /** How many exercises use this equipment — delete is refused when > 0. */
    @Query("SELECT COUNT(*) FROM exercise_equipment WHERE equipmentId = :id")
    suspend fun usageCount(id: Long): Int

    @Query("DELETE FROM equipment WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ExerciseDao {
    /** Future selection only — archived exercises never appear here. */
    @Query("SELECT * FROM exercises WHERE status = 'ACTIVE' ORDER BY nameAr")
    suspend fun getActiveExercises(): List<Exercise>

    @Query("SELECT * FROM exercises WHERE status = 'ACTIVE' ORDER BY nameAr")
    fun getActiveFlow(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercises WHERE status = 'ARCHIVED' ORDER BY nameAr")
    fun getArchivedFlow(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercises ORDER BY nameAr")
    suspend fun getAllExercises(): List<Exercise>

    /** History / stats queries use this one: no status filter. */
    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getById(id: Long): Exercise?

    @Query("SELECT * FROM exercises WHERE status = 'ACTIVE' AND nameAr LIKE '%' || :query || '%' ORDER BY nameAr")
    suspend fun searchActive(query: String): List<Exercise>

    @Query("SELECT * FROM exercises WHERE nameAr LIKE '%' || :query || '%' ORDER BY nameAr")
    suspend fun searchAll(query: String): List<Exercise>

    /** Exercises whose primary OR secondary muscles include this subgroup. */
    @Query(
        """
        SELECT * FROM exercises WHERE id IN (
            SELECT exerciseId FROM exercise_primary_muscles WHERE subgroupId = :subgroupId
            UNION
            SELECT exerciseId FROM exercise_secondary_muscles WHERE subgroupId = :subgroupId
        ) ORDER BY nameAr
        """,
    )
    suspend fun getBySubgroup(subgroupId: Long): List<Exercise>

    @Query(
        """
        SELECT * FROM exercises WHERE id IN (
            SELECT exerciseId FROM exercise_equipment WHERE equipmentId = :equipmentId
        ) ORDER BY nameAr
        """,
    )
    suspend fun getByEquipment(equipmentId: Long): List<Exercise>

    @Query(
        """
        SELECT sg.* FROM muscle_subgroups sg
        JOIN exercise_primary_muscles epm ON epm.subgroupId = sg.id
        WHERE epm.exerciseId = :exerciseId ORDER BY sg.sortOrder
        """,
    )
    suspend fun getPrimarySubgroups(exerciseId: Long): List<MuscleSubgroup>

    @Query(
        """
        SELECT sg.* FROM muscle_subgroups sg
        JOIN exercise_secondary_muscles esm ON esm.subgroupId = sg.id
        WHERE esm.exerciseId = :exerciseId ORDER BY sg.sortOrder
        """,
    )
    suspend fun getSecondarySubgroups(exerciseId: Long): List<MuscleSubgroup>

    @Query(
        """
        SELECT eq.* FROM equipment eq
        JOIN exercise_equipment ee ON ee.equipmentId = eq.id
        WHERE ee.exerciseId = :exerciseId ORDER BY eq.sortOrder
        """,
    )
    suspend fun getEquipmentForExercise(exerciseId: Long): List<Equipment>

    @Query("SELECT subgroupId FROM exercise_primary_muscles WHERE exerciseId = :exerciseId")
    suspend fun getPrimarySubgroupIds(exerciseId: Long): List<Long>

    @Query("SELECT subgroupId FROM exercise_secondary_muscles WHERE exerciseId = :exerciseId")
    suspend fun getSecondarySubgroupIds(exerciseId: Long): List<Long>

    @Query("SELECT equipmentId FROM exercise_equipment WHERE exerciseId = :exerciseId")
    suspend fun getEquipmentIds(exerciseId: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exercise: Exercise): Long

    @Update suspend fun update(exercise: Exercise)

    /** THE archiving operation. There is no @Delete for Exercise. */
    @Query("UPDATE exercises SET status = 'ARCHIVED', updatedAt = :now WHERE id = :id")
    suspend fun archive(id: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE exercises SET status = 'ACTIVE', updatedAt = :now WHERE id = :id")
    suspend fun restore(id: Long, now: Long = System.currentTimeMillis())

    @Query("SELECT * FROM exercises WHERE status = 'ARCHIVED' ORDER BY nameAr")
    suspend fun getArchived(): List<Exercise>

    @Transaction
    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getWithMuscles(id: Long): ExerciseWithMuscles?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setPrimaryMuscles(items: List<ExercisePrimaryMuscle>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setSecondaryMuscles(items: List<ExerciseSecondaryMuscle>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setEquipment(items: List<ExerciseEquipment>)

    @Query("DELETE FROM exercise_primary_muscles WHERE exerciseId = :exerciseId")
    suspend fun clearPrimaryMuscles(exerciseId: Long)

    @Query("DELETE FROM exercise_secondary_muscles WHERE exerciseId = :exerciseId")
    suspend fun clearSecondaryMuscles(exerciseId: Long)

    @Query("DELETE FROM exercise_equipment WHERE exerciseId = :exerciseId")
    suspend fun clearEquipment(exerciseId: Long)
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY updatedAt DESC")
    suspend fun getAll(): List<Routine>

    @Query("SELECT * FROM routines ORDER BY updatedAt DESC")
    fun getAllFlow(): Flow<List<Routine>>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getById(id: Long): Routine?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(routine: Routine): Long

    @Update suspend fun update(routine: Routine)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDay(day: RoutineDay): Long

    @Update suspend fun updateDay(day: RoutineDay)

    @Query("SELECT * FROM routine_days WHERE id = :id")
    suspend fun getDayById(id: Long): RoutineDay?

    @Query("DELETE FROM routine_days WHERE id = :id")
    suspend fun deleteDay(id: Long)

    @Query("SELECT MAX(dayOrder) FROM routine_days WHERE routineId = :routineId")
    suspend fun maxDayOrder(routineId: Long): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDayExercise(item: RoutineDayExercise): Long

    @Update suspend fun updateDayExercise(item: RoutineDayExercise)

    @Query("DELETE FROM routine_day_exercises WHERE id = :id")
    suspend fun deleteDayExercise(id: Long)

    @Query("SELECT MAX(position) FROM routine_day_exercises WHERE routineDayId = :dayId")
    suspend fun maxPositionForDay(dayId: Long): Int?

    @Query("SELECT * FROM routine_days WHERE routineId = :routineId ORDER BY dayOrder")
    suspend fun getDays(routineId: Long): List<RoutineDay>

    @Query("SELECT * FROM routine_day_exercises WHERE routineDayId = :dayId ORDER BY position")
    suspend fun getDayExercises(dayId: Long): List<RoutineDayExercise>

    @Transaction
    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getWithDays(id: Long): RoutineWithDays?

    @Query("SELECT COUNT(*) FROM sessions WHERE routineId = :routineId")
    suspend fun sessionCountForRoutine(routineId: Long): Int

    @Query("UPDATE sessions SET routineId = NULL, routineDayId = NULL WHERE routineId = :routineId")
    suspend fun detachSessionsFromRoutine(routineId: Long)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutine(id: Long)
}

@Dao
interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSession): Long

    @Update suspend fun updateSession(session: WorkoutSession)

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getSessionById(id: Long): WorkoutSession?

    /** Phase 4 (point 3) — the unfinished session to resume on launch. */
    @Query("SELECT * FROM sessions WHERE isCompleted = 0 ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveSession(): WorkoutSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionExercise(item: SessionExercise): Long

    @Update suspend fun updateSessionExercise(item: SessionExercise)

    @Query("SELECT * FROM session_exercises WHERE sessionId = :sessionId ORDER BY position")
    suspend fun getSessionExercises(sessionId: Long): List<SessionExercise>

    @Query("SELECT * FROM session_exercises WHERE id = :id")
    suspend fun getSessionExerciseById(id: Long): SessionExercise?

    @Query("DELETE FROM session_exercises WHERE id = :id")
    suspend fun deleteSessionExercise(id: Long)

    @Query("SELECT MAX(position) FROM session_exercises WHERE sessionId = :sessionId")
    suspend fun maxPositionForSession(sessionId: Long): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSet(set: GymSet): Long

    @Update suspend fun updateSet(set: GymSet)

    @Query("DELETE FROM sets WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query("SELECT * FROM sets WHERE sessionExerciseId = :sessionExerciseId ORDER BY setNumber")
    suspend fun getSetsForSessionExercise(sessionExerciseId: Long): List<GymSet>

    @Query("SELECT COUNT(*) FROM sets WHERE sessionExerciseId = :sessionExerciseId AND isCompleted = 1")
    suspend fun completedSetCount(sessionExerciseId: Long): Int

    @Query("SELECT COUNT(*) FROM sets WHERE sessionExerciseId = :sessionExerciseId")
    suspend fun setCount(sessionExerciseId: Long): Int

    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getSessionWithExercises(id: Long): SessionWithExercises?

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC LIMIT :limit")
    suspend fun getRecentSessions(limit: Int = 20): List<WorkoutSession>

    /** Last session's sets for one exercise — shown beside the input fields. */
    @Query(
        """
        SELECT s.* FROM sets s
        JOIN session_exercises se ON se.id = s.sessionExerciseId
        JOIN sessions sess ON sess.id = se.sessionId
        WHERE se.exerciseId = :exerciseId AND sess.isCompleted = 1
        ORDER BY sess.startedAt DESC, s.setNumber ASC
        LIMIT :limit
        """,
    )
    suspend fun getLastSetsForExercise(exerciseId: Long, limit: Int = 10): List<GymSet>

    /** Previous performance (weight x reps) for the copy-previous button. */
    @Query(
        """
        SELECT se.* FROM session_exercises se
        JOIN sessions sess ON sess.id = se.sessionId
        WHERE se.exerciseId = :exerciseId AND sess.isCompleted = 1
        ORDER BY sess.startedAt DESC LIMIT 1
        """,
    )
    suspend fun getLastSessionExercise(exerciseId: Long): SessionExercise?
}

@Dao
interface StatsDao {
    @Query("SELECT MAX(weightKg) FROM sets s JOIN session_exercises se ON se.id = s.sessionExerciseId WHERE se.exerciseId = :exerciseId AND s.isCompleted = 1")
    suspend fun maxWeight(exerciseId: Long): Double?

    @Query("SELECT SUM(weightKg * reps) FROM sets s JOIN session_exercises se ON se.id = s.sessionExerciseId JOIN sessions sess ON sess.id = se.sessionId WHERE se.exerciseId = :exerciseId AND s.isCompleted = 1")
    suspend fun totalVolumeForExercise(exerciseId: Long): Double?

    /** Weekly volume per primary muscle subgroup — Phase 7 chart source. */
    @Query(
        """
        SELECT epm.subgroupId AS subgroupId, SUM(s.weightKg * s.reps) AS volume
        FROM sets s
        JOIN session_exercises se ON se.id = s.sessionExerciseId
        JOIN sessions sess ON sess.id = se.sessionId
        JOIN exercise_primary_muscles epm ON epm.exerciseId = se.exerciseId
        WHERE sess.startedAt >= :weekStart AND s.isCompleted = 1
        GROUP BY epm.subgroupId
        """,
    )
    suspend fun weeklyVolumeByMuscle(weekStart: Long): List<WeeklyMuscleVolume>

    @Query("SELECT * FROM personal_records WHERE exerciseId = :exerciseId ORDER BY achievedAt DESC")
    suspend fun getRecords(exerciseId: Long): List<PersonalRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: PersonalRecord): Long

    /** Phase 6 (rule 1) — wipe the PR cache for one exercise; the
     * repository rebuilds it from the completed sets. */
    @Query("DELETE FROM personal_records WHERE exerciseId = :exerciseId")
    suspend fun deleteRecordsForExercise(exerciseId: Long)

    /**
     * Phase 6 — ALL completed sets for one exercise, with their
     * session time. The PR engine's only input (rule 2: completed only).
     */
    @Query(
        """
        SELECT s.id AS setId, se.sessionId AS sessionId, sess.startedAt AS startedAt,
               s.weightKg AS weightKg, s.reps AS reps
        FROM sets s
        JOIN session_exercises se ON se.id = s.sessionExerciseId
        JOIN sessions sess ON sess.id = se.sessionId
        WHERE se.exerciseId = :exerciseId AND s.isCompleted = 1
        ORDER BY sess.startedAt ASC, s.setNumber ASC
        """,
    )
    suspend fun getCompletedSetsForExercise(exerciseId: Long): List<CompletedSetRow>

    /** Weekly volume + set count per primary muscle subgroup (completed only). */
    @Query(
        """
        SELECT epm.subgroupId AS subgroupId, COUNT(*) AS setCount,
               SUM(s.weightKg * s.reps) AS volume
        FROM sets s
        JOIN session_exercises se ON se.id = s.sessionExerciseId
        JOIN sessions sess ON sess.id = se.sessionId
        JOIN exercise_primary_muscles epm ON epm.exerciseId = se.exerciseId
        WHERE sess.startedAt >= :weekStart AND s.isCompleted = 1
        GROUP BY epm.subgroupId
        """,
    )
    suspend fun weeklySetsByMuscle(weekStart: Long): List<WeeklyMuscleSets>
}

data class CompletedSetRow(
    val setId: Long,
    val sessionId: Long,
    val startedAt: Long,
    val weightKg: Double,
    val reps: Int,
)

data class WeeklyMuscleSets(val subgroupId: Long, val setCount: Int, val volume: Double)

data class WeeklyMuscleVolume(val subgroupId: Long, val volume: Double)

@Dao
interface ReminderPhraseDao {
    @Query("SELECT * FROM reminder_phrases ORDER BY category, id")
    fun getAllFlow(): kotlinx.coroutines.flow.Flow<List<ReminderPhrase>>

    @Query("SELECT * FROM reminder_phrases WHERE id = :id")
    suspend fun getById(id: Long): ReminderPhrase?

    @Query("SELECT * FROM reminder_phrases WHERE isEnabled = 1 ORDER BY category, id")
    suspend fun getEnabled(): List<ReminderPhrase>

    @Query("SELECT * FROM reminder_phrases WHERE category = :category AND isEnabled = 1 ORDER BY id")
    suspend fun getByCategory(category: PhraseCategory): List<ReminderPhrase>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ReminderPhrase>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ReminderPhrase): Long

    @Update suspend fun update(item: ReminderPhrase)

    @Query("DELETE FROM reminder_phrases WHERE id = :id AND isBuiltin = 0")
    suspend fun deleteCustom(id: Long)

    @Query("SELECT COUNT(*) FROM reminder_phrases")
    suspend fun count(): Int
}
