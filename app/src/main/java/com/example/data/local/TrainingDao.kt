package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrainingDao {

    // --- User Profile ---
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun observeUserProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    suspend fun getUserProfileSync(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: UserProfileEntity)

    // --- Local Gmail + Password Accounts ---
    @Query("SELECT * FROM user_accounts WHERE email = :email LIMIT 1")
    suspend fun getAccountByEmailSync(email: String): UserAccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: UserAccountEntity)

    @Query("UPDATE user_accounts SET displayName = :displayName WHERE email = :email")
    suspend fun updateAccountDisplayName(email: String, displayName: String)

    @Query("UPDATE user_accounts SET passwordHash = :passwordHash, passwordSalt = :passwordSalt WHERE email = :email")
    suspend fun updateAccountPassword(email: String, passwordHash: String, passwordSalt: String)

    @Query("UPDATE user_accounts SET recoveryHash = :recoveryHash, recoverySalt = :recoverySalt WHERE email = :email")
    suspend fun updateAccountRecovery(email: String, recoveryHash: String, recoverySalt: String)

    @Query("SELECT COUNT(*) FROM user_accounts")
    suspend fun countAccountsSync(): Int

    @Query("SELECT COUNT(*) FROM user_accounts WHERE email != :excludedEmail")
    suspend fun countAccountsExcludingEmailSync(excludedEmail: String): Int

    // --- Planned Data ---
    @Query("SELECT * FROM workout_plans WHERE isActive = 1 ORDER BY updatedAtMillis DESC LIMIT 1")
    fun observeActivePlan(): Flow<WorkoutPlanEntity?>

    @Query("SELECT * FROM workout_plans WHERE isActive = 1 ORDER BY updatedAtMillis DESC LIMIT 1")
    suspend fun getActivePlanSync(): WorkoutPlanEntity?

    @Query("SELECT * FROM workout_plans ORDER BY updatedAtMillis DESC")
    fun observeAllPlans(): Flow<List<WorkoutPlanEntity>>

    @Query("SELECT * FROM workout_plans ORDER BY updatedAtMillis DESC")
    suspend fun getAllPlansSync(): List<WorkoutPlanEntity>

    @Query("SELECT * FROM workout_plans WHERE id = :planId LIMIT 1")
    suspend fun getPlanByIdSync(planId: Long): WorkoutPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: WorkoutPlanEntity): Long

    @Query("UPDATE workout_plans SET isActive = 0")
    suspend fun deactivateAllPlans()

    @Query("UPDATE workout_plans SET isActive = 1, isArchived = 0, updatedAtMillis = :updatedAt WHERE id = :planId")
    suspend fun activatePlan(planId: Long, updatedAt: Long)

    @Query("UPDATE workout_plans SET isArchived = :archived, isActive = CASE WHEN :archived = 1 THEN 0 ELSE isActive END, updatedAtMillis = :updatedAt WHERE id = :planId")
    suspend fun setPlanArchived(planId: Long, archived: Boolean, updatedAt: Long)

    @Query("DELETE FROM workout_plans WHERE id = :planId")
    suspend fun deletePlanById(planId: Long)

    @Query("SELECT * FROM workout_days WHERE planId = :planId ORDER BY dayOfWeek ASC")
    fun observeWorkoutDaysForPlan(planId: Long): Flow<List<WorkoutDayEntity>>

    @Query("SELECT * FROM workout_days WHERE planId = :planId ORDER BY dayOfWeek ASC")
    suspend fun getWorkoutDaysForPlanSync(planId: Long): List<WorkoutDayEntity>

    @Query("SELECT * FROM workout_days ORDER BY dayOfWeek ASC")
    fun observeAllWorkoutDays(): Flow<List<WorkoutDayEntity>>

    @Query("SELECT * FROM workout_days WHERE id = :workoutDayId LIMIT 1")
    suspend fun getWorkoutDaySync(workoutDayId: Long): WorkoutDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkoutDay(day: WorkoutDayEntity): Long

    @Update
    suspend fun updateWorkoutDay(day: WorkoutDayEntity)

    @Transaction
    suspend fun swapDayOfWeek(dayAId: Long, dayBId: Long) {
        val dayA = getWorkoutDaySync(dayAId) ?: return
        val dayB = getWorkoutDaySync(dayBId) ?: return
        if (dayA.planId != dayB.planId || dayA.id == dayB.id) return
        val dowA = dayA.dayOfWeek
        val dowB = dayB.dayOfWeek
        // Use temporary negative dayOfWeek to avoid unique index collision on (planId, dayOfWeek)
        updateWorkoutDay(dayA.copy(dayOfWeek = -1, sortOrder = dowB - 1))
        updateWorkoutDay(dayB.copy(dayOfWeek = dowA, sortOrder = dowA - 1))
        updateWorkoutDay(dayA.copy(dayOfWeek = dowB, sortOrder = dowB - 1))
    }

    @Query("SELECT * FROM planned_exercises ORDER BY sortOrder ASC")
    fun observeAllPlannedExercises(): Flow<List<PlannedExerciseEntity>>

    @Query("SELECT * FROM planned_exercises WHERE workoutDayId = :workoutDayId ORDER BY sortOrder ASC")
    suspend fun getPlannedExercisesForDaySync(workoutDayId: Long): List<PlannedExerciseEntity>

    @Query("SELECT * FROM planned_exercises WHERE id = :exerciseId LIMIT 1")
    suspend fun getPlannedExerciseByIdSync(exerciseId: Long): PlannedExerciseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlannedExercises(exercises: List<PlannedExerciseEntity>)

    @Update
    suspend fun updatePlannedExercise(exercise: PlannedExerciseEntity)

    @Update
    suspend fun updatePlannedExercises(exercises: List<PlannedExerciseEntity>)

    @Query("DELETE FROM planned_exercises WHERE id = :exerciseId")
    suspend fun deletePlannedExerciseById(exerciseId: Long)

    @Query("DELETE FROM planned_exercises WHERE workoutDayId = :workoutDayId")
    suspend fun deletePlannedExercisesForDay(workoutDayId: Long)

    // --- Week-Specific Schedule Overrides (Isolated per ISO Week) ---
    @Query("SELECT * FROM weekly_schedule_overrides ORDER BY weekStartIso DESC, dayOfWeek ASC")
    fun observeAllWeeklyOverrides(): Flow<List<WeeklyScheduleOverrideEntity>>

    @Query("SELECT * FROM weekly_override_exercises ORDER BY sortOrder ASC")
    fun observeAllWeeklyOverrideExercises(): Flow<List<WeeklyOverrideExerciseEntity>>

    @Query(
        "SELECT * FROM weekly_schedule_overrides WHERE planId = :planId AND weekStartIso = :weekStartIso AND dayOfWeek = :dayOfWeek LIMIT 1",
    )
    suspend fun getWeeklyOverrideSync(
        planId: Long,
        weekStartIso: String,
        dayOfWeek: Int,
    ): WeeklyScheduleOverrideEntity?

    @Query("SELECT * FROM weekly_schedule_overrides WHERE id = :overrideId LIMIT 1")
    suspend fun getWeeklyOverrideByIdSync(overrideId: Long): WeeklyScheduleOverrideEntity?

    @Query("SELECT * FROM weekly_override_exercises WHERE overrideId = :overrideId ORDER BY sortOrder ASC")
    suspend fun getWeeklyOverrideExercisesSync(overrideId: Long): List<WeeklyOverrideExerciseEntity>

    @Query("SELECT * FROM weekly_override_exercises WHERE id = :exerciseId LIMIT 1")
    suspend fun getWeeklyOverrideExerciseByIdSync(exerciseId: Long): WeeklyOverrideExerciseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeeklyOverride(entity: WeeklyScheduleOverrideEntity): Long

    @Update
    suspend fun updateWeeklyOverride(entity: WeeklyScheduleOverrideEntity)

    @Query("DELETE FROM weekly_schedule_overrides WHERE planId = :planId AND weekStartIso = :weekStartIso AND dayOfWeek = :dayOfWeek")
    suspend fun deleteWeeklyOverride(planId: Long, weekStartIso: String, dayOfWeek: Int)

    @Query("DELETE FROM weekly_schedule_overrides WHERE planId = :planId AND weekStartIso = :weekStartIso")
    suspend fun deleteWeeklyOverridesForWeek(planId: Long, weekStartIso: String)

    @Query("DELETE FROM weekly_schedule_overrides")
    suspend fun deleteAllWeeklyOverrides()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeeklyOverrideExercises(exercises: List<WeeklyOverrideExerciseEntity>)

    @Update
    suspend fun updateWeeklyOverrideExercise(exercise: WeeklyOverrideExerciseEntity)

    @Query("DELETE FROM weekly_override_exercises WHERE overrideId = :overrideId")
    suspend fun deleteWeeklyOverrideExercisesForOverride(overrideId: Long)

    @Query("DELETE FROM weekly_override_exercises WHERE id = :exerciseId")
    suspend fun deleteWeeklyOverrideExerciseById(exerciseId: Long)

    @Transaction
    suspend fun upsertWeeklyDayOverrideAtomically(
        planId: Long,
        weekStartIso: String,
        dayOfWeek: Int,
        title: String,
        muscleGroupsCsv: String,
        isRestDay: Boolean,
        estimatedDurationMinutes: Int?,
        heroImageKey: String,
        updatedAtMillis: Long,
        exercises: List<WeeklyOverrideExerciseEntity>?,
    ): Long {
        val existing = getWeeklyOverrideSync(planId, weekStartIso, dayOfWeek)
        val overrideId = if (existing != null) {
            updateWeeklyOverride(
                existing.copy(
                    title = title,
                    muscleGroupsCsv = muscleGroupsCsv,
                    isRestDay = isRestDay,
                    estimatedDurationMinutes = estimatedDurationMinutes,
                    heroImageKey = heroImageKey,
                    updatedAtMillis = updatedAtMillis,
                ),
            )
            existing.id
        } else {
            insertWeeklyOverride(
                WeeklyScheduleOverrideEntity(
                    planId = planId,
                    weekStartIso = weekStartIso,
                    dayOfWeek = dayOfWeek,
                    title = title,
                    muscleGroupsCsv = muscleGroupsCsv,
                    isRestDay = isRestDay,
                    estimatedDurationMinutes = estimatedDurationMinutes,
                    heroImageKey = heroImageKey,
                    updatedAtMillis = updatedAtMillis,
                ),
            )
        }
        if (exercises != null) {
            deleteWeeklyOverrideExercisesForOverride(overrideId)
            if (exercises.isNotEmpty()) {
                insertWeeklyOverrideExercises(
                    exercises.mapIndexed { idx, ex ->
                        ex.copy(id = 0, overrideId = overrideId, sortOrder = idx)
                    },
                )
            }
        }
        return overrideId
    }

    // --- Custom Anatomical Muscle Groups & Custom Exercises (Isolated from Presets) ---
    @Query("SELECT * FROM custom_muscle_groups ORDER BY name ASC")
    fun observeCustomMuscleGroups(): Flow<List<CustomMuscleGroupEntity>>

    @Query("SELECT * FROM custom_muscle_groups ORDER BY name ASC")
    suspend fun getCustomMuscleGroupsSync(): List<CustomMuscleGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomMuscleGroup(muscleGroup: CustomMuscleGroupEntity): Long

    @Query("DELETE FROM custom_muscle_groups WHERE id = :id")
    suspend fun deleteCustomMuscleGroupById(id: Long)

    @Query("DELETE FROM custom_muscle_groups")
    suspend fun deleteAllCustomMuscleGroups()

    @Query("SELECT * FROM custom_exercises ORDER BY name ASC")
    fun observeCustomExercises(): Flow<List<CustomExerciseEntity>>

    @Query("SELECT * FROM custom_exercises ORDER BY name ASC")
    suspend fun getCustomExercisesSync(): List<CustomExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomExercise(exercise: CustomExerciseEntity): Long

    @Query("DELETE FROM custom_exercises WHERE id = :id")
    suspend fun deleteCustomExerciseById(id: Long)

    @Query("DELETE FROM custom_exercises")
    suspend fun deleteAllCustomExercises()

    // --- Actual Sessions & Snapshots ---
    @Query("SELECT * FROM workout_sessions ORDER BY startedAtMillis DESC")
    fun observeAllSessions(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId LIMIT 1")
    fun observeSessionById(sessionId: Long): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionByIdSync(sessionId: Long): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE status = 'IN_PROGRESS' ORDER BY startedAtMillis DESC LIMIT 1")
    suspend fun getActiveSessionSync(): WorkoutSessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Query("SELECT * FROM session_exercise_snapshots ORDER BY sortOrder ASC")
    fun observeAllSessionSnapshots(): Flow<List<SessionExerciseSnapshotEntity>>

    @Query("SELECT * FROM session_exercise_snapshots WHERE sessionId = :sessionId ORDER BY sortOrder ASC")
    fun observeSessionSnapshots(sessionId: Long): Flow<List<SessionExerciseSnapshotEntity>>

    @Query("SELECT * FROM session_exercise_snapshots WHERE sessionId = :sessionId ORDER BY sortOrder ASC")
    suspend fun getSessionSnapshotsSync(sessionId: Long): List<SessionExerciseSnapshotEntity>

    @Query("SELECT * FROM session_exercise_snapshots WHERE id = :snapshotId LIMIT 1")
    suspend fun getSessionSnapshotByIdSync(snapshotId: Long): SessionExerciseSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionSnapshots(snapshots: List<SessionExerciseSnapshotEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionSnapshot(snapshot: SessionExerciseSnapshotEntity): Long

    @Update
    suspend fun updateSessionSnapshot(snapshot: SessionExerciseSnapshotEntity)

    @Query("SELECT * FROM completed_sets ORDER BY completedAtMillis ASC")
    fun observeAllCompletedSets(): Flow<List<CompletedSetEntity>>

    @Query("SELECT * FROM completed_sets WHERE sessionId = :sessionId ORDER BY completedAtMillis ASC")
    fun observeCompletedSetsForSession(sessionId: Long): Flow<List<CompletedSetEntity>>

    @Query("SELECT * FROM completed_sets WHERE sessionId = :sessionId ORDER BY completedAtMillis ASC")
    suspend fun getCompletedSetsForSessionSync(sessionId: Long): List<CompletedSetEntity>

    @Query("SELECT * FROM completed_sets WHERE id = :setId LIMIT 1")
    suspend fun getCompletedSetByIdSync(setId: Long): CompletedSetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletedSet(set: CompletedSetEntity): Long

    @Update
    suspend fun updateCompletedSet(set: CompletedSetEntity)

    @Query("DELETE FROM completed_sets WHERE id = :setId")
    suspend fun deleteCompletedSetById(setId: Long)

    // --- Atomic Start Workout Transaction ---
    @Transaction
    suspend fun startSessionAtomically(
        workoutDay: WorkoutDayEntity,
        plannedExercises: List<PlannedExerciseEntity>,
        scheduledDateIso: String,
        startedAtMillis: Long,
    ): StartSessionDbOutcome {
        val existingActive = getActiveSessionSync()
        if (existingActive != null) {
            return if (
                existingActive.sourceWorkoutDayId == workoutDay.id &&
                existingActive.scheduledDateIso == scheduledDateIso
            ) {
                StartSessionDbOutcome.AlreadyActiveSameWorkout(existingActive.id)
            } else {
                StartSessionDbOutcome.ConflictWithOtherActive(existingActive)
            }
        }

        val sessionId = insertSession(
            WorkoutSessionEntity(
                sourcePlanId = workoutDay.planId,
                sourceWorkoutDayId = workoutDay.id,
                scheduledDateIso = scheduledDateIso,
                snapshotTitle = workoutDay.title,
                snapshotMuscleGroupsCsv = workoutDay.muscleGroupsCsv,
                snapshotHeroImageKey = workoutDay.heroImageKey,
                status = SessionStatus.IN_PROGRESS.name,
                startedAtMillis = startedAtMillis,
                completedAtMillis = null,
                durationSeconds = null,
                currentExerciseIndex = 0,
                isSampleData = false,
            ),
        )

        val snapshots = plannedExercises.mapIndexed { index, exercise ->
            SessionExerciseSnapshotEntity(
                sessionId = sessionId,
                sourcePlannedExerciseId = exercise.id,
                exerciseName = exercise.name,
                muscleGroup = exercise.muscleGroup,
                targetSets = exercise.targetSets,
                targetReps = exercise.targetReps,
                loadType = exercise.loadType,
                defaultWeight = exercise.defaultWeight,
                weightUnit = exercise.weightUnit,
                sortOrder = index,
                restSeconds = exercise.restSeconds,
                catalogExerciseId = exercise.catalogExerciseId,
                isSkipped = false,
            )
        }
        if (snapshots.isNotEmpty()) {
            insertSessionSnapshots(snapshots)
        }

        return StartSessionDbOutcome.CreatedNew(sessionId)
    }

    /**
     * Atomic session creation from ANY effective schedule (template day, week-specific override,
     * or ad-hoc/bonus workout), freezing title, anatomical muscles, and exercises into immutable snapshots.
     */
    @Transaction
    suspend fun startEffectiveSessionAtomically(
        sourcePlanId: Long?,
        sourceWorkoutDayId: Long?,
        title: String,
        muscleGroupsCsv: String,
        heroImageKey: String,
        exercises: List<SessionExerciseSnapshotEntity>,
        scheduledDateIso: String,
        startedAtMillis: Long,
    ): StartSessionDbOutcome {
        val existingActive = getActiveSessionSync()
        if (existingActive != null) {
            val sameDayAndDate = existingActive.scheduledDateIso == scheduledDateIso &&
                (
                    (sourceWorkoutDayId != null && existingActive.sourceWorkoutDayId == sourceWorkoutDayId) ||
                        existingActive.snapshotTitle.equals(title, ignoreCase = true)
                    )
            return if (sameDayAndDate) {
                StartSessionDbOutcome.AlreadyActiveSameWorkout(existingActive.id)
            } else {
                StartSessionDbOutcome.ConflictWithOtherActive(existingActive)
            }
        }

        val sessionId = insertSession(
            WorkoutSessionEntity(
                sourcePlanId = sourcePlanId,
                sourceWorkoutDayId = sourceWorkoutDayId,
                scheduledDateIso = scheduledDateIso,
                snapshotTitle = title,
                snapshotMuscleGroupsCsv = muscleGroupsCsv,
                snapshotHeroImageKey = heroImageKey,
                status = SessionStatus.IN_PROGRESS.name,
                startedAtMillis = startedAtMillis,
                completedAtMillis = null,
                durationSeconds = null,
                currentExerciseIndex = 0,
                isSampleData = false,
            ),
        )

        val boundSnapshots = exercises.mapIndexed { idx, ex ->
            ex.copy(id = 0, sessionId = sessionId, sortOrder = idx)
        }
        if (boundSnapshots.isNotEmpty()) {
            insertSessionSnapshots(boundSnapshots)
        }

        return StartSessionDbOutcome.CreatedNew(sessionId)
    }

    // --- Bodyweight & Body Measurements ---
    @Query("SELECT * FROM body_measurements ORDER BY recordedDateIso DESC, recordedAtMillis DESC")
    fun observeAllBodyMeasurements(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM body_measurements ORDER BY recordedDateIso DESC, recordedAtMillis DESC")
    suspend fun getAllBodyMeasurementsSync(): List<BodyMeasurementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBodyMeasurement(measurement: BodyMeasurementEntity): Long

    @Query("DELETE FROM body_measurements WHERE id = :id")
    suspend fun deleteBodyMeasurementById(id: Long)

    @Query("DELETE FROM body_measurements")
    suspend fun deleteAllBodyMeasurements()

    // --- Cleanup / Reset Helpers ---
    @Query("DELETE FROM workout_plans")
    suspend fun deleteAllPlans()

    @Query("DELETE FROM workout_sessions")
    suspend fun deleteAllSessions()

    @Query("DELETE FROM workout_plans WHERE isSampleData = 1")
    suspend fun deleteSamplePlans()

    @Query("DELETE FROM workout_sessions WHERE isSampleData = 1")
    suspend fun deleteSampleSessions()

    @Query("SELECT COUNT(*) FROM workout_plans")
    suspend fun countPlansSync(): Int

    @Query("SELECT COUNT(*) FROM workout_sessions")
    suspend fun countSessionsSync(): Int

    @Transaction
    suspend fun restoreFullBackupAtomically(backup: TrainingBackupSerializer.ParsedBackup) {
        deleteAllWeeklyOverrides()
        deleteAllPlans()
        deleteAllSessions()
        deleteAllCustomMuscleGroups()
        deleteAllCustomExercises()
        deleteAllBodyMeasurements()

        backup.customMuscleGroups.forEach { insertCustomMuscleGroup(it) }
        backup.customExercises.forEach { insertCustomExercise(it) }
        backup.bodyMeasurements.forEach { insertBodyMeasurement(it.copy(id = 0)) }

        var anyPlanActivated = false
        var firstNonArchivedPlanId: Long? = null
        val planIdsByName = mutableMapOf<String, Long>()
        backup.plans.forEach { parsedPlan ->
            val shouldBeActive = parsedPlan.entity.isActive && !parsedPlan.entity.isArchived && !anyPlanActivated
            if (shouldBeActive) anyPlanActivated = true
            val planId = insertPlan(parsedPlan.entity.copy(isActive = shouldBeActive))
            planIdsByName[parsedPlan.entity.name] = planId
            if (firstNonArchivedPlanId == null && !parsedPlan.entity.isArchived) {
                firstNonArchivedPlanId = planId
            }
            parsedPlan.days.forEach { parsedDay ->
                val dayId = insertWorkoutDay(parsedDay.entity.copy(planId = planId))
                if (parsedDay.exercises.isNotEmpty()) {
                    insertPlannedExercises(
                        parsedDay.exercises.mapIndexed { idx, ex ->
                            ex.copy(id = 0, workoutDayId = dayId, sortOrder = idx)
                        },
                    )
                }
            }
        }
        if (!anyPlanActivated && firstNonArchivedPlanId != null) {
            activatePlan(firstNonArchivedPlanId, System.currentTimeMillis())
        }

        backup.weeklyOverrides.forEach { parsedOverride ->
            val targetPlanId = planIdsByName[parsedOverride.planName] ?: firstNonArchivedPlanId ?: return@forEach
            val overrideId = insertWeeklyOverride(
                parsedOverride.entity.copy(id = 0, planId = targetPlanId),
            )
            if (parsedOverride.exercises.isNotEmpty()) {
                insertWeeklyOverrideExercises(
                    parsedOverride.exercises.mapIndexed { idx, ex ->
                        ex.copy(id = 0, overrideId = overrideId, sortOrder = idx)
                    },
                )
            }
        }

        backup.sessions.forEach { parsedSession ->
            val sessionId = insertSession(parsedSession.entity.copy(id = 0))
            parsedSession.snapshots.forEach { parsedSnap ->
                val snapId = insertSessionSnapshot(parsedSnap.entity.copy(id = 0, sessionId = sessionId))
                parsedSnap.sets.forEach { set ->
                    insertCompletedSet(
                        set.copy(
                            id = 0,
                            sessionId = sessionId,
                            sessionExerciseId = snapId,
                        ),
                    )
                }
            }
        }
    }
}

sealed interface StartSessionDbOutcome {
    data class CreatedNew(val sessionId: Long) : StartSessionDbOutcome
    data class AlreadyActiveSameWorkout(val sessionId: Long) : StartSessionDbOutcome
    data class ConflictWithOtherActive(val activeSession: WorkoutSessionEntity) : StartSessionDbOutcome
}
