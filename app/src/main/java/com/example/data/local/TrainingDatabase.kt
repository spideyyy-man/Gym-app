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
        WeeklyScheduleOverrideEntity::class,
        WeeklyOverrideExerciseEntity::class,
        WorkoutSessionEntity::class,
        SessionExerciseSnapshotEntity::class,
        CompletedSetEntity::class,
        CustomMuscleGroupEntity::class,
        CustomExerciseEntity::class,
        BodyMeasurementEntity::class,
    ],
    version = 7,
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

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS weekly_schedule_overrides (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        planId INTEGER NOT NULL,
                        weekStartIso TEXT NOT NULL,
                        dayOfWeek INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        muscleGroupsCsv TEXT NOT NULL,
                        isRestDay INTEGER NOT NULL,
                        estimatedDurationMinutes INTEGER,
                        heroImageKey TEXT NOT NULL,
                        updatedAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(planId) REFERENCES workout_plans(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_weekly_schedule_overrides_planId_weekStartIso_dayOfWeek ON weekly_schedule_overrides (planId, weekStartIso, dayOfWeek)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_weekly_schedule_overrides_planId_weekStartIso ON weekly_schedule_overrides (planId, weekStartIso)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS weekly_override_exercises (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        overrideId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        muscleGroup TEXT NOT NULL,
                        targetSets INTEGER NOT NULL,
                        targetReps INTEGER NOT NULL,
                        loadType TEXT NOT NULL,
                        defaultWeight REAL,
                        weightUnit TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        restSeconds INTEGER NOT NULL,
                        catalogExerciseId TEXT,
                        notes TEXT NOT NULL,
                        FOREIGN KEY(overrideId) REFERENCES weekly_schedule_overrides(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_weekly_override_exercises_overrideId ON weekly_override_exercises (overrideId)",
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE completed_sets ADD COLUMN setType TEXT NOT NULL DEFAULT 'WORKING'",
                )
                db.execSQL(
                    "ALTER TABLE completed_sets ADD COLUMN rpe REAL",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS body_measurements (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        recordedDateIso TEXT NOT NULL,
                        weightKg REAL,
                        bodyFatPercent REAL,
                        waistCm REAL,
                        chestCm REAL,
                        armsCm REAL,
                        notes TEXT NOT NULL,
                        recordedAtMillis INTEGER NOT NULL,
                        isSampleData INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_body_measurements_recordedDateIso ON body_measurements (recordedDateIso)",
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN trainingFrequency TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN trainingGoal TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN experienceLevel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN equipmentPreference TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE completed_sets ADD COLUMN editedAtMillis INTEGER")
                db.execSQL("ALTER TABLE body_measurements ADD COLUMN heightCm REAL")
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
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                    )
                    .build()
                    .also { instance = it }
            }
    }
}
