package com.shidda.app.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

// ---------------------------------------------------------------------------
// Phase 1 — Room entities. Database version 1.
// Rules enforced by the schema itself:
//  * No hard delete of an Exercise that has history: Exercise.status is
//    ACTIVE / ARCHIVED only, and every FK to exercises is NO_ACTION.
//  * History tables (sessions / session_exercises / sets) CASCADE only
//    from their own parent session, never from the exercise library.
//  * session_exercises.snapshotNameAr freezes the exercise name at the
//    time of the workout, so a later rename never rewrites history.
// ---------------------------------------------------------------------------

enum class ExerciseStatus { ACTIVE, ARCHIVED }
enum class SessionSource { ROUTINE, FREE }
enum class RecordType { MAX_WEIGHT, MAX_VOLUME, EST_1RM }
enum class PhraseCategory { ISLAMIC, MOTIVATIONAL, PR, SESSION_END, COMEBACK, QUOTE }

// --- 3-level muscle tree ---------------------------------------------------

@Entity(tableName = "muscle_regions")
data class MuscleRegion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameAr: String,
    val nameEn: String? = null,
    val sortOrder: Int = 0,
    val isCustom: Boolean = false,
    val isActive: Boolean = true,
)

@Entity(
    tableName = "muscle_groups",
    foreignKeys = [ForeignKey(
        entity = MuscleRegion::class,
        parentColumns = ["id"],
        childColumns = ["regionId"],
        onDelete = ForeignKey.NO_ACTION,
        onUpdate = ForeignKey.CASCADE,
    )],
    indices = [Index("regionId")],
)
data class MuscleGroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val regionId: Long,
    val nameAr: String,
    val nameEn: String? = null,
    val sortOrder: Int = 0,
    val isCustom: Boolean = false,
    val isActive: Boolean = true,
)

@Entity(
    tableName = "muscle_subgroups",
    foreignKeys = [ForeignKey(
        entity = MuscleGroup::class,
        parentColumns = ["id"],
        childColumns = ["groupId"],
        onDelete = ForeignKey.NO_ACTION,
        onUpdate = ForeignKey.CASCADE,
    )],
    indices = [Index("groupId")],
)
data class MuscleSubgroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val nameAr: String,
    val nameEn: String? = null,
    /** Comma-separated Arabic / English synonyms, for search. */
    val synonymsAr: String? = null,
    val synonymsEn: String? = null,
    val sortOrder: Int = 0,
    val isCustom: Boolean = false,
    val isActive: Boolean = true,
)

// --- Equipment ---------------------------------------------------------------

@Entity(tableName = "equipment")
data class Equipment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameAr: String,
    val nameEn: String? = null,
    val isBuiltin: Boolean = true,
    val isCustom: Boolean = false,
    val sortOrder: Int = 0,
)

// --- Exercise library --------------------------------------------------------

@Entity(tableName = "exercises")
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameAr: String,
    /** Local file path of the optional photo (app-private storage). */
    val imagePath: String? = null,
    val notes: String = "",
    val status: ExerciseStatus = ExerciseStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "exercise_primary_muscles",
    primaryKeys = ["exerciseId", "subgroupId"],
    foreignKeys = [
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = MuscleSubgroup::class, parentColumns = ["id"], childColumns = ["subgroupId"], onDelete = ForeignKey.NO_ACTION),
    ],
    indices = [Index("subgroupId")],
)
data class ExercisePrimaryMuscle(
    val exerciseId: Long,
    val subgroupId: Long,
)

@Entity(
    tableName = "exercise_secondary_muscles",
    primaryKeys = ["exerciseId", "subgroupId"],
    foreignKeys = [
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = MuscleSubgroup::class, parentColumns = ["id"], childColumns = ["subgroupId"], onDelete = ForeignKey.NO_ACTION),
    ],
    indices = [Index("subgroupId")],
)
data class ExerciseSecondaryMuscle(
    val exerciseId: Long,
    val subgroupId: Long,
)

@Entity(
    tableName = "exercise_equipment",
    primaryKeys = ["exerciseId", "equipmentId"],
    foreignKeys = [
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Equipment::class, parentColumns = ["id"], childColumns = ["equipmentId"], onDelete = ForeignKey.NO_ACTION),
    ],
    indices = [Index("equipmentId")],
)
data class ExerciseEquipment(
    val exerciseId: Long,
    val equipmentId: Long,
)

// --- Routines (saved templates) ----------------------------------------------

@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameAr: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "routine_days",
    foreignKeys = [ForeignKey(entity = Routine::class, parentColumns = ["id"], childColumns = ["routineId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("routineId")],
)
data class RoutineDay(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val dayOrder: Int = 0,
    val nameAr: String,
)

@Entity(
    tableName = "routine_day_exercises",
    foreignKeys = [
        ForeignKey(entity = RoutineDay::class, parentColumns = ["id"], childColumns = ["routineDayId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.NO_ACTION),
    ],
    indices = [Index("routineDayId"), Index("exerciseId")],
)
data class RoutineDayExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineDayId: Long,
    val exerciseId: Long,
    val position: Int = 0,
    val targetSets: Int? = null,
    val targetRepsMin: Int? = null,
    val targetRepsMax: Int? = null,
    val restSeconds: Int? = null,
    val notes: String = "",
)

// --- Sessions (actual executed workouts) --------------------------------------

@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(entity = Routine::class, parentColumns = ["id"], childColumns = ["routineId"], onDelete = ForeignKey.NO_ACTION),
        ForeignKey(entity = RoutineDay::class, parentColumns = ["id"], childColumns = ["routineDayId"], onDelete = ForeignKey.NO_ACTION),
    ],
    indices = [Index("routineId"), Index("startedAt")],
)
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long? = null,
    val routineDayId: Long? = null,
    val title: String = "",
    val source: SessionSource = SessionSource.FREE,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
    val durationSeconds: Long = 0,
    val totalVolume: Double = 0.0,
    val notes: String = "",
    val isCompleted: Boolean = false,
)

@Entity(
    tableName = "session_exercises",
    foreignKeys = [
        ForeignKey(entity = WorkoutSession::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.NO_ACTION),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SessionExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val position: Int = 0,
    val restSecondsOverride: Int? = null,
    /** Exercise name frozen at workout time — history never rewrites. */
    val snapshotNameAr: String,
    val notes: String = "",
)

/**
 * One executed set. Weight and reps are independent per set — the user
 * is never forced to keep the same weight/reps across sets.
 * RPE (1..10) and RIR (0..10) are both optional and independent.
 * Hint shown in the UI only: RPE 10 ≈ RIR 0, RPE 9 ≈ RIR 1, RPE 8 ≈ RIR 2.
 */
@Entity(
    tableName = "sets",
    foreignKeys = [ForeignKey(entity = SessionExercise::class, parentColumns = ["id"], childColumns = ["sessionExerciseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionExerciseId")],
)
data class GymSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionExerciseId: Long,
    val setNumber: Int = 1,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val rpe: Int? = null,
    val rir: Int? = null,
    val isCompleted: Boolean = false,
    val isPr: Boolean = false,
    val completedAt: Long? = null,
)

// --- Personal records (computed cache; sets are the source of truth) ----------

@Entity(
    tableName = "personal_records",
    foreignKeys = [ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.NO_ACTION)],
    indices = [Index("exerciseId"), Index("achievedAt")],
)
data class PersonalRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: Long,
    val type: RecordType,
    val value: Double,
    val weightKg: Double,
    val reps: Int,
    val sessionId: Long? = null,
    val setId: Long? = null,
    val achievedAt: Long = System.currentTimeMillis(),
)

// --- Motivational / Islamic reminders ------------------------------------------

@Entity(tableName = "reminder_phrases")
data class ReminderPhrase(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: PhraseCategory,
    val textAr: String,
    val isBuiltin: Boolean = true,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

// --- Relations used by DAOs -----------------------------------------------------

data class ExerciseWithMuscles(
    @Embedded val exercise: Exercise,
    @Relation(
        parentColumn = "id",
        entityColumn = "exerciseId",
        entity = ExercisePrimaryMuscle::class,
    )
    val primaryLinks: List<ExercisePrimaryMuscle> = emptyList(),
    @Relation(
        parentColumn = "id",
        entityColumn = "exerciseId",
        entity = ExerciseSecondaryMuscle::class,
    )
    val secondaryLinks: List<ExerciseSecondaryMuscle> = emptyList(),
    @Relation(
        parentColumn = "id",
        entityColumn = "exerciseId",
        entity = ExerciseEquipment::class,
    )
    val equipmentLinks: List<ExerciseEquipment> = emptyList(),
)

data class SessionWithExercises(
    @Embedded val session: WorkoutSession,
    @Relation(parentColumn = "id", entityColumn = "sessionId", entity = SessionExercise::class)
    val exercises: List<SessionExercise> = emptyList(),
)

data class RoutineWithDays(
    @Embedded val routine: Routine,
    @Relation(parentColumn = "id", entityColumn = "routineId", entity = RoutineDay::class)
    val days: List<RoutineDay> = emptyList(),
)
