package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        UserAccountEntity::class,
        WorkoutPlanEntity::class,
        WorkoutDayEntity::class,
        PlannedExerciseEntity::class,
        WorkoutSessionEntity::class,
        SessionExerciseSnapshotEntity::class,
        CompletedSetEntity::class,
        CustomMuscleGroupEntity::class,
        CustomExerciseEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class TrainingDatabase : RoomDatabase() {
    abstract fun trainingDao(): TrainingDao

    companion object {
        private const val DATABASE_NAME = "training_app.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE planned_exercises ADD COLUMN restSeconds INTEGER NOT NULL DEFAULT 90",
                )
                db.execSQL(
                    "ALTER TABLE planned_exercises ADD COLUMN catalogExerciseId TEXT",
                )
                db.execSQL(
                    "ALTER TABLE session_exercise_snapshots ADD COLUMN restSeconds INTEGER NOT NULL DEFAULT 90",
                )
                db.execSQL(
                    "ALTER TABLE session_exercise_snapshots ADD COLUMN catalogExerciseId TEXT",
                )
                db.execSQL(
                    "ALTER TABLE session_exercise_snapshots ADD COLUMN isSkipped INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_muscle_groups (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        parentGroup TEXT
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_exercises (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        primaryGroup TEXT NOT NULL,
                        secondaryGroupsCsv TEXT NOT NULL,
                        equipment TEXT NOT NULL,
                        movementType TEXT NOT NULL,
                        difficulty TEXT NOT NULL,
                        loadType TEXT NOT NULL,
                        defaultSets INTEGER NOT NULL,
                        defaultReps INTEGER NOT NULL,
                        defaultRestSeconds INTEGER NOT NULL,
                        defaultWeightKg REAL,
                        notes TEXT NOT NULL,
                        animationPose TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE user_profile ADD COLUMN email TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL(
                    "ALTER TABLE user_profile ADD COLUMN isLoggedIn INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE user_profile ADD COLUMN onboardingCompleted INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_accounts (
                        email TEXT PRIMARY KEY NOT NULL,
                        displayName TEXT NOT NULL,
                        passwordHash TEXT NOT NULL,
                        passwordSalt TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE user_accounts ADD COLUMN recoveryHash TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL(
                    "ALTER TABLE user_accounts ADD COLUMN recoverySalt TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL(
                    "ALTER TABLE workout_plans ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE planned_exercises ADD COLUMN notes TEXT NOT NULL DEFAULT ''",
                )
            }
        }

        @Volatile
        private var instance: TrainingDatabase? = null

        fun getInstance(context: Context): TrainingDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrainingDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
    }
}
