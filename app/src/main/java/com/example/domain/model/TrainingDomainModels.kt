package com.example.domain.model

import com.example.core.time.GreetingPeriod
import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.SetType
import com.example.data.local.WeightUnit

data class UserProfile(
    val displayName: String,
    val preferredUnit: WeightUnit,
    val hasUnreadNotifications: Boolean,
    val isSampleDataActive: Boolean,
    val email: String = "",
    val isLoggedIn: Boolean = false,
    val onboardingCompleted: Boolean = false,
)

sealed interface AuthResult {
    data class Success(val needsOnboarding: Boolean) : AuthResult
    data class Error(val message: String) : AuthResult
}

data class PlannedExercise(
    val id: Long,
    val workoutDayId: Long,
    val name: String,
    val muscleGroup: String,
    val targetSets: Int,
    val targetReps: Int,
    val loadType: ExerciseLoadType,
    val defaultWeight: Double?,
    val weightUnit: WeightUnit,
    val sortOrder: Int,
    val restSeconds: Int = 90,
    val catalogExerciseId: String? = null,
    val notes: String = "",
)

data class WorkoutDayPlan(
    val id: Long,
    val planId: Long,
    val dayOfWeek: Int, // 1=Mon..7=Sun
    val title: String,
    val muscleGroups: List<String>,
    val isRestDay: Boolean,
    val estimatedDurationMinutes: Int?,
    val heroImageKey: String,
    val exercises: List<PlannedExercise>,
    val isWeekCustomized: Boolean = false,
    val weekOverrideId: Long? = null,
) {
    val isIncompleteTrainingDay: Boolean
        get() = !isRestDay && exercises.isEmpty()
}

/**
 * Week-specific override for a single day inside an ISO week (Monday [weekStart]).
 * Completely isolated from the reusable plan template and from other weeks.
 */
data class WeeklyDayOverride(
    val id: Long,
    val planId: Long,
    val weekStart: TrainingDate,
    val dayOfWeek: Int, // 1=Mon..7=Sun
    val title: String,
    val muscleGroups: List<String>,
    val isRestDay: Boolean,
    val estimatedDurationMinutes: Int?,
    val heroImageKey: String,
    val exercises: List<PlannedExercise>,
    val updatedAtMillis: Long,
)

/**
 * Specification for muscle-first plan creation (no forced exercises during initial creation).
 */
data class DayMuscleAssignmentSpec(
    val dayOfWeek: Int, // 1=Mon..7=Sun
    val title: String = "",
    val muscleGroups: List<String> = emptyList(),
    val isRestDay: Boolean = false,
)

data class WorkoutPlan(
    val id: Long,
    val name: String,
    val description: String,
    val isActive: Boolean,
    val createdDate: TrainingDate,
    val days: List<WorkoutDayPlan>,
    val isSampleData: Boolean,
    val isArchived: Boolean = false,
) {
    val incompleteTrainingDayCount: Int
        get() = days.count { it.isIncompleteTrainingDay }
}

data class CompletedSetRecord(
    val id: Long,
    val sessionId: Long,
    val sessionExerciseId: Long,
    val setNumber: Int,
    val reps: Int,
    val weight: Double?,
    val weightUnit: WeightUnit,
    val loadType: ExerciseLoadType,
    val isPersonalRecord: Boolean,
    val completedAtMillis: Long,
    val setType: SetType = SetType.WORKING,
    val rpe: Double? = null,
)

data class BodyMeasurementRecord(
    val id: Long,
    val recordedDate: TrainingDate,
    val weightKg: Double?,
    val bodyFatPercent: Double?,
    val waistCm: Double?,
    val chestCm: Double?,
    val armsCm: Double?,
    val notes: String,
    val recordedAtMillis: Long,
    val isSampleData: Boolean = false,
)

data class SessionExerciseSnapshot(
    val id: Long,
    val sessionId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val targetSets: Int,
    val targetReps: Int,
    val loadType: ExerciseLoadType,
    val defaultWeight: Double?,
    val weightUnit: WeightUnit,
    val sortOrder: Int,
    val completedSets: List<CompletedSetRecord>,
    val restSeconds: Int = 90,
    val catalogExerciseId: String? = null,
    val isSkipped: Boolean = false,
)

data class WorkoutSessionRecord(
    val id: Long,
    val sourcePlanId: Long?,
    val sourceWorkoutDayId: Long?,
    val scheduledDate: TrainingDate,
    val title: String,
    val muscleGroups: List<String>,
    val heroImageKey: String,
    val status: SessionStatus,
    val startedAtMillis: Long,
    val completedAtMillis: Long?,
    val durationSeconds: Long?,
    val currentExerciseIndex: Int,
    val exerciseSnapshots: List<SessionExerciseSnapshot>,
    val isSampleData: Boolean,
) {
    val totalPlannedExercises: Int get() = exerciseSnapshots.size
    val completedExercisesCount: Int get() = exerciseSnapshots.count { !it.isSkipped && it.completedSets.isNotEmpty() }
    val skippedExercisesCount: Int get() = exerciseSnapshots.count { it.isSkipped }
    val totalCompletedSets: Int get() = exerciseSnapshots.sumOf { it.completedSets.size }
    val personalRecordCount: Int get() = exerciseSnapshots.sumOf { ex -> ex.completedSets.count { it.isPersonalRecord } }
    val hasPersonalRecord: Boolean get() = personalRecordCount > 0
}

/**
 * All 6 required Today's Workout Hero states.
 */
sealed interface TodayHeroState {
    /** State 1: Scheduled training session ready to start. */
    data class Scheduled(
        val date: TrainingDate,
        val workoutDay: WorkoutDayPlan,
        val exerciseCount: Int,
        val estimatedDurationMinutes: Int?,
    ) : TodayHeroState

    /** State 2: Scheduled recovery / rest day (no pressure to train). */
    data class RestDay(
        val date: TrainingDate,
        val nextScheduledDay: WorkoutDayPlan?,
        val nextScheduledDate: TrainingDate?,
    ) : TodayHeroState

    /** State 3: Today's workout completed with recorded summary. */
    data class Completed(
        val session: WorkoutSessionRecord,
        val completedExercisesCount: Int,
        val totalExercisesCount: Int,
        val totalSetsCount: Int,
        val durationSeconds: Long?,
        val personalRecordCount: Int,
    ) : TodayHeroState

    /** State 4: No active workout plan exists yet. */
    data object NoPlan : TodayHeroState

    /** State 5: Missed scheduled workout (never auto-records a workout). */
    data class Missed(
        val missedWorkoutDay: WorkoutDayPlan,
        val missedDate: TrainingDate,
        val nextScheduledDay: WorkoutDayPlan?,
        val nextScheduledDate: TrainingDate?,
    ) : TodayHeroState

    /** State 6: An active workout session is already in progress. */
    data class InProgress(
        val session: WorkoutSessionRecord,
        val currentExerciseName: String,
        val completedExercisesCount: Int,
        val totalExercisesCount: Int,
        val totalSetsLogged: Int,
        val progressFraction: Float,
        val startedAtMillis: Long,
    ) : TodayHeroState

    /** State 7: Scheduled training day has zero configured exercises (cannot start empty). */
    data class IncompleteDay(
        val date: TrainingDate,
        val workoutDay: WorkoutDayPlan,
    ) : TodayHeroState
}

enum class TimelineDayStatus {
    COMPLETED,
    IN_PROGRESS,
    TODAY_SCHEDULED,
    UPCOMING,
    REST,
    MISSED,
    UNSCHEDULED,
}

data class WeeklyTimelineDay(
    val date: TrainingDate,
    val status: TimelineDayStatus,
    val isToday: Boolean,
    val isSelected: Boolean,
    val isFuture: Boolean,
    val title: String,
    val muscleGroups: List<String>,
    val exerciseCount: Int?,
    val estimatedDurationMinutes: Int?,
    val workoutDayId: Long?,
    val sessionId: Long?,
    val completedExercisesCount: Int?,
    val durationSeconds: Long?,
    val isIncompleteTrainingDay: Boolean = false,
)

data class WeeklyTimelineState(
    val weekStart: TrainingDate,
    val weekRangeLabel: String,
    val isCurrentWeek: Boolean,
    val selectedDate: TrainingDate,
    val days: List<WeeklyTimelineDay>,
) {
    val selectedDay: WeeklyTimelineDay?
        get() = days.firstOrNull { it.date == selectedDate } ?: days.firstOrNull { it.isToday } ?: days.firstOrNull()
}

data class DailyVolumePoint(
    val date: TrainingDate,
    val dayLetter: String,
    val externalVolume: Double,
    val isToday: Boolean,
)

data class PerformanceSnapshot(
    val completedSessionsThisWeek: Int,
    val externalLoadVolume: Double,
    val volumeUnit: WeightUnit,
    val externalSetsCount: Int,
    val excludedNonExternalSetsCount: Int,
    val consistencyPercent: Int?, // Null when zero elapsed scheduled opportunities exist
    val completedScheduledCount: Int,
    val elapsedScheduledOpportunities: Int,
    val dailyVolumes: List<DailyVolumePoint> = emptyList(),
)

enum class RecentActivityFilter {
    ALL,
    COMPLETED,
    INCOMPLETE,
}

data class RecentActivityItem(
    val sessionId: Long,
    val title: String,
    val scheduledDate: TrainingDate,
    val muscleGroups: List<String>,
    val completedExercisesCount: Int,
    val totalExercisesCount: Int,
    val totalCompletedSets: Int,
    val durationSeconds: Long?,
    val status: SessionStatus,
    val hasPersonalRecord: Boolean,
    val personalRecordCount: Int,
    val startedAtMillis: Long,
    val sameDateSessionOrdinal: Int?, // Non-null when multiple sessions occurred on same date
)

data class HeaderState(
    val dateLabel: String,
    val greetingPeriod: GreetingPeriod,
    val userDisplayName: String,
    val hasUnreadNotifications: Boolean,
)

sealed interface StartWorkoutResult {
    data class OpenSession(val sessionId: Long, val wasResumed: Boolean) : StartWorkoutResult
    data class ActiveSessionConflict(
        val activeSessionId: Long,
        val activeSessionTitle: String,
    ) : StartWorkoutResult
    data class Error(val message: String) : StartWorkoutResult
}

enum class ExerciseMediaStatus(val badgeLabel: String) {
    ANIMATION_AVAILABLE("ANIMATED DEMO"),
    STATIC_FALLBACK("STATIC GUIDE"),
    MISSING_MEDIA("NO MEDIA"),
}

sealed interface BackupRestoreResult {
    data class Success(
        val plansRestored: Int,
        val sessionsRestored: Int,
        val customExercisesRestored: Int,
    ) : BackupRestoreResult

    data class Error(val message: String) : BackupRestoreResult
}
