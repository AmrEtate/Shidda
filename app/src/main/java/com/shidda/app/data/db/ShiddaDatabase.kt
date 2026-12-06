package com.shidda.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.shidda.app.data.db.seed.SeedData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Phase 1 — Shidda Room database, version 1.
 * Entities: muscle tree (3 levels), equipment, exercises (+ links),
 * routines / days / day-exercises, sessions / session-exercises / sets,
 * personal records, reminder phrases.
 *
 * Seeding runs once, in onCreate, on a background thread. It is
 * idempotent by construction: onCreate only fires for a fresh database.
 * A future version bump MUST add a Migration — never fallbackToDestructiveMigration,
 * because that would destroy the history the archiving rule protects.
 */
@Database(
    entities = [
        MuscleRegion::class,
        MuscleGroup::class,
        MuscleSubgroup::class,
        Equipment::class,
        Exercise::class,
        ExercisePrimaryMuscle::class,
        ExerciseSecondaryMuscle::class,
        ExerciseEquipment::class,
        Routine::class,
        RoutineDay::class,
        RoutineDayExercise::class,
        WorkoutSession::class,
        SessionExercise::class,
        GymSet::class,
        PersonalRecord::class,
        ReminderPhrase::class,
    ],
    version = ShiddaDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ShiddaDatabase : RoomDatabase() {

    abstract fun muscleDao(): MuscleDao
    abstract fun equipmentDao(): EquipmentDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun sessionDao(): SessionDao
    abstract fun statsDao(): StatsDao
    abstract fun reminderPhraseDao(): ReminderPhraseDao

    companion object {
        const val VERSION = 1
        const val NAME = "shidda.db"
        @Volatile private var INSTANCE: ShiddaDatabase? = null

        fun getInstance(context: Context): ShiddaDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context).also { INSTANCE = it }
            }

        /**
         * Phase 8 (point 1) — close the database completely before a
         * backup export or a restore replaces the file. Closing
         * checkpoints the WAL into the main file, so the exported
         * shidda.db is a consistent snapshot. The next getInstance()
         * rebuilds the singleton; seeding is count-guarded and safe.
         */
        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        private fun build(context: Context): ShiddaDatabase =
            Room.databaseBuilder(context, ShiddaDatabase::class.java, NAME)
                .build()

        /**
         * Called once from the Application on first launch (see
         * ShiddaApplication.onCreate -> seedInBackground()).
         * Guarded by counts, so it is safe to call on every launch.
         */
        suspend fun seedIfEmpty(database: ShiddaDatabase) {
            val muscleDao = database.muscleDao()
            if (muscleDao.regionCount() == 0) {
                val tree = SeedData.muscleTree()
                for (regionSeed in tree) {
                    muscleDao.insertRegion(regionSeed.region)
                    for (groupSeed in regionSeed.groups) {
                        muscleDao.insertGroup(groupSeed.group)
                        muscleDao.insertSubgroups(groupSeed.subgroups)
                    }
                }
            }
            if (database.equipmentDao().count() == 0) {
                database.equipmentDao().insertAll(SeedData.equipment())
            }
            if (database.reminderPhraseDao().count() == 0) {
                database.reminderPhraseDao().insertAll(SeedData.phrases())
            }
        }
    }
}

/** Convenience: seed from Application scope without blocking startup. */
fun ShiddaDatabase.seedInBackground() {
    CoroutineScope(Dispatchers.IO).launch { ShiddaDatabase.seedIfEmpty(this@seedInBackground) }
}
