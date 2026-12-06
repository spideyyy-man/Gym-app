package com.example.data.local

import com.example.core.security.PasswordHasher
import com.example.core.time.ClockProvider
import com.example.core.time.TrainingDate
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Explicitly isolated sample & demo test account data seeder for development & interactive exploration.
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
    companion object {
        const val TEST_ACCOUNT_EMAIL = "demo.athlete@gmail.com"
        const val TEST_ACCOUNT_PASSWORD = "Train2026"
        const val TEST_ACCOUNT_DISPLAY_NAME = "MARCUS VANCE"
        const val TEST_ACCOUNT_RECOVERY_PHRASE = "iron2026"
    }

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

    /**
     * Provisions the built-in offline Test Account (`demo.athlete@gmail.com` / `Train2026`)
     * with real salted PBKDF2-HMAC-SHA256 hashing so users can either tap once to enter
     * or sign in manually with the test credentials at any time.
     */
    suspend fun ensureDemoTestAccountExists() {
        val existing = dao.getAccountByEmailSync(TEST_ACCOUNT_EMAIL)
        if (existing != null) return
        val hashed = PasswordHasher.hashPassword(TEST_ACCOUNT_PASSWORD)
        val recoveryHashed = PasswordHasher.hashPassword(TEST_ACCOUNT_RECOVERY_PHRASE)
        dao.insertAccount(
            UserAccountEntity(
                email = TEST_ACCOUNT_EMAIL,
                displayName = TEST_ACCOUNT_DISPLAY_NAME,
                passwordHash = hashed.hashBase64,
                passwordSalt = hashed.saltBase64,
                createdAtMillis = clock.currentTimeMillis(),
                recoveryHash = recoveryHashed.hashBase64,
                recoverySalt = recoveryHashed.saltBase64,
            ),
        )
    }

    /**
     * Seeds a rich, realistic 5-week multi-month training history with randomized load & rep variation,
     * two complete workout plans, a week-specific schedule override, progressive overload records,
     * honest heavier-lower-reps variety, and personal records — leaving Today ready to log!
     */
    suspend fun seedRichDemoTestAccountData() {
        ensureDemoTestAccountExists()
        dao.deleteAllSessions()
        dao.deleteAllWeeklyOverrides()
        dao.deleteAllPlans()
        dao.deleteAllBodyMeasurements()

        val today = clock.today()
        val weekStart = today.startOfIsoWeek()
        val planCreatedDate = weekStart.minusDays(35)
        val nowMillis = clock.currentTimeMillis()
        val rng = Random(nowMillis xor 0x5A17_2026L)

        dao.upsertUserProfile(
            UserProfileEntity(
                id = 1,
                displayName = TEST_ACCOUNT_DISPLAY_NAME,
                preferredUnit = WeightUnit.KG.name,
                hasUnreadNotifications = true,
                isSampleDataActive = true,
                email = TEST_ACCOUNT_EMAIL,
                isLoggedIn = true,
                onboardingCompleted = true,
            ),
        )

        val primaryPlanId = dao.insertPlan(
            WorkoutPlanEntity(
                name = "HYPERTROPHY BLOCK 04",
                description = "5-day anatomical strength & hypertrophy split with randomized 5-week progression history.",
                isActive = true,
                createdDateIso = planCreatedDate.toIsoString(),
                updatedAtMillis = nowMillis,
                isSampleData = true,
            ),
        )

        val dayConfigs = defaultDaySpecs()
        val insertedDays = insertPlanDays(primaryPlanId, dayConfigs)

        // Secondary inactive template so Plans screen showcases multi-plan switching immediately
        val secondaryPlanId = dao.insertPlan(
            WorkoutPlanEntity(
                name = "UPPER / LOWER POWER",
                description = "4-day heavy compound strength template saved for your next mesocycle.",
                isActive = false,
                createdDateIso = planCreatedDate.plusDays(7).toIsoString(),
                updatedAtMillis = nowMillis - 86_400_000L,
                isSampleData = true,
            ),
        )
        insertPlanDays(secondaryPlanId, secondaryPowerDaySpecs())

        // Add a realistic Week-Specific Schedule Override for NEXT week Monday so TRAINING 2.1's
        // independent week override feature is immediately visible in Plans
        val nextWeekStart = weekStart.plusDays(7)
        val overrideId = dao.insertWeeklyOverride(
            WeeklyScheduleOverrideEntity(
                planId = primaryPlanId,
                weekStartIso = nextWeekStart.toIsoString(),
                dayOfWeek = 1,
                title = "CHEST + BACK SPECIALIZATION",
                muscleGroupsCsv = "CHEST,BACK",
                isRestDay = false,
                estimatedDurationMinutes = 55,
                heroImageKey = "strength",
                updatedAtMillis = nowMillis,
            ),
        )
        dao.insertWeeklyOverrideExercises(
            listOf(
                WeeklyOverrideExerciseEntity(
                    overrideId = overrideId,
                    name = "Incline Dumbbell Press",
                    muscleGroup = "CHEST",
                    targetSets = 4,
                    targetReps = 8,
                    loadType = ExerciseLoadType.EXTERNAL_WEIGHT.name,
                    defaultWeight = 34.0,
                    weightUnit = WeightUnit.KG.name,
                    sortOrder = 0,
                    restSeconds = 90,
                    catalogExerciseId = "incline_dumbbell_press",
                ),
                WeeklyOverrideExerciseEntity(
                    overrideId = overrideId,
                    name = "Barbell Bent-Over Row",
                    muscleGroup = "BACK",
                    targetSets = 4,
                    targetReps = 8,
                    loadType = ExerciseLoadType.EXTERNAL_WEIGHT.name,
                    defaultWeight = 85.0,
                    weightUnit = WeightUnit.KG.name,
                    sortOrder = 1,
                    restSeconds = 120,
                    catalogExerciseId = "barbell_bent_over_row",
                ),
                WeeklyOverrideExerciseEntity(
                    overrideId = overrideId,
                    name = "Strict Pull-Up",
                    muscleGroup = "BACK",
                    targetSets = 3,
                    targetReps = 8,
                    loadType = ExerciseLoadType.BODYWEIGHT.name,
                    defaultWeight = null,
                    weightUnit = WeightUnit.KG.name,
                    sortOrder = 2,
                    restSeconds = 120,
                    catalogExerciseId = "strict_pull_up",
                ),
            ),
        )

        // Generate 5 full weeks of realistic randomized completed workouts strictly before `today`
        // so History (Weekly/Monthly/Calendar), Strength Curves (1W/1M/3M/ALL), PRs, and Streak are alive!
        val candidateOffsets = (34 downTo 1).toList()
        val selectedDates = mutableListOf<Int>()
        for (daysAgo in candidateOffsets) {
            val date = today.minusDays(daysAgo)
            val entry = insertedDays[date.dayOfWeek()] ?: continue
            if (entry.second.isRest) continue
            // Keep ~82% realistic adherence so missed days & streaks look authentic
            val keep = daysAgo <= 4 || rng.nextFloat() < 0.82f
            if (keep) selectedDates += daysAgo
        }

        selectedDates.forEachIndexed { idx, daysAgo ->
            val date = today.minusDays(daysAgo)
            val (dayId, spec) = insertedDays[date.dayOfWeek()] ?: return@forEachIndexed
            val progressRatio = 1.0 - (daysAgo.toDouble() / 35.0) // 0.0 (5 wks ago) -> 1.0 (yesterday)
            val baseDeltaKg = when {
                progressRatio < 0.25 -> -7.5
                progressRatio < 0.50 -> -5.0
                progressRatio < 0.78 -> -2.5
                else -> 0.0
            }
            // Natural randomized micro-variation in 2.5 kg steps (0 or +2.5 on recent peak sessions)
            val randomStepKg = if (progressRatio > 0.85 && rng.nextBoolean()) 2.5 else 0.0
            val repJitter = if (progressRatio > 0.75 && rng.nextFloat() < 0.35f) 1 else 0
            // Create one realistic heavier-lower-reps heavy single/triple test on a recent leg/upper day
            val heavyLowRepDemo = idx == selectedDates.lastIndex - 1

            val startedAt = nowMillis - (daysAgo * 86_400_000L) - ((1 + rng.nextInt(4)) * 3_600_000L)
            val durationSec = ((spec.estimatedMin ?: 50) + rng.nextInt(-6, 9)).coerceAtLeast(32) * 60L

            seedCompletedSession(
                planId = primaryPlanId,
                dayId = dayId,
                spec = spec,
                date = date,
                startedAtMillis = startedAt,
                durationSeconds = durationSec,
                loadDeltaKg = baseDeltaKg + randomStepKg,
                repDelta = repJitter,
                markPrOnFirstExercise = idx >= selectedDates.lastIndex - 2,
                heavierLowerRepOnSecondExercise = heavyLowRepDemo,
            )
        }
        seedSampleBodyMeasurements(today = today, nowMillis = nowMillis)
    }

    suspend fun seedSampleTrainingBlock() {
        dao.deleteAllSessions()
        dao.deleteAllPlans()
        dao.deleteAllBodyMeasurements()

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

        val insertedDays = insertPlanDays(planId, defaultDaySpecs())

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
        seedSampleBodyMeasurements(today = today, nowMillis = nowMillis)
    }

    suspend fun clearAllDataToCleanSlate() {
        dao.deleteAllSessions()
        dao.deleteAllWeeklyOverrides()
        dao.deleteAllPlans()
        dao.deleteAllCustomExercises()
        dao.deleteAllCustomMuscleGroups()
        dao.deleteAllBodyMeasurements()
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

    private suspend fun insertPlanDays(
        planId: Long,
        dayConfigs: List<DaySpec>,
    ): Map<Int, Pair<Long, DaySpec>> {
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
        return insertedDays
    }

    private fun defaultDaySpecs(): List<DaySpec> = listOf(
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

    private fun secondaryPowerDaySpecs(): List<DaySpec> = listOf(
        DaySpec(
            dow = 1,
            title = "UPPER HEAVY COMPOUND",
            muscles = listOf("CHEST", "BACK", "SHOULDERS"),
            isRest = false,
            estimatedMin = 55,
            heroKey = "strength",
            exercises = listOf(
                ExSpec("Barbell Bench Press", "CHEST", 5, 5, ExerciseLoadType.EXTERNAL_WEIGHT, 90.0, 150, "barbell_bench_press"),
                ExSpec("Barbell Bent-Over Row", "BACK", 4, 6, ExerciseLoadType.EXTERNAL_WEIGHT, 85.0, 120, "barbell_bent_over_row"),
                ExSpec("Standing Overhead Press", "SHOULDERS", 4, 6, ExerciseLoadType.EXTERNAL_WEIGHT, 55.0, 120, "standing_overhead_press"),
            ),
        ),
        DaySpec(
            dow = 2,
            title = "LOWER SQUAT & HINGE",
            muscles = listOf("LEGS", "CORE"),
            isRest = false,
            estimatedMin = 55,
            heroKey = "strength",
            exercises = listOf(
                ExSpec("High-Bar Back Squat", "LEGS", 5, 5, ExerciseLoadType.EXTERNAL_WEIGHT, 125.0, 150, "high_bar_back_squat"),
                ExSpec("Romanian Deadlift", "LEGS", 4, 6, ExerciseLoadType.EXTERNAL_WEIGHT, 105.0, 120, "romanian_deadlift"),
            ),
        ),
        DaySpec(dow = 3, title = "RECOVERY", muscles = emptyList(), isRest = true, estimatedMin = null, heroKey = "recovery", exercises = emptyList()),
        DaySpec(
            dow = 4,
            title = "UPPER VOLUME & ARMS",
            muscles = listOf("CHEST", "BACK", "ARMS"),
            isRest = false,
            estimatedMin = 50,
            heroKey = "strength",
            exercises = listOf(
                ExSpec("Incline Dumbbell Press", "CHEST", 4, 10, ExerciseLoadType.EXTERNAL_WEIGHT, 34.0, 90, "incline_dumbbell_press"),
                ExSpec("Strict Pull-Up", "BACK", 4, 8, ExerciseLoadType.BODYWEIGHT, null, 120, "strict_pull_up"),
                ExSpec("Dumbbell Bicep Curl", "ARMS", 3, 12, ExerciseLoadType.EXTERNAL_WEIGHT, 18.0, 60, "dumbbell_bicep_curl"),
            ),
        ),
        DaySpec(
            dow = 5,
            title = "LOWER HYPERTROPHY",
            muscles = listOf("LEGS", "CORE"),
            isRest = false,
            estimatedMin = 50,
            heroKey = "strength",
            exercises = listOf(
                ExSpec("Barbell Hip Thrust", "LEGS", 4, 10, ExerciseLoadType.EXTERNAL_WEIGHT, 135.0, 120, "barbell_hip_thrust"),
                ExSpec("Bulgarian Split Squat", "LEGS", 3, 10, ExerciseLoadType.EXTERNAL_WEIGHT, 30.0, 90, "bulgarian_split_squat"),
            ),
        ),
        DaySpec(dow = 6, title = "REST", muscles = emptyList(), isRest = true, estimatedMin = null, heroKey = "recovery", exercises = emptyList()),
        DaySpec(dow = 7, title = "REST", muscles = emptyList(), isRest = true, estimatedMin = null, heroKey = "recovery", exercises = emptyList()),
    )

    private suspend fun seedCompletedSession(
        planId: Long,
        dayId: Long,
        spec: DaySpec,
        date: TrainingDate,
        startedAtMillis: Long,
        durationSeconds: Long,
        loadDeltaKg: Double,
        repDelta: Int = 0,
        markPrOnFirstExercise: Boolean,
        heavierLowerRepOnSecondExercise: Boolean = false,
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
            val isHeavierLowRep = heavierLowerRepOnSecondExercise && exIdx == 1 && ex.defaultWeight != null
            val adjustedWeight = ex.defaultWeight?.let { base ->
                val raw = if (isHeavierLowRep) base + 7.5 else base + loadDeltaKg
                val snapped = (raw * 2.0).roundToInt() / 2.0
                snapped.coerceAtLeast(5.0)
            }
            val repsForSet = if (isHeavierLowRep) {
                (ex.reps - 4).coerceAtLeast(3)
            } else {
                (ex.reps + repDelta).coerceAtLeast(4)
            }
            for (setNum in 1..ex.sets) {
                val isPr = markPrOnFirstExercise && exIdx == 0 && setNum == ex.sets
                dao.insertCompletedSet(
                    CompletedSetEntity(
                        sessionId = sessionId,
                        sessionExerciseId = snapshotId,
                        setNumber = setNum,
                        reps = repsForSet,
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

    private suspend fun seedSampleBodyMeasurements(
        today: TrainingDate,
        nowMillis: Long,
    ) {
        data class CheckIn(
            val daysAgo: Int,
            val weightKg: Double,
            val bodyFat: Double,
            val waistCm: Double,
            val chestCm: Double,
            val armsCm: Double,
            val notes: String,
        )
        val entries = listOf(
            CheckIn(35, 81.8, 15.4, 84.0, 104.5, 38.6, "Mesocycle baseline check-in"),
            CheckIn(28, 81.4, 15.1, 83.6, 104.7, 38.7, "Morning fasted weigh-in"),
            CheckIn(21, 81.1, 14.9, 83.2, 104.9, 38.8, "Energy high, strong recovery"),
            CheckIn(14, 80.7, 14.6, 82.8, 105.2, 39.0, "Mid-block recomposition progress"),
            CheckIn(7, 80.5, 14.4, 82.5, 105.4, 39.1, "Leanest waist check-in of block"),
            CheckIn(1, 80.2, 14.2, 82.2, 105.6, 39.2, "Peak conditioning · lifts still climbing"),
        )
        entries.forEach { item ->
            dao.insertBodyMeasurement(
                BodyMeasurementEntity(
                    recordedDateIso = today.minusDays(item.daysAgo).toIsoString(),
                    weightKg = item.weightKg,
                    bodyFatPercent = item.bodyFat,
                    waistCm = item.waistCm,
                    chestCm = item.chestCm,
                    armsCm = item.armsCm,
                    notes = item.notes,
                    recordedAtMillis = nowMillis - (item.daysAgo * 86_400_000L),
                    isSampleData = true,
                ),
            )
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

