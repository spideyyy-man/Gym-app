package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class WeightUnit(val label: String) {
    KG("KG"),
    LB("LBS"),
}

enum class ExerciseLoadType {
    EXTERNAL_WEIGHT,
    BODYWEIGHT,
    ASSISTED,
    UNWEIGHTED,
}

enum class SessionStatus {
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
}

enum class SetType(val shortTag: String, val label: String) {
    WORKING("W", "Working"),
    WARMUP("WU", "Warm-up"),
    DROP_SET("D", "Drop Set"),
    TOP_SET("TOP", "Top Set"),
}

/**
 * Local user profile, active session state, and preferences.
 */
@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String,
    val preferredUnit: String = WeightUnit.KG.name,
    val hasUnreadNotifications: Boolean = false,
    val isSampleDataActive: Boolean = false,
    val email: String = "",
    val isLoggedIn: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val trainingFrequency: String = "",
    val trainingGoal: String = "",
    val experienceLevel: String = "",
    val equipmentPreference: String = "",
)

/**
 * Local Gmail + salted-hash password account store (non-OAuth custom authentication).
 */
@Entity(tableName = "user_accounts")
data class UserAccountEntity(
    @PrimaryKey val email: String,
    val displayName: String,
    val passwordHash: String,
    val passwordSalt: String,
    val createdAtMillis: Long,
    val recoveryHash: String = "",
    val recoverySalt: String = "",
)

/**
 * PLANNED DATA: Structured training block / plan.
 */
@Entity(tableName = "workout_plans")
data class WorkoutPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val isActive: Boolean,
    val createdDateIso: String,
    val updatedAtMillis: Long,
    val isSampleData: Boolean = false,
    val isArchived: Boolean = false,
)

/**
 * PLANNED DATA: Day-of-week assignment inside a workout plan (1=Mon .. 7=Sun).
 */
@Entity(
    tableName = "workout_days",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["planId", "dayOfWeek"], unique = true)],
)
data class WorkoutDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val dayOfWeek: Int, // 1=Mon .. 7=Sun
    val title: String,
    val muscleGroupsCsv: String,
    val isRestDay: Boolean,
    val estimatedDurationMinutes: Int?, // Null when not grounded in structured estimates
    val heroImageKey: String = "strength",
    val sortOrder: Int = 0,
)

/**
 * PLANNED DATA: Exercises scheduled for a WorkoutDayEntity.
 * Strictly separated from actual completed sets and session snapshots.
 */
@Entity(
    tableName = "planned_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutDayId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["workoutDayId"])],
)
data class PlannedExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutDayId: Long,
    val name: String,
    val muscleGroup: String,
    val targetSets: Int,
    val targetReps: Int,
    val loadType: String = ExerciseLoadType.EXTERNAL_WEIGHT.name,
    val defaultWeight: Double? = null,
    val weightUnit: String = WeightUnit.KG.name,
    val sortOrder: Int = 0,
    val restSeconds: Int = 90,
    val catalogExerciseId: String? = null,
    val notes: String = "",
)

/**
 * WEEK-SPECIFIC SCHEDULE OVERRIDE:
 * Allows modifying any day's anatomical muscle groups or rest status for ONE specific ISO week
 * (identified by Monday [weekStartIso]) without mutating the reusable plan template,
 * any other week, or any historical completed workout session.
 */
@Entity(
    tableName = "weekly_schedule_overrides",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["planId", "weekStartIso", "dayOfWeek"], unique = true),
        Index(value = ["planId", "weekStartIso"]),
    ],
)
data class WeeklyScheduleOverrideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val weekStartIso: String, // ISO Monday date e.g. "2026-11-30"
    val dayOfWeek: Int, // 1=Mon .. 7=Sun
    val title: String,
    val muscleGroupsCsv: String,
    val isRestDay: Boolean,
    val estimatedDurationMinutes: Int? = null,
    val heroImageKey: String = "strength",
    val updatedAtMillis: Long,
)

/**
 * WEEK-SPECIFIC OVERRIDE EXERCISES:
 * Exercises chosen for a specific week's day override (completely isolated from the reusable template).
 */
@Entity(
    tableName = "weekly_override_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WeeklyScheduleOverrideEntity::class,
            parentColumns = ["id"],
            childColumns = ["overrideId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["overrideId"])],
)
data class WeeklyOverrideExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val overrideId: Long,
    val name: String,
    val muscleGroup: String,
    val targetSets: Int,
    val targetReps: Int,
    val loadType: String = ExerciseLoadType.EXTERNAL_WEIGHT.name,
    val defaultWeight: Double? = null,
    val weightUnit: String = WeightUnit.KG.name,
    val sortOrder: Int = 0,
    val restSeconds: Int = 90,
    val catalogExerciseId: String? = null,
    val notes: String = "",
)

/**
 * ACTUAL HISTORICAL RECORD: Immutable workout session snapshot.
 * Plan IDs are nullable / non-cascading so editing or deleting future plans NEVER alters history.
 */
@Entity(
    tableName = "workout_sessions",
    indices = [
        Index(value = ["scheduledDateIso"]),
        Index(value = ["status"]),
    ],
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourcePlanId: Long?,
    val sourceWorkoutDayId: Long?,
    val scheduledDateIso: String,
    val snapshotTitle: String,
    val snapshotMuscleGroupsCsv: String,
    val snapshotHeroImageKey: String = "strength",
    val status: String, // SessionStatus.name
    val startedAtMillis: Long,
    val completedAtMillis: Long? = null,
    val durationSeconds: Long? = null,
    val currentExerciseIndex: Int = 0,
    val isSampleData: Boolean = false,
)

/**
 * ACTUAL HISTORICAL SNAPSHOT: Snapshot of planned exercises frozen when Start Workout is tapped.
 * Editing a future plan NEVER alters these rows.
 */
@Entity(
    tableName = "session_exercise_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sessionId"])],
)
data class SessionExerciseSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val sourcePlannedExerciseId: Long?,
    val exerciseName: String,
    val muscleGroup: String,
    val targetSets: Int,
    val targetReps: Int,
    val loadType: String,
    val defaultWeight: Double?,
    val weightUnit: String,
    val sortOrder: Int,
    val restSeconds: Int = 90,
    val catalogExerciseId: String? = null,
    val isSkipped: Boolean = false,
)

/**
 * ACTUAL PERFORMED WORK: Persisted immediately when an athlete logs a set.
 */
@Entity(
    tableName = "completed_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SessionExerciseSnapshotEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionExerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["sessionExerciseId"]),
    ],
)
data class CompletedSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val sessionExerciseId: Long,
    val setNumber: Int,
    val reps: Int,
    val weight: Double?,
    val weightUnit: String,
    val loadType: String,
    val isPersonalRecord: Boolean = false,
    val completedAtMillis: Long,
    val setType: String = SetType.WORKING.name,
    val rpe: Double? = null,
    val editedAtMillis: Long? = null,
)

/**
 * BODYWEIGHT & BODY MEASUREMENTS LOG: Local chronological athlete check-ins.
 */
@Entity(
    tableName = "body_measurements",
    indices = [Index(value = ["recordedDateIso"])],
)
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordedDateIso: String,
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val bodyFatPercent: Double? = null,
    val waistCm: Double? = null,
    val chestCm: Double? = null,
    val armsCm: Double? = null,
    val notes: String = "",
    val recordedAtMillis: Long,
    val isSampleData: Boolean = false,
)

/**
 * USER-CREATED ANATOMICAL MUSCLE GROUP: Stored strictly separate from the immutable preset catalogue.
 */
@Entity(tableName = "custom_muscle_groups")
data class CustomMuscleGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentGroup: String? = null,
)

/**
 * USER-CREATED CUSTOM EXERCISE: Stored strictly separate from the immutable preset catalogue.
 */
@Entity(tableName = "custom_exercises")
data class CustomExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val primaryGroup: String,
    val secondaryGroupsCsv: String = "",
    val equipment: String,
    val movementType: String,
    val difficulty: String,
    val loadType: String,
    val defaultSets: Int = 3,
    val defaultReps: Int = 10,
    val defaultRestSeconds: Int = 90,
    val defaultWeightKg: Double? = null,
    val notes: String = "",
    val animationPose: String,
)
