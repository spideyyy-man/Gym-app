package com.example.data.local

import com.example.core.time.ClockProvider
import com.example.core.time.TrainingDate

/**
 * Explicitly isolated sample data seeder for development & interactive exploration.
 * Tagged via `isSampleData = true` and `UserProfileEntity.isSampleDataActive = true`,
 * with full support to reset or clear completely into a clean real-user slate.
 *
 * Notice: ZERO statistics are hardcoded. Every dashboard number is computed dynamically
 * from the real Room tables populated here (or created by the user).
 */
class SampleDataSeeder(
    private val dao: TrainingDao,
    private val clock: ClockProvider,
) {
    suspend fun ensureInitializedOnFirstLaunch() {
        val existingProfile = dao.getUserProfileSync()
        if (existingProfile != null) return

        dao.upsertUserProfile(
            UserProfileEntity(
                id = 1,
                displayName = "ATHLETE",
                preferredUnit = WeightUnit.KG.name,
                hasUnreadNotifications = false,
                isSampleDataActive = false,
                email = "",
                isLoggedIn = false,
                onboardingCompleted = false,
            ),
        )
    }

    suspend fun seedSampleTrainingBlock() {
        dao.deleteAllSessions()
        dao.deleteAllPlans()

        val today = clock.today()
        val weekStart = today.startOfIsoWeek()
        val planCreatedDate = weekStart.minusDays(7)
        val nowMillis = clock.currentTimeMillis()
        val existing = dao.getUserProfileSync()

        dao.upsertUserProfile(
            UserProfileEntity(
                id = 1,
                displayName = existing?.displayName?.takeIf { it.isNotBlank() && it != "ATHLETE" } ?: "ALEX",
                preferredUnit = existing?.preferredUnit ?: WeightUnit.KG.name,
                hasUnreadNotifications = true,
                isSampleDataActive = true,
                email = existing?.email?.ifBlank { "alex.athlete@gmail.com" } ?: "alex.athlete@gmail.com",
                isLoggedIn = true,
                onboardingCompleted = true,
            ),
        )

        val planId = dao.insertPlan(
            WorkoutPlanEntity(
                name = "HYPERTROPHY BLOCK 04",
                description = "5-day anatomical strength & hypertrophy split with 2 scheduled recovery days.",
                isActive = true,
                createdDateIso = planCreatedDate.toIsoString(),
                updatedAtMillis = nowMillis,
                isSampleData = true,
            ),
        )

        val dayConfigs = listOf(
            DaySpec(
                dow = 1,
                title = "CHEST, SHOULDERS & ARMS",
                muscles = listOf("CHEST", "SHOULDERS", "ARMS"),
                isRest = false,
                estimatedMin = 55,
                heroKey = "strength",
                exercises = listOf(
                    ExSpec("Barbell Bench Press", "CHEST", 4, 6, ExerciseLoadType.EXTERNAL_WEIGHT, 85.0, 120, "barbell_bench_press"),
                    ExSpec("Standing Overhead Press", "SHOULDERS", 4, 8, ExerciseLoadType.EXTERNAL_WEIGHT, 52.5, 120, "standing_overhead_press"),
                    ExSpec("Incline Dumbbell Press", "CHEST", 3, 10, ExerciseLoadType.EXTERNAL_WEIGHT, 32.0, 90, "incline_dumbbell_press"),
                    ExSpec("Chest-Lean Parallel Dips", "CHEST", 3, 10, ExerciseLoadType.BODYWEIGHT, null, 90, "chest_lean_dips"),
                    ExSpec("Dumbbell Lateral Raise", "SHOULDERS", 3, 15, ExerciseLoadType.EXTERNAL_WEIGHT, 12.5, 60, "dumbbell_lateral_raise"),
                ),
            ),
            DaySpec(
                dow = 2,
                title = "LEGS & CORE STRENGTH",
                muscles = listOf("LEGS", "CORE"),
                isRest = false,
                estimatedMin = 60,
                heroKey = "strength",
                exercises = listOf(
                    ExSpec("High-Bar Back Squat", "LEGS", 4, 5, ExerciseLoadType.EXTERNAL_WEIGHT, 120.0, 150, "high_bar_back_squat"),
                    ExSpec("Romanian Deadlift", "LEGS", 4, 8, ExerciseLoadType.EXTERNAL_WEIGHT, 100.0, 120, "romanian_deadlift"),
                    ExSpec("Bulgarian Split Squat", "LEGS", 3, 10, ExerciseLoadType.EXTERNAL_WEIGHT, 28.0, 90, "bulgarian_split_squat"),
                    ExSpec("Hanging Leg Raise", "CORE", 3, 12, ExerciseLoadType.BODYWEIGHT, null, 60, "hanging_leg_raise"),
                ),
            ),
            DaySpec(
                dow = 3,
                title = "ACTIVE RECOVERY",
                muscles = emptyList(),
                isRest = true,
                estimatedMin = null,
                heroKey = "recovery",
                exercises = emptyList(),
            ),
            DaySpec(
                dow = 4,
                title = "BACK, REAR DELTS & ARMS",
                muscles = listOf("BACK", "SHOULDERS", "ARMS"),
                isRest = false,
                estimatedMin = 50,
                heroKey = "strength",
                exercises = listOf(
                    ExSpec("Strict Pull-Up", "BACK", 4, 6, ExerciseLoadType.BODYWEIGHT, null, 120, "strict_pull_up"),
                    ExSpec("Barbell Bent-Over Row", "BACK", 4, 8, ExerciseLoadType.EXTERNAL_WEIGHT, 82.5, 120, "barbell_bent_over_row"),
                    ExSpec("Chest-Supported DB Row", "BACK", 3, 10, ExerciseLoadType.EXTERNAL_WEIGHT, 34.0, 90, "chest_supported_db_row"),
                    ExSpec("Rope Face Pull", "SHOULDERS", 3, 15, ExerciseLoadType.EXTERNAL_WEIGHT, 22.5, 60, "rope_face_pull"),
                    ExSpec("Dumbbell Bicep Curl", "ARMS", 3, 10, ExerciseLoadType.EXTERNAL_WEIGHT, 18.0, 60, "dumbbell_bicep_curl"),
                ),
            ),
            DaySpec(
                dow = 5,
                title = "HAMSTRINGS, GLUTES & CALVES",
                muscles = listOf("LEGS", "BACK"),
                isRest = false,
                estimatedMin = 55,
                heroKey = "strength",
                exercises = listOf(
                    ExSpec("Barbell Hip Thrust", "LEGS", 4, 8, ExerciseLoadType.EXTERNAL_WEIGHT, 130.0, 120, "barbell_hip_thrust"),
                    ExSpec("High-Bar Back Squat", "LEGS", 3, 8, ExerciseLoadType.EXTERNAL_WEIGHT, 110.0, 120, "high_bar_back_squat"),
                    ExSpec("Back Hyperextension", "BACK", 3, 12, ExerciseLoadType.BODYWEIGHT, null, 75, "back_hyperextension"),
                    ExSpec("Standing Calf Raise", "LEGS", 4, 12, ExerciseLoadType.EXTERNAL_WEIGHT, 70.0, 60, "standing_calf_raise"),
                ),
            ),
            DaySpec(
                dow = 6,
                title = "CHEST, BACK & CORE POWER",
                muscles = listOf("CHEST", "BACK", "CORE"),
                isRest = false,
                estimatedMin = 45,
                heroKey = "strength",
                exercises = listOf(
                    ExSpec("Barbell Bench Press", "CHEST", 4, 6, ExerciseLoadType.EXTERNAL_WEIGHT, 82.5, 120, "barbell_bench_press"),
                    ExSpec("Kettlebell Swing", "LEGS", 4, 15, ExerciseLoadType.EXTERNAL_WEIGHT, 24.0, 75, "kettlebell_swing"),
                    ExSpec("Cable Woodchop", "CORE", 3, 12, ExerciseLoadType.EXTERNAL_WEIGHT, 20.0, 60, "cable_woodchop"),
                    ExSpec("Pallof Press", "CORE", 3, 12, ExerciseLoadType.EXTERNAL_WEIGHT, 15.0, 60, "pallof_press"),
                ),
            ),
            DaySpec(
                dow = 7,
                title = "FULL REST",
                muscles = emptyList(),
                isRest = true,
                estimatedMin = null,
                heroKey = "recovery",
                exercises = emptyList(),
            ),
        )

        val insertedDays = mutableMapOf<Int, Pair<Long, DaySpec>>()
        for ((index, spec) in dayConfigs.withIndex()) {
            val dayId = dao.insertWorkoutDay(
                WorkoutDayEntity(
                    planId = planId,
                    dayOfWeek = spec.dow,
                    title = spec.title,
                    muscleGroupsCsv = spec.muscles.joinToString(","),
                    isRestDay = spec.isRest,
                    estimatedDurationMinutes = spec.estimatedMin,
                    heroImageKey = spec.heroKey,
                    sortOrder = index,
                ),
            )
            if (spec.exercises.isNotEmpty()) {
                dao.insertPlannedExercises(
                    spec.exercises.mapIndexed { exIndex, ex ->
                        PlannedExerciseEntity(
                            workoutDayId = dayId,
                            name = ex.name,
                            muscleGroup = ex.muscleGroup,
                            targetSets = ex.sets,
                            targetReps = ex.reps,
                            loadType = ex.loadType.name,
                            defaultWeight = ex.defaultWeight,
                            weightUnit = WeightUnit.KG.name,
                            sortOrder = exIndex,
                            restSeconds = ex.restSeconds,
                            catalogExerciseId = ex.catalogExerciseId,
                        )
                    },
                )
            }
            insertedDays[spec.dow] = dayId to spec
        }

        // Seed realistic historical completed sessions (last week + earlier this week)
        // Strictly before `today` so Today stays ready as a Scheduled session (or Rest if today is Wed/Sun).
        val pastDayOffsets = listOf(11, 8, 6, 4, 2, 1)

        pastDayOffsets.forEachIndexed { idx, daysAgo ->
            val date = today.minusDays(daysAgo)
            val dayEntry = insertedDays[date.dayOfWeek()] ?: return@forEachIndexed
            val (dayId, spec) = dayEntry
            if (spec.isRest) return@forEachIndexed
            // Leave one earlier day unlogged if today is late in the week so missed-day timeline treatment is visible naturally
            if (idx == 3 && date >= weekStart && today.dayOfWeek() >= 4) return@forEachIndexed

            val startedAt = nowMillis - (daysAgo * 86_400_000L) - 3_600_000L
            val durationSec = ((spec.estimatedMin ?: 48) * 60L) - (idx * 120L)
            // Progressive overload curve: older sessions slightly lighter than recent sessions
            val loadProgressionDelta = if (daysAgo >= 7) -5.0 else if (daysAgo >= 4) -2.5 else 0.0
            seedCompletedSession(
                planId = planId,
                dayId = dayId,
                spec = spec,
                date = date,
                startedAtMillis = startedAt,
                durationSeconds = durationSec,
                loadDeltaKg = loadProgressionDelta,
                markPrOnFirstExercise = idx == pastDayOffsets.lastIndex,
            )
        }
    }

    suspend fun clearAllDataToCleanSlate() {
        dao.deleteAllSessions()
        dao.deleteAllPlans()
        dao.deleteAllCustomExercises()
        dao.deleteAllCustomMuscleGroups()
        val existing = dao.getUserProfileSync()
        dao.upsertUserProfile(
            UserProfileEntity(
                id = 1,
                displayName = existing?.displayName ?: "ATHLETE",
                preferredUnit = existing?.preferredUnit ?: WeightUnit.KG.name,
                hasUnreadNotifications = false,
                isSampleDataActive = false,
                email = existing?.email ?: "",
                isLoggedIn = existing?.isLoggedIn ?: false,
                onboardingCompleted = existing?.onboardingCompleted ?: false,
            ),
        )
    }

    private suspend fun seedCompletedSession(
        planId: Long,
        dayId: Long,
        spec: DaySpec,
        date: TrainingDate,
        startedAtMillis: Long,
        durationSeconds: Long,
        loadDeltaKg: Double,
        markPrOnFirstExercise: Boolean,
    ) {
        val sessionId = dao.insertSession(
            WorkoutSessionEntity(
                sourcePlanId = planId,
                sourceWorkoutDayId = dayId,
                scheduledDateIso = date.toIsoString(),
                snapshotTitle = spec.title,
                snapshotMuscleGroupsCsv = spec.muscles.joinToString(","),
                snapshotHeroImageKey = spec.heroKey,
                status = SessionStatus.COMPLETED.name,
                startedAtMillis = startedAtMillis,
                completedAtMillis = startedAtMillis + durationSeconds * 1000L,
                durationSeconds = durationSeconds,
                currentExerciseIndex = spec.exercises.lastIndex.coerceAtLeast(0),
                isSampleData = true,
            ),
        )

        val snapshotIds = dao.insertSessionSnapshots(
            spec.exercises.mapIndexed { idx, ex ->
                SessionExerciseSnapshotEntity(
                    sessionId = sessionId,
                    sourcePlannedExerciseId = null,
                    exerciseName = ex.name,
                    muscleGroup = ex.muscleGroup,
                    targetSets = ex.sets,
                    targetReps = ex.reps,
                    loadType = ex.loadType.name,
                    defaultWeight = ex.defaultWeight,
                    weightUnit = WeightUnit.KG.name,
                    sortOrder = idx,
                    restSeconds = ex.restSeconds,
                    catalogExerciseId = ex.catalogExerciseId,
                    isSkipped = false,
                )
            },
        )

        spec.exercises.forEachIndexed { exIdx, ex ->
            val snapshotId = snapshotIds.getOrNull(exIdx) ?: return@forEachIndexed
            val adjustedWeight = ex.defaultWeight?.let { base -> (base + loadDeltaKg).coerceAtLeast(5.0) }
            for (setNum in 1..ex.sets) {
                val isPr = markPrOnFirstExercise && exIdx == 0 && setNum == ex.sets
                dao.insertCompletedSet(
                    CompletedSetEntity(
                        sessionId = sessionId,
                        sessionExerciseId = snapshotId,
                        setNumber = setNum,
                        reps = ex.reps,
                        weight = adjustedWeight,
                        weightUnit = WeightUnit.KG.name,
                        loadType = ex.loadType.name,
                        isPersonalRecord = isPr,
                        completedAtMillis = startedAtMillis + (exIdx * 420_000L) + (setNum * 90_000L),
                    ),
                )
            }
        }
    }

    private data class DaySpec(
        val dow: Int,
        val title: String,
        val muscles: List<String>,
        val isRest: Boolean,
        val estimatedMin: Int?,
        val heroKey: String,
        val exercises: List<ExSpec>,
    )

    private data class ExSpec(
        val name: String,
        val muscleGroup: String,
        val sets: Int,
        val reps: Int,
        val loadType: ExerciseLoadType,
        val defaultWeight: Double?,
        val restSeconds: Int,
        val catalogExerciseId: String?,
    )
}
