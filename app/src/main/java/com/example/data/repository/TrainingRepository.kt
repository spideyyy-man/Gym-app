package com.example.data.repository

import com.example.core.security.PasswordHasher
import com.example.core.time.ClockProvider
import com.example.core.time.TrainingDate
import com.example.data.local.BodyMeasurementEntity
import com.example.data.local.CompletedSetEntity
import com.example.data.local.CustomExerciseEntity
import com.example.data.local.CustomMuscleGroupEntity
import com.example.data.local.ExerciseLoadType
import com.example.data.local.PlannedExerciseEntity
import com.example.data.local.SampleDataSeeder
import com.example.data.local.SessionExerciseSnapshotEntity
import com.example.data.local.SessionStatus
import com.example.data.local.SetType
import com.example.data.local.StartSessionDbOutcome
import com.example.data.local.TrainingBackupSerializer
import com.example.data.local.TrainingDao
import com.example.data.local.UserAccountEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.WeeklyOverrideExerciseEntity
import com.example.data.local.WeeklyScheduleOverrideEntity
import com.example.data.local.WeightUnit
import com.example.data.local.WorkoutDayEntity
import com.example.data.local.WorkoutPlanEntity
import com.example.domain.model.AuthResult
import com.example.domain.model.BackupRestoreResult
import com.example.domain.model.BodyMeasurementRecord
import com.example.domain.model.CompletedSetRecord
import com.example.domain.model.CustomMuscleGroup
import com.example.domain.model.DayMuscleAssignmentSpec
import com.example.domain.model.EquipmentCategory
import com.example.domain.model.ExerciseAnimationPose
import com.example.domain.model.ExerciseDefinition
import com.example.domain.model.ExerciseDifficulty
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.MovementClassification
import com.example.domain.model.PlannedExercise
import com.example.domain.model.PresetMuscleGroup
import com.example.domain.model.PresetMuscleSubgroup
import com.example.domain.model.SessionExerciseSnapshot
import com.example.domain.model.SessionPlanSyncPreview
import com.example.domain.model.StartWorkoutResult
import com.example.domain.model.UserProfile
import com.example.domain.model.WeeklyDayOverride
import com.example.domain.model.WorkoutDayPlan
import com.example.domain.model.WorkoutPlan
import com.example.domain.model.WorkoutSessionRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DashboardRawData(
    val userProfile: UserProfile,
    val activePlan: WorkoutPlan?,
    val allSessions: List<WorkoutSessionRecord>,
    val allPlans: List<WorkoutPlan> = emptyList(),
    val customMuscleGroups: List<CustomMuscleGroup> = emptyList(),
    val customExercises: List<ExerciseDefinition> = emptyList(),
    val weeklyOverrides: List<WeeklyDayOverride> = emptyList(),
)

/**
 * Single source of truth for TRAINING local persistence.
 *
 * Guarantees:
 * - Offline-safe reactive Room flows.
 * - Atomic, mutex-guarded Start Workout preventing duplicate sessions on rapid taps.
 * - Immutable historical session snapshots independent of future plan edits.
 * - User custom muscles & exercises stored cleanly apart from the immutable preset catalogue.
 * - Instantaneous set logging with zero artificial delay.
 */
class TrainingRepository(
    private val dao: TrainingDao,
    private val clock: ClockProvider,
    private val seeder: SampleDataSeeder = SampleDataSeeder(dao, clock),
) {
    fun currentTimeMillis(): Long = clock.currentTimeMillis()
    private val startSessionMutex = Mutex()

    suspend fun initializeIfNeeded() {
        seeder.ensureInitializedOnFirstLaunch()
    }

    fun observeUserProfile(): Flow<UserProfile?> =
        dao.observeUserProfile().map { entity -> entity?.toDomain() }

    suspend fun hasAnyRegisteredAccount(): Boolean =
        dao.countAccountsExcludingEmailSync(SampleDataSeeder.TEST_ACCOUNT_EMAIL) > 0

    /**
     * One-tap entry into the built-in offline Test Account (`demo.athlete@gmail.com` / `Train2026`),
     * automatically populating 5 weeks of realistic randomized workout data, PRs, and schedule overrides.
     */
    suspend fun signInAsDemoTestAccount(regenerateRandomData: Boolean = false): AuthResult {
        seeder.ensureDemoTestAccountExists()
        val hasPlans = dao.countPlansSync() > 0
        val hasSessions = dao.countSessionsSync() > 0
        val currentProfile = dao.getUserProfileSync()
        val shouldSeed = regenerateRandomData ||
            !hasPlans ||
            !hasSessions ||
            currentProfile?.email != SampleDataSeeder.TEST_ACCOUNT_EMAIL

        if (shouldSeed) {
            seeder.seedRichDemoTestAccountData()
        } else {
            dao.upsertUserProfile(
                currentProfile.copy(
                    displayName = SampleDataSeeder.TEST_ACCOUNT_DISPLAY_NAME,
                    email = SampleDataSeeder.TEST_ACCOUNT_EMAIL,
                    isLoggedIn = true,
                    onboardingCompleted = true,
                    isSampleDataActive = true,
                ),
            )
        }
        return AuthResult.Success(needsOnboarding = false)
    }

    /**
     * Registers a new local Gmail + Password account with salted PBKDF2-HMAC-SHA256 hashing.
     * Signs the user in immediately and routes them to the clean guided setup wizard.
     */
    suspend fun signUpWithGmail(
        displayName: String,
        gmail: String,
        password: String,
        recoveryCode: String = "",
    ): AuthResult {
        val cleanName = displayName.trim().take(40)
        if (cleanName.length < 2) {
            return AuthResult.Error("Enter your name (at least 2 characters).")
        }
        PasswordHasher.validateGmail(gmail)?.let { return AuthResult.Error(it) }
        PasswordHasher.validatePassword(password)?.let { return AuthResult.Error(it) }

        val cleanRecovery = recoveryCode.trim().lowercase()
        if (cleanRecovery.isNotEmpty() && cleanRecovery.length < 4) {
            return AuthResult.Error("Recovery phrase must be at least 4 characters (or leave blank).")
        }

        val normalizedEmail = PasswordHasher.normalizeGmail(gmail)
        if (normalizedEmail == SampleDataSeeder.TEST_ACCOUNT_EMAIL) {
            return AuthResult.Error("This Gmail is reserved for the built-in Test Account. Sign in with it instead.")
        }
        val existingAccount = dao.getAccountByEmailSync(normalizedEmail)
        if (existingAccount != null) {
            return AuthResult.Error("An account with this Gmail already exists. Sign in instead.")
        }

        // If user previously explored the built-in Test Account, clear sample data so personal account starts spotless
        val currentProfileBefore = dao.getUserProfileSync()
        if (currentProfileBefore?.isSampleDataActive == true) {
            seeder.clearAllDataToCleanSlate()
        }

        val hashed = PasswordHasher.hashPassword(password)
        val recoveryHashed = if (cleanRecovery.isNotEmpty()) {
            PasswordHasher.hashPassword(cleanRecovery)
        } else null
        val formattedName = cleanName.uppercase()

        dao.insertAccount(
            UserAccountEntity(
                email = normalizedEmail,
                displayName = formattedName,
                passwordHash = hashed.hashBase64,
                passwordSalt = hashed.saltBase64,
                createdAtMillis = clock.currentTimeMillis(),
                recoveryHash = recoveryHashed?.hashBase64 ?: "",
                recoverySalt = recoveryHashed?.saltBase64 ?: "",
            ),
        )

        val currentProfile = dao.getUserProfileSync()
        dao.upsertUserProfile(
            UserProfileEntity(
                id = 1,
                displayName = formattedName,
                preferredUnit = currentProfile?.preferredUnit ?: WeightUnit.KG.name,
                hasUnreadNotifications = false,
                isSampleDataActive = false,
                email = normalizedEmail,
                isLoggedIn = true,
                onboardingCompleted = false,
            ),
        )
        return AuthResult.Success(needsOnboarding = true)
    }

    /**
     * Password-free local guest start for lifters who want to start training immediately on this device
     * without entering an email or creating a password.
     */
    suspend fun startLocalGuestMode(): AuthResult {
        val currentProfile = dao.getUserProfileSync()
        if (currentProfile?.isSampleDataActive == true) {
            seeder.clearAllDataToCleanSlate()
        }
        dao.upsertUserProfile(
            UserProfileEntity(
                id = 1,
                displayName = currentProfile?.displayName?.takeIf { it.isNotBlank() && it != SampleDataSeeder.TEST_ACCOUNT_DISPLAY_NAME } ?: "ATHLETE",
                preferredUnit = currentProfile?.preferredUnit ?: WeightUnit.KG.name,
                hasUnreadNotifications = false,
                isSampleDataActive = false,
                email = "",
                isLoggedIn = true,
                onboardingCompleted = false,
            ),
        )
        return AuthResult.Success(needsOnboarding = true)
    }

    /**
     * Offline local password reset using the user's salted PBKDF2-hashed recovery phrase.
     */
    suspend fun resetPasswordWithRecovery(
        gmail: String,
        recoveryCode: String,
        newPassword: String,
    ): AuthResult {
        PasswordHasher.validateGmail(gmail)?.let { return AuthResult.Error(it) }
        val cleanRecovery = recoveryCode.trim().lowercase()
        if (cleanRecovery.length < 4) {
            return AuthResult.Error("Enter your recovery phrase (at least 4 characters).")
        }
        PasswordHasher.validatePassword(newPassword)?.let { return AuthResult.Error(it) }

        val normalizedEmail = PasswordHasher.normalizeGmail(gmail)
        if (normalizedEmail == SampleDataSeeder.TEST_ACCOUNT_EMAIL) {
            seeder.ensureDemoTestAccountExists()
        }
        val account = dao.getAccountByEmailSync(normalizedEmail)
            ?: return AuthResult.Error("Unable to verify Gmail and recovery phrase.")

        if (account.recoveryHash.isBlank() || account.recoverySalt.isBlank()) {
            return AuthResult.Error("No recovery phrase was set for this local account.")
        }

        val recoveryValid = PasswordHasher.verifyPassword(
            password = cleanRecovery,
            expectedHashBase64 = account.recoveryHash,
            saltBase64 = account.recoverySalt,
        )
        if (!recoveryValid) {
            return AuthResult.Error("Unable to verify Gmail and recovery phrase.")
        }

        val newHashed = PasswordHasher.hashPassword(newPassword)
        dao.updateAccountPassword(
            email = normalizedEmail,
            passwordHash = newHashed.hashBase64,
            passwordSalt = newHashed.saltBase64,
        )
        return AuthResult.Success(needsOnboarding = false)
    }

    suspend fun updateRecoveryPhrase(recoveryCode: String): AuthResult {
        val cleanRecovery = recoveryCode.trim().lowercase()
        if (cleanRecovery.length < 4) {
            return AuthResult.Error("Recovery phrase must be at least 4 characters.")
        }
        val profile = dao.getUserProfileSync()
            ?: return AuthResult.Error("No active account found.")
        if (profile.email.isBlank()) {
            return AuthResult.Error("Sign in to update your recovery phrase.")
        }
        val hashed = PasswordHasher.hashPassword(cleanRecovery)
        dao.updateAccountRecovery(profile.email, hashed.hashBase64, hashed.saltBase64)
        return AuthResult.Success(needsOnboarding = false)
    }

    /**
     * Authenticates an existing local Gmail + Password account using constant-time hash verification.
     * Supports the built-in Test Account (`demo.athlete@gmail.com` / `Train2026`) out of the box.
     */
    suspend fun signInWithGmail(
        gmail: String,
        password: String,
    ): AuthResult {
        PasswordHasher.validateGmail(gmail)?.let { return AuthResult.Error(it) }
        if (password.isEmpty()) {
            return AuthResult.Error("Enter your password.")
        }

        val normalizedEmail = PasswordHasher.normalizeGmail(gmail)
        if (normalizedEmail == SampleDataSeeder.TEST_ACCOUNT_EMAIL) {
            seeder.ensureDemoTestAccountExists()
        }

        val account = dao.getAccountByEmailSync(normalizedEmail)
            ?: return AuthResult.Error("Invalid Gmail or password.")

        val verified = PasswordHasher.verifyPassword(
            password = password,
            expectedHashBase64 = account.passwordHash,
            saltBase64 = account.passwordSalt,
        )
        if (!verified) {
            return AuthResult.Error("Invalid Gmail or password.")
        }

        if (normalizedEmail == SampleDataSeeder.TEST_ACCOUNT_EMAIL) {
            return signInAsDemoTestAccount(regenerateRandomData = false)
        }

        val currentProfile = dao.getUserProfileSync()
        val alreadyOnboarded = (currentProfile?.email == normalizedEmail && currentProfile.onboardingCompleted) ||
            (currentProfile?.isSampleDataActive != true && dao.countPlansSync() > 0)

        dao.upsertUserProfile(
            UserProfileEntity(
                id = 1,
                displayName = account.displayName,
                preferredUnit = currentProfile?.preferredUnit ?: WeightUnit.KG.name,
                hasUnreadNotifications = currentProfile?.hasUnreadNotifications ?: false,
                isSampleDataActive = false,
                email = normalizedEmail,
                isLoggedIn = true,
                onboardingCompleted = alreadyOnboarded,
            ),
        )
        return AuthResult.Success(needsOnboarding = !alreadyOnboarded)
    }

    /**
     * Completes first-time guided setup after sign-up or local guest entry, persisting user preferences,
     * optional dated body measurements (height / bodyweight), and activating the generated or chosen schedule.
     */
    suspend fun completeOnboarding(
        displayName: String,
        preferredUnit: WeightUnit,
        selectedTemplate: PlanTemplate?,
        buildFromScratch: Boolean,
        customPlanName: String = "",
        heightCm: Double? = null,
        bodyWeightKg: Double? = null,
        trainingFrequency: String = "",
        trainingGoal: String = "",
        experienceLevel: String = "",
        equipmentPreference: String = "",
        generatedRoutine: com.example.domain.usecase.GeneratedWeeklyRoutine? = null,
    ) {
        val existing = dao.getUserProfileSync()
        val formattedName = displayName.trim().take(40).ifBlank { existing?.displayName ?: "ATHLETE" }.uppercase()
        val activeEmail = existing?.email ?: ""

        if (activeEmail.isNotBlank()) {
            dao.updateAccountDisplayName(activeEmail, formattedName)
        }

        dao.upsertUserProfile(
            UserProfileEntity(
                id = 1,
                displayName = formattedName,
                preferredUnit = preferredUnit.name,
                hasUnreadNotifications = false,
                isSampleDataActive = false,
                email = activeEmail,
                isLoggedIn = true,
                onboardingCompleted = true,
                trainingFrequency = trainingFrequency.trim().take(40),
                trainingGoal = trainingGoal.trim().take(40),
                experienceLevel = experienceLevel.trim().take(40),
                equipmentPreference = equipmentPreference.trim().take(40),
            ),
        )

        if (heightCm != null || bodyWeightKg != null) {
            logBodyMeasurement(
                recordedDate = clock.today(),
                weightKg = bodyWeightKg,
                heightCm = heightCm,
                bodyFatPercent = null,
                waistCm = null,
                chestCm = null,
                armsCm = null,
                notes = "Initial check-in",
            )
        }

        when {
            generatedRoutine != null -> {
                createPlanFromGeneratedRoutine(
                    routine = generatedRoutine,
                    customPlanName = customPlanName,
                    preferredUnit = preferredUnit,
                )
            }
            selectedTemplate != null -> {
                createStandardAthleticPlan(
                    planName = customPlanName.ifBlank { selectedTemplate.label },
                    description = selectedTemplate.tagline,
                    template = selectedTemplate,
                )
            }
            buildFromScratch -> {
                createBlankScratchPlan(
                    planName = customPlanName.ifBlank { "MY TRAINING PLAN" },
                    description = "Custom anatomical plan created during setup.",
                )
            }
        }
    }

    suspend fun createPlanFromGeneratedRoutine(
        routine: com.example.domain.usecase.GeneratedWeeklyRoutine,
        customPlanName: String = "",
        preferredUnit: WeightUnit = WeightUnit.KG,
    ): Long {
        val now = clock.currentTimeMillis()
        dao.deactivateAllPlans()
        val planId = dao.insertPlan(
            WorkoutPlanEntity(
                name = customPlanName.trim().ifBlank { routine.planName }.uppercase(),
                description = routine.description,
                isActive = true,
                createdDateIso = clock.today().toIsoString(),
                updatedAtMillis = now,
                isSampleData = false,
            ),
        )
        routine.days.sortedBy { it.dayOfWeek }.forEach { day ->
            val dayId = dao.insertWorkoutDay(
                WorkoutDayEntity(
                    planId = planId,
                    dayOfWeek = day.dayOfWeek,
                    title = day.title.trim().ifBlank { if (day.isRestDay) "REST DAY" else "TRAINING DAY" }.uppercase(),
                    muscleGroupsCsv = if (day.isRestDay) "" else day.muscleGroups.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct().joinToString(","),
                    isRestDay = day.isRestDay,
                    estimatedDurationMinutes = if (day.isRestDay || day.suggestedExercises.isEmpty()) null else (day.suggestedExercises.size * 11).coerceIn(25, 90),
                    heroImageKey = if (day.isRestDay) "recovery" else "strength",
                    sortOrder = day.dayOfWeek - 1,
                ),
            )
            if (!day.isRestDay && day.suggestedExercises.isNotEmpty()) {
                val planned = day.suggestedExercises.mapIndexed { idx, def ->
                    PlannedExerciseEntity(
                        workoutDayId = dayId,
                        name = def.name,
                        muscleGroup = def.primaryGroup,
                        targetSets = day.targetSets,
                        targetReps = day.targetReps,
                        loadType = def.loadType.name,
                        defaultWeight = def.defaultWeightKg,
                        weightUnit = WeightUnit.KG.name,
                        sortOrder = idx,
                        restSeconds = day.restSeconds,
                        catalogExerciseId = def.id,
                    )
                }
                dao.insertPlannedExercises(planned)
            }
        }
        return planId
    }

    suspend fun signOut() {
        val existing = dao.getUserProfileSync() ?: return
        dao.upsertUserProfile(existing.copy(isLoggedIn = false))
    }

    private val allPlansFlow: Flow<List<WorkoutPlan>> = combine(
        dao.observeAllPlans(),
        dao.observeAllWorkoutDays(),
        dao.observeAllPlannedExercises(),
    ) { planEntities, allDays, allPlannedExercises ->
        val exercisesByDay = allPlannedExercises
            .groupBy { it.workoutDayId }
            .mapValues { (_, list) -> list.sortedBy { it.sortOrder }.map { it.toDomain() } }

        val daysByPlan = allDays.groupBy { it.planId }

        planEntities.map { plan ->
            val days = daysByPlan[plan.id].orEmpty()
                .sortedBy { it.dayOfWeek }
                .map { day ->
                    WorkoutDayPlan(
                        id = day.id,
                        planId = day.planId,
                        dayOfWeek = day.dayOfWeek,
                        title = day.title,
                        muscleGroups = parseCsv(day.muscleGroupsCsv),
                        isRestDay = day.isRestDay,
                        estimatedDurationMinutes = day.estimatedDurationMinutes,
                        heroImageKey = day.heroImageKey,
                        exercises = exercisesByDay[day.id].orEmpty(),
                    )
                }

            WorkoutPlan(
                id = plan.id,
                name = plan.name,
                description = plan.description,
                isActive = plan.isActive,
                createdDate = TrainingDate.fromIsoStringOrNull(plan.createdDateIso) ?: clock.today(),
                days = days,
                isSampleData = plan.isSampleData,
                isArchived = plan.isArchived,
            )
        }
    }

    private val customCatalogFlow: Flow<Pair<List<CustomMuscleGroup>, List<ExerciseDefinition>>> = combine(
        dao.observeCustomMuscleGroups(),
        dao.observeCustomExercises(),
    ) { muscleEntities, exerciseEntities ->
        val customMuscles = muscleEntities.map { it.toDomain() }
        val customExercises = exerciseEntities.map { it.toDomain() }
        customMuscles to customExercises
    }

    private val weeklyOverridesFlow: Flow<List<WeeklyDayOverride>> = combine(
        dao.observeAllWeeklyOverrides(),
        dao.observeAllWeeklyOverrideExercises(),
    ) { overrides, overrideExercises ->
        val exByOverride = overrideExercises
            .groupBy { it.overrideId }
            .mapValues { (_, list) -> list.sortedBy { it.sortOrder }.map { it.toDomain() } }

        overrides.mapNotNull { ov ->
            val weekStart = TrainingDate.fromIsoStringOrNull(ov.weekStartIso)?.startOfIsoWeek() ?: return@mapNotNull null
            WeeklyDayOverride(
                id = ov.id,
                planId = ov.planId,
                weekStart = weekStart,
                dayOfWeek = ov.dayOfWeek,
                title = ov.title,
                muscleGroups = parseCsv(ov.muscleGroupsCsv),
                isRestDay = ov.isRestDay,
                estimatedDurationMinutes = ov.estimatedDurationMinutes,
                heroImageKey = ov.heroImageKey,
                exercises = exByOverride[ov.id].orEmpty(),
                updatedAtMillis = ov.updatedAtMillis,
            )
        }
    }

    val dashboardDataFlow: Flow<DashboardRawData> = combine(
        dao.observeUserProfile(),
        allPlansFlow,
        observeAllSessionRecords(),
        customCatalogFlow,
        weeklyOverridesFlow,
    ) { profileEntity, plans, sessions, (customMuscles, customExercises), overrides ->
        val profile = profileEntity.toDomain()
        val activePlan = plans.firstOrNull { it.isActive }
        DashboardRawData(
            userProfile = profile,
            activePlan = activePlan,
            allSessions = sessions,
            allPlans = plans,
            customMuscleGroups = customMuscles,
            customExercises = customExercises,
            weeklyOverrides = overrides,
        )
    }

    fun observeAllSessionRecords(): Flow<List<WorkoutSessionRecord>> = combine(
        dao.observeAllSessions(),
        dao.observeAllSessionSnapshots(),
        dao.observeAllCompletedSets(),
    ) { sessionEntities, snapshotEntities, setEntities ->
        val setsBySnapshot = setEntities.groupBy { it.sessionExerciseId }
        val snapshotsBySession = snapshotEntities.groupBy { it.sessionId }

        sessionEntities.map { session ->
            val snapshots = snapshotsBySession[session.id].orEmpty()
                .sortedBy { it.sortOrder }
                .map { snap ->
                    SessionExerciseSnapshot(
                        id = snap.id,
                        sessionId = snap.sessionId,
                        exerciseName = snap.exerciseName,
                        muscleGroup = snap.muscleGroup,
                        targetSets = snap.targetSets,
                        targetReps = snap.targetReps,
                        loadType = parseLoadType(snap.loadType),
                        defaultWeight = snap.defaultWeight,
                        weightUnit = parseWeightUnit(snap.weightUnit),
                        sortOrder = snap.sortOrder,
                        completedSets = setsBySnapshot[snap.id].orEmpty()
                            .sortedWith(compareBy<CompletedSetEntity>({ it.setNumber }, { it.completedAtMillis }, { it.id }))
                            .map { it.toDomain() },
                        restSeconds = snap.restSeconds,
                        catalogExerciseId = snap.catalogExerciseId,
                        isSkipped = snap.isSkipped,
                    )
                }

            WorkoutSessionRecord(
                id = session.id,
                sourcePlanId = session.sourcePlanId,
                sourceWorkoutDayId = session.sourceWorkoutDayId,
                scheduledDate = TrainingDate.fromIsoStringOrNull(session.scheduledDateIso) ?: clock.today(),
                title = session.snapshotTitle,
                muscleGroups = parseCsv(session.snapshotMuscleGroupsCsv),
                heroImageKey = session.snapshotHeroImageKey,
                status = parseSessionStatus(session.status),
                startedAtMillis = session.startedAtMillis,
                completedAtMillis = session.completedAtMillis,
                durationSeconds = session.durationSeconds,
                currentExerciseIndex = session.currentExerciseIndex,
                exerciseSnapshots = snapshots,
                isSampleData = session.isSampleData,
            )
        }
    }

    fun observeSessionRecord(sessionId: Long): Flow<WorkoutSessionRecord?> =
        observeAllSessionRecords().map { list -> list.firstOrNull { it.id == sessionId } }

    /**
     * Atomically starts a workout session for a planned day, automatically resolving any
     * week-specific schedule override for [scheduledDate.startOfIsoWeek()].
     */
    suspend fun startWorkoutForDay(
        workoutDayId: Long,
        scheduledDate: TrainingDate = clock.today(),
    ): StartWorkoutResult = startSessionMutex.withLock {
        runCatching {
            val workoutDay = dao.getWorkoutDaySync(workoutDayId)
                ?: return@withLock StartWorkoutResult.Error("Workout day not found")
            val weekStartIso = scheduledDate.startOfIsoWeek().toIsoString()
            val override = dao.getWeeklyOverrideSync(
                planId = workoutDay.planId,
                weekStartIso = weekStartIso,
                dayOfWeek = workoutDay.dayOfWeek,
            )

            val isRest = override?.isRestDay ?: workoutDay.isRestDay
            val effectiveTitle = override?.title ?: workoutDay.title
            val effectiveMusclesCsv = override?.muscleGroupsCsv ?: workoutDay.muscleGroupsCsv
            val effectiveHero = override?.heroImageKey ?: workoutDay.heroImageKey

            if (isRest) {
                return@withLock StartWorkoutResult.Error("This day is scheduled as a recovery day.")
            }

            val snapshots: List<SessionExerciseSnapshotEntity> = if (override != null) {
                val overrideExercises = dao.getWeeklyOverrideExercisesSync(override.id)
                if (overrideExercises.isEmpty()) {
                    return@withLock StartWorkoutResult.Error(
                        "Select at least one exercise for \"$effectiveTitle\" before starting.",
                    )
                }
                overrideExercises.mapIndexed { idx, ex ->
                    SessionExerciseSnapshotEntity(
                        sessionId = 0,
                        sourcePlannedExerciseId = null,
                        exerciseName = ex.name,
                        muscleGroup = ex.muscleGroup,
                        targetSets = ex.targetSets,
                        targetReps = ex.targetReps,
                        loadType = ex.loadType,
                        defaultWeight = ex.defaultWeight,
                        weightUnit = ex.weightUnit,
                        sortOrder = idx,
                        restSeconds = ex.restSeconds,
                        catalogExerciseId = ex.catalogExerciseId,
                        isSkipped = false,
                    )
                }
            } else {
                val plannedExercises = dao.getPlannedExercisesForDaySync(workoutDayId)
                if (plannedExercises.isEmpty()) {
                    return@withLock StartWorkoutResult.Error(
                        "Add at least one exercise to \"$effectiveTitle\" before starting.",
                    )
                }
                plannedExercises.mapIndexed { idx, ex ->
                    SessionExerciseSnapshotEntity(
                        sessionId = 0,
                        sourcePlannedExerciseId = ex.id,
                        exerciseName = ex.name,
                        muscleGroup = ex.muscleGroup,
                        targetSets = ex.targetSets,
                        targetReps = ex.targetReps,
                        loadType = ex.loadType,
                        defaultWeight = ex.defaultWeight,
                        weightUnit = ex.weightUnit,
                        sortOrder = idx,
                        restSeconds = ex.restSeconds,
                        catalogExerciseId = ex.catalogExerciseId,
                        isSkipped = false,
                    )
                }
            }

            when (
                val outcome = dao.startEffectiveSessionAtomically(
                    sourcePlanId = workoutDay.planId,
                    sourceWorkoutDayId = workoutDay.id,
                    title = effectiveTitle,
                    muscleGroupsCsv = effectiveMusclesCsv,
                    heroImageKey = effectiveHero,
                    exercises = snapshots,
                    scheduledDateIso = scheduledDate.toIsoString(),
                    startedAtMillis = clock.currentTimeMillis(),
                )
            ) {
                is StartSessionDbOutcome.CreatedNew ->
                    StartWorkoutResult.OpenSession(outcome.sessionId, wasResumed = false)

                is StartSessionDbOutcome.AlreadyActiveSameWorkout ->
                    StartWorkoutResult.OpenSession(outcome.sessionId, wasResumed = true)

                is StartSessionDbOutcome.ConflictWithOtherActive ->
                    StartWorkoutResult.ActiveSessionConflict(
                        activeSessionId = outcome.activeSession.id,
                        activeSessionTitle = outcome.activeSession.snapshotTitle,
                    )
            }
        }.getOrElse { error ->
            StartWorkoutResult.Error(error.message ?: "Unable to start workout")
        }
    }

    /**
     * Starts an effective scheduled workout directly for [scheduledDate] from the active plan
     * (resolving week-specific overrides automatically).
     */
    suspend fun startWorkoutForDate(
        scheduledDate: TrainingDate = clock.today(),
    ): StartWorkoutResult {
        val activePlan = dao.getActivePlanSync()
            ?: return StartWorkoutResult.Error("Create an active training plan or start a custom session first.")
        val day = dao.getWorkoutDaysForPlanSync(activePlan.id)
            .firstOrNull { it.dayOfWeek == scheduledDate.dayOfWeek() }
            ?: return StartWorkoutResult.Error("No day configured for ${scheduledDate.shortDayOfWeekLabel()}.")
        return startWorkoutForDay(day.id, scheduledDate)
    }

    /**
     * Starts an ad-hoc / custom workout session (e.g. from the Dedicated Logging Hub on a rest day
     * or with newly selected exercises), freezing the exact muscles & exercises into an immutable snapshot.
     */
    suspend fun startCustomQuickWorkout(
        title: String,
        muscleGroups: List<String>,
        exercises: List<ExerciseDefinition>,
        preferredUnit: WeightUnit,
        scheduledDate: TrainingDate = clock.today(),
        sourcePlanId: Long? = null,
        sourceWorkoutDayId: Long? = null,
    ): StartWorkoutResult = startSessionMutex.withLock {
        runCatching {
            if (exercises.isEmpty()) {
                return@withLock StartWorkoutResult.Error("Select at least one exercise to start logging.")
            }
            val cleanMuscles = muscleGroups
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() }
                .distinct()
                .ifEmpty { exercises.map { it.primaryGroup.uppercase() }.distinct() }
            val resolvedTitle = title.trim().ifBlank {
                cleanMuscles.joinToString(" + ").ifBlank { "TRAINING SESSION" }
            }.uppercase()
            val snapshots = exercises.mapIndexed { idx, ex ->
                SessionExerciseSnapshotEntity(
                    sessionId = 0,
                    sourcePlannedExerciseId = null,
                    exerciseName = ex.name,
                    muscleGroup = ex.primaryGroup.uppercase(),
                    targetSets = ex.defaultSets,
                    targetReps = ex.defaultReps,
                    loadType = ex.loadType.name,
                    defaultWeight = ex.defaultWeightKg,
                    weightUnit = preferredUnit.name,
                    sortOrder = idx,
                    restSeconds = ex.defaultRestSeconds,
                    catalogExerciseId = ex.id,
                    isSkipped = false,
                )
            }
            when (
                val outcome = dao.startEffectiveSessionAtomically(
                    sourcePlanId = sourcePlanId,
                    sourceWorkoutDayId = sourceWorkoutDayId,
                    title = resolvedTitle,
                    muscleGroupsCsv = cleanMuscles.joinToString(","),
                    heroImageKey = "strength",
                    exercises = snapshots,
                    scheduledDateIso = scheduledDate.toIsoString(),
                    startedAtMillis = clock.currentTimeMillis(),
                )
            ) {
                is StartSessionDbOutcome.CreatedNew ->
                    StartWorkoutResult.OpenSession(outcome.sessionId, wasResumed = false)

                is StartSessionDbOutcome.AlreadyActiveSameWorkout ->
                    StartWorkoutResult.OpenSession(outcome.sessionId, wasResumed = true)

                is StartSessionDbOutcome.ConflictWithOtherActive ->
                    StartWorkoutResult.ActiveSessionConflict(
                        activeSessionId = outcome.activeSession.id,
                        activeSessionTitle = outcome.activeSession.snapshotTitle,
                    )
            }
        }.getOrElse { error ->
            StartWorkoutResult.Error(error.message ?: "Unable to start custom workout")
        }
    }

    /**
     * Opens a blank live workout session immediately (0 dialogs) so the athlete can add lifts
     * on the fly as benches, racks, or machines open up in a busy gym.
     */
    suspend fun startEmptyWorkout(
        title: String = "OPEN WORKOUT",
        scheduledDate: TrainingDate = clock.today(),
    ): StartWorkoutResult = startSessionMutex.withLock {
        runCatching {
            when (
                val outcome = dao.startEffectiveSessionAtomically(
                    sourcePlanId = null,
                    sourceWorkoutDayId = null,
                    title = title.trim().ifBlank { "OPEN WORKOUT" }.uppercase(),
                    muscleGroupsCsv = "",
                    heroImageKey = "strength",
                    exercises = emptyList(),
                    scheduledDateIso = scheduledDate.toIsoString(),
                    startedAtMillis = clock.currentTimeMillis(),
                )
            ) {
                is StartSessionDbOutcome.CreatedNew ->
                    StartWorkoutResult.OpenSession(outcome.sessionId, wasResumed = false)

                is StartSessionDbOutcome.AlreadyActiveSameWorkout ->
                    StartWorkoutResult.OpenSession(outcome.sessionId, wasResumed = true)

                is StartSessionDbOutcome.ConflictWithOtherActive ->
                    StartWorkoutResult.ActiveSessionConflict(
                        activeSessionId = outcome.activeSession.id,
                        activeSessionTitle = outcome.activeSession.snapshotTitle,
                    )
            }
        }.getOrElse { error ->
            StartWorkoutResult.Error(error.message ?: "Unable to start empty workout")
        }
    }

    /**
     * Clones any historical completed session into a fresh active session for rapid re-execution,
     * pre-seeding each exercise's default weight with the heaviest working load from that session.
     */
    suspend fun repeatCompletedSession(
        sourceSession: WorkoutSessionRecord,
        scheduledDate: TrainingDate = clock.today(),
    ): StartWorkoutResult = startSessionMutex.withLock {
        runCatching {
            val activeExercises = sourceSession.exerciseSnapshots.filterNot { it.isSkipped }
            if (activeExercises.isEmpty()) {
                return@withLock StartWorkoutResult.Error("No exercises found in that session to repeat.")
            }
            val snapshots = activeExercises.mapIndexed { idx, ex ->
                val lastWeight = ex.completedSets
                    .filter { it.setType != SetType.WARMUP && it.weight != null }
                    .lastOrNull()?.weight
                    ?: ex.defaultWeight
                val lastUnit = ex.completedSets.lastOrNull()?.weightUnit ?: ex.weightUnit
                SessionExerciseSnapshotEntity(
                    sessionId = 0,
                    sourcePlannedExerciseId = null,
                    exerciseName = ex.exerciseName,
                    muscleGroup = ex.muscleGroup,
                    targetSets = ex.targetSets.coerceAtLeast(ex.completedSets.size.coerceAtLeast(1)),
                    targetReps = ex.targetReps,
                    loadType = ex.loadType.name,
                    defaultWeight = if (ex.loadType == ExerciseLoadType.EXTERNAL_WEIGHT) lastWeight else null,
                    weightUnit = lastUnit.name,
                    sortOrder = idx,
                    restSeconds = ex.restSeconds,
                    catalogExerciseId = ex.catalogExerciseId,
                    isSkipped = false,
                )
            }
            when (
                val outcome = dao.startEffectiveSessionAtomically(
                    sourcePlanId = sourceSession.sourcePlanId,
                    sourceWorkoutDayId = null,
                    title = sourceSession.title,
                    muscleGroupsCsv = sourceSession.muscleGroups.joinToString(","),
                    heroImageKey = sourceSession.heroImageKey,
                    exercises = snapshots,
                    scheduledDateIso = scheduledDate.toIsoString(),
                    startedAtMillis = clock.currentTimeMillis(),
                )
            ) {
                is StartSessionDbOutcome.CreatedNew ->
                    StartWorkoutResult.OpenSession(outcome.sessionId, wasResumed = false)

                is StartSessionDbOutcome.AlreadyActiveSameWorkout ->
                    StartWorkoutResult.OpenSession(outcome.sessionId, wasResumed = true)

                is StartSessionDbOutcome.ConflictWithOtherActive ->
                    StartWorkoutResult.ActiveSessionConflict(
                        activeSessionId = outcome.activeSession.id,
                        activeSessionTitle = outcome.activeSession.snapshotTitle,
                    )
            }
        }.getOrElse { error ->
            StartWorkoutResult.Error(error.message ?: "Unable to repeat workout session")
        }
    }

    /**
     * Persists a completed set immediately (zero animation blocking).
     */
    suspend fun logSet(
        sessionId: Long,
        sessionExerciseId: Long,
        reps: Int,
        weight: Double?,
        weightUnit: WeightUnit,
        loadType: ExerciseLoadType,
        markAsPr: Boolean = false,
        setType: SetType = SetType.WORKING,
        rpe: Double? = null,
        parentSetNumber: Int? = null,
    ): Long {
        require(reps > 0) { "Reps must be positive" }
        val existingSets = dao.getCompletedSetsForSessionSync(sessionId)
            .filter { it.sessionExerciseId == sessionExerciseId }
        val resolvedSetNumber = if (setType == SetType.DROP_SET) {
            parentSetNumber?.coerceAtLeast(1)
                ?: existingSets.maxOfOrNull { it.setNumber }?.takeIf { it > 0 }
                ?: 1
        } else {
            (existingSets.maxOfOrNull { it.setNumber } ?: 0) + 1
        }
        val normalizedRpe = rpe?.coerceIn(6.0, 10.0)
        val effectivePr = if (setType == SetType.WARMUP) false else markAsPr

        val insertedId = dao.insertCompletedSet(
            CompletedSetEntity(
                sessionId = sessionId,
                sessionExerciseId = sessionExerciseId,
                setNumber = resolvedSetNumber,
                reps = reps,
                weight = if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) weight?.takeIf { it > 0.0 } else null,
                weightUnit = weightUnit.name,
                loadType = loadType.name,
                isPersonalRecord = effectivePr,
                completedAtMillis = clock.currentTimeMillis(),
                setType = setType.name,
                rpe = normalizedRpe,
            ),
        )

        val session = dao.getSessionByIdSync(sessionId)
        val snapshots = dao.getSessionSnapshotsSync(sessionId)
        if (session != null && snapshots.isNotEmpty()) {
            val exIdx = snapshots.indexOfFirst { it.id == sessionExerciseId }
            if (exIdx >= 0 && exIdx != session.currentExerciseIndex) {
                dao.updateSession(session.copy(currentExerciseIndex = exIdx))
            }
        }
        return insertedId
    }

    /**
     * Logs a primary set together with one or more immediate drop-set extensions
     * (e.g., 12 kg × 8 followed immediately at failure by 10 kg × 4) under the same setNumber.
     */
    suspend fun logSetWithDrops(
        sessionId: Long,
        sessionExerciseId: Long,
        primaryReps: Int,
        primaryWeight: Double?,
        weightUnit: WeightUnit,
        loadType: ExerciseLoadType,
        markAsPr: Boolean = false,
        primarySetType: SetType = SetType.WORKING,
        rpe: Double? = null,
        drops: List<com.example.domain.model.DropSetStageInput>,
    ): Long {
        val effectivePrimaryType = if (primarySetType == SetType.DROP_SET) SetType.WORKING else primarySetType
        val primaryId = logSet(
            sessionId = sessionId,
            sessionExerciseId = sessionExerciseId,
            reps = primaryReps,
            weight = primaryWeight,
            weightUnit = weightUnit,
            loadType = loadType,
            markAsPr = markAsPr,
            setType = effectivePrimaryType,
            rpe = rpe,
        )
        if (drops.isNotEmpty()) {
            val primaryRow = dao.getCompletedSetByIdSync(primaryId)
            val parentNum = primaryRow?.setNumber ?: 1
            val baseMillis = primaryRow?.completedAtMillis ?: clock.currentTimeMillis()
            drops.forEachIndexed { idx, drop ->
                if (drop.reps > 0) {
                    dao.insertCompletedSet(
                        CompletedSetEntity(
                            sessionId = sessionId,
                            sessionExerciseId = sessionExerciseId,
                            setNumber = parentNum,
                            reps = drop.reps,
                            weight = if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) drop.weight?.takeIf { it > 0.0 } else null,
                            weightUnit = weightUnit.name,
                            loadType = loadType.name,
                            isPersonalRecord = false,
                            completedAtMillis = baseMillis + idx + 1L,
                            setType = SetType.DROP_SET.name,
                            rpe = null,
                        ),
                    )
                }
            }
        }
        return primaryId
    }

    suspend fun updateCompletedSet(
        setId: Long,
        reps: Int,
        weight: Double?,
        weightUnit: WeightUnit,
        isPersonalRecord: Boolean,
        setType: SetType? = null,
        rpe: Double? = null,
        updateRpe: Boolean = false,
    ) {
        require(reps > 0) { "Reps must be positive" }
        val existing = dao.getCompletedSetByIdSync(setId) ?: return
        val parentSession = dao.getSessionByIdSync(existing.sessionId)
        val loadType = parseLoadType(existing.loadType)
        val resolvedSetType = setType ?: parseSetType(existing.setType)
        val effectivePr = if (resolvedSetType == SetType.WARMUP) false else isPersonalRecord
        val auditEditedAt = if (parentSession?.status == SessionStatus.COMPLETED.name) {
            clock.currentTimeMillis()
        } else {
            existing.editedAtMillis
        }
        dao.updateCompletedSet(
            existing.copy(
                reps = reps.coerceIn(1, 500),
                weight = if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) weight?.takeIf { it > 0.0 } else null,
                weightUnit = weightUnit.name,
                isPersonalRecord = effectivePr,
                setType = resolvedSetType.name,
                rpe = if (updateRpe) rpe?.coerceIn(6.0, 10.0) else existing.rpe,
                editedAtMillis = auditEditedAt,
            ),
        )
    }

    suspend fun removeLoggedSet(setId: Long) {
        dao.deleteCompletedSetById(setId)
    }

    suspend fun updateCurrentExerciseIndex(sessionId: Long, exerciseIndex: Int) {
        val session = dao.getSessionByIdSync(sessionId) ?: return
        dao.updateSession(session.copy(currentExerciseIndex = exerciseIndex.coerceAtLeast(0)))
    }

    // --- Mid-Workout Adaptations (Snapshot-scoped; NEVER modifies future plans) ---
    suspend fun toggleExerciseSkipped(snapshotId: Long, skipped: Boolean) {
        val snap = dao.getSessionSnapshotByIdSync(snapshotId) ?: return
        dao.updateSessionSnapshot(snap.copy(isSkipped = skipped))
    }

    suspend fun replaceSessionExercise(
        snapshotId: Long,
        newName: String,
        newMuscleGroup: String,
        loadType: ExerciseLoadType,
        defaultWeight: Double?,
        weightUnit: WeightUnit,
        restSeconds: Int,
        catalogExerciseId: String?,
    ) {
        val snap = dao.getSessionSnapshotByIdSync(snapshotId) ?: return
        dao.updateSessionSnapshot(
            snap.copy(
                exerciseName = newName.trim().ifBlank { snap.exerciseName },
                muscleGroup = newMuscleGroup.trim().ifBlank { snap.muscleGroup }.uppercase(),
                loadType = loadType.name,
                defaultWeight = if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) defaultWeight else null,
                weightUnit = weightUnit.name,
                restSeconds = restSeconds.coerceIn(15, 600),
                catalogExerciseId = catalogExerciseId,
                isSkipped = false,
            ),
        )
    }

    suspend fun addExerciseToActiveSession(
        sessionId: Long,
        name: String,
        muscleGroup: String,
        targetSets: Int,
        targetReps: Int,
        loadType: ExerciseLoadType,
        defaultWeight: Double?,
        weightUnit: WeightUnit,
        restSeconds: Int = 90,
        catalogExerciseId: String? = null,
    ): Long {
        val existing = dao.getSessionSnapshotsSync(sessionId)
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        return dao.insertSessionSnapshot(
            SessionExerciseSnapshotEntity(
                sessionId = sessionId,
                sourcePlannedExerciseId = null,
                exerciseName = name.trim().ifBlank { "Custom Exercise" },
                muscleGroup = muscleGroup.trim().ifBlank { PresetMuscleGroup.CORE.name }.uppercase(),
                targetSets = targetSets.coerceIn(1, 12),
                targetReps = targetReps.coerceIn(1, 100),
                loadType = loadType.name,
                defaultWeight = if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) defaultWeight else null,
                weightUnit = weightUnit.name,
                sortOrder = nextOrder,
                restSeconds = restSeconds.coerceIn(15, 600),
                catalogExerciseId = catalogExerciseId,
                isSkipped = false,
            ),
        )
    }

    suspend fun completeSession(sessionId: Long) {
        val session = dao.getSessionByIdSync(sessionId) ?: return
        if (session.status == SessionStatus.COMPLETED.name) return
        val now = clock.currentTimeMillis()
        val sets = dao.getCompletedSetsForSessionSync(sessionId)
        val reliableDurationSec = computeReliableSessionDurationSeconds(
            startedAtMillis = session.startedAtMillis,
            completedAtMillis = now,
            completedSetTimestamps = sets.map { it.completedAtMillis },
        )
        dao.updateSession(
            session.copy(
                status = SessionStatus.COMPLETED.name,
                completedAtMillis = now,
                durationSeconds = reliableDurationSec,
            ),
        )
    }

    /**
     * Detects whether a session started from a workout plan diverged from its source plan day
     * (swapped, added, or skipped exercises, or updated working set count / load).
     * Used on Finish to offer 1-tap "Update Plan From Today's Workout" without ever altering past history.
     */
    suspend fun detectSessionPlanDivergence(sessionId: Long): SessionPlanSyncPreview? {
        val session = dao.getSessionByIdSync(sessionId) ?: return null
        val sourcePlanId = session.sourcePlanId ?: return null
        val sourceDayId = session.sourceWorkoutDayId ?: return null
        val sourceDay = dao.getWorkoutDaySync(sourceDayId) ?: return null

        val snapshots = dao.getSessionSnapshotsSync(sessionId).sortedBy { it.sortOrder }
        val activeSnapshots = snapshots.filter { !it.isSkipped }
        if (activeSnapshots.isEmpty()) return null

        val setsBySnapshot = dao.getCompletedSetsForSessionSync(sessionId).groupBy { it.sessionExerciseId }
        val scheduledDate = TrainingDate.fromIsoStringOrNull(session.scheduledDateIso) ?: clock.today()
        val weekStartIso = scheduledDate.startOfIsoWeek().toIsoString()
        val weekOverride = dao.getWeeklyOverrideSync(sourcePlanId, weekStartIso, sourceDay.dayOfWeek)

        data class BaselineEx(
            val id: Long,
            val name: String,
            val targetSets: Int,
            val defaultWeight: Double?,
        )
        val baseline = if (weekOverride != null) {
            dao.getWeeklyOverrideExercisesSync(weekOverride.id).map {
                BaselineEx(it.id, it.name, it.targetSets, it.defaultWeight)
            }
        } else {
            dao.getPlannedExercisesForDaySync(sourceDayId).map {
                BaselineEx(it.id, it.name, it.targetSets, it.defaultWeight)
            }
        }
        val baselineById = baseline.associateBy { it.id }
        val baselineNamesLower = baseline.map { it.name.trim().lowercase() }.toSet()

        var addedCount = 0
        var replacedCount = 0
        val removedCount = snapshots.count { it.isSkipped }
        var loadOrSetUpdatesCount = 0

        activeSnapshots.forEach { snap ->
            val snapNameLower = snap.exerciseName.trim().lowercase()
            val linkedBase = snap.sourcePlannedExerciseId?.let { baselineById[it] }
            when {
                linkedBase != null && !linkedBase.name.equals(snap.exerciseName, ignoreCase = true) -> {
                    replacedCount++
                }
                linkedBase == null && snapNameLower !in baselineNamesLower -> {
                    addedCount++
                }
                else -> {
                    val matchedBase = linkedBase ?: baseline.firstOrNull { it.name.equals(snap.exerciseName, ignoreCase = true) }
                    if (matchedBase != null) {
                        val workingSets = setsBySnapshot[snap.id].orEmpty().filter { it.setType != SetType.WARMUP.name }
                        val loggedSetsCount = workingSets.size
                        val topWeight = workingSets.mapNotNull { it.weight }.maxOrNull()
                        val setsChanged = loggedSetsCount > 0 && loggedSetsCount != matchedBase.targetSets
                        val weightChanged = topWeight != null &&
                            (matchedBase.defaultWeight == null || kotlin.math.abs(topWeight - matchedBase.defaultWeight) >= 1.0)
                        if (setsChanged || weightChanged) {
                            loadOrSetUpdatesCount++
                        }
                    }
                }
            }
        }

        val summaryParts = buildList {
            if (replacedCount > 0) add("$replacedCount swapped")
            if (addedCount > 0) add("$addedCount added")
            if (removedCount > 0) add("$removedCount skipped")
            if (loadOrSetUpdatesCount > 0) add("$loadOrSetUpdatesCount target load/set update${if (loadOrSetUpdatesCount == 1) "" else "s"}")
        }
        if (summaryParts.isEmpty()) return null

        return SessionPlanSyncPreview(
            sessionId = sessionId,
            sourcePlanId = sourcePlanId,
            sourceWorkoutDayId = sourceDayId,
            dayTitle = weekOverride?.title ?: sourceDay.title,
            addedCount = addedCount,
            replacedCount = replacedCount,
            removedCount = removedCount,
            loadOrSetUpdatesCount = loadOrSetUpdatesCount,
            summaryLine = summaryParts.joinToString(" · "),
        )
    }

    /**
     * Evolves the source workout plan day (base template + current week override if present)
     * from a completed session's actual exercises, set counts, and top working weights.
     * Completed historical sessions remain completely immutable.
     */
    suspend fun syncCompletedSessionToPlan(sessionId: Long): Boolean {
        val session = dao.getSessionByIdSync(sessionId) ?: return false
        val sourcePlanId = session.sourcePlanId ?: return false
        val sourceDayId = session.sourceWorkoutDayId ?: return false
        val sourceDay = dao.getWorkoutDaySync(sourceDayId) ?: return false

        val activeSnapshots = dao.getSessionSnapshotsSync(sessionId)
            .sortedBy { it.sortOrder }
            .filter { !it.isSkipped }
        if (activeSnapshots.isEmpty()) return false

        val setsBySnapshot = dao.getCompletedSetsForSessionSync(sessionId).groupBy { it.sessionExerciseId }
        val existingPlannedById = dao.getPlannedExercisesForDaySync(sourceDayId).associateBy { it.id }

        val evolvedPlanned = activeSnapshots.mapIndexed { idx, snap ->
            val workingSets = setsBySnapshot[snap.id].orEmpty().filter { it.setType != SetType.WARMUP.name }
            val resolvedSets = if (workingSets.isNotEmpty()) workingSets.size.coerceIn(1, 12) else snap.targetSets
            val topWorking = workingSets.maxByOrNull { (it.weight ?: 0.0) * it.reps }
            val resolvedWeight = if (snap.loadType == ExerciseLoadType.EXTERNAL_WEIGHT.name) {
                topWorking?.weight ?: snap.defaultWeight
            } else {
                null
            }
            val resolvedUnit = topWorking?.weightUnit ?: snap.weightUnit
            val resolvedReps = topWorking?.reps?.coerceIn(1, 100) ?: snap.targetReps
            val existingNotes = snap.sourcePlannedExerciseId?.let { existingPlannedById[it]?.notes }.orEmpty()

            PlannedExerciseEntity(
                workoutDayId = sourceDayId,
                name = snap.exerciseName,
                muscleGroup = snap.muscleGroup,
                targetSets = resolvedSets,
                targetReps = resolvedReps,
                loadType = snap.loadType,
                defaultWeight = resolvedWeight,
                weightUnit = resolvedUnit,
                sortOrder = idx,
                restSeconds = snap.restSeconds,
                catalogExerciseId = snap.catalogExerciseId,
                notes = existingNotes,
            )
        }

        dao.deletePlannedExercisesForDay(sourceDayId)
        dao.insertPlannedExercises(evolvedPlanned)

        val mergedMuscles = (
            sourceDay.muscleGroupsCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() } +
                evolvedPlanned.map { it.muscleGroup.trim().uppercase() }
            ).distinct()
        dao.updateWorkoutDay(
            sourceDay.copy(
                muscleGroupsCsv = mergedMuscles.joinToString(","),
                estimatedDurationMinutes = (evolvedPlanned.size * 10 + 10).coerceIn(20, 95),
            ),
        )

        // If a week-specific override also exists for this session's week+day, keep it synced too
        val scheduledDate = TrainingDate.fromIsoStringOrNull(session.scheduledDateIso) ?: clock.today()
        val weekStartIso = scheduledDate.startOfIsoWeek().toIsoString()
        val existingOverride = dao.getWeeklyOverrideSync(sourcePlanId, weekStartIso, sourceDay.dayOfWeek)
        if (existingOverride != null) {
            dao.upsertWeeklyDayOverrideAtomically(
                planId = sourcePlanId,
                weekStartIso = weekStartIso,
                dayOfWeek = sourceDay.dayOfWeek,
                title = existingOverride.title,
                muscleGroupsCsv = mergedMuscles.joinToString(","),
                isRestDay = false,
                estimatedDurationMinutes = (evolvedPlanned.size * 10 + 10).coerceIn(20, 95),
                heroImageKey = existingOverride.heroImageKey,
                updatedAtMillis = clock.currentTimeMillis(),
                exercises = evolvedPlanned.mapIndexed { idx, ex ->
                    WeeklyOverrideExerciseEntity(
                        overrideId = 0,
                        name = ex.name,
                        muscleGroup = ex.muscleGroup,
                        targetSets = ex.targetSets,
                        targetReps = ex.targetReps,
                        loadType = ex.loadType,
                        defaultWeight = ex.defaultWeight,
                        weightUnit = ex.weightUnit,
                        sortOrder = idx,
                        restSeconds = ex.restSeconds,
                        catalogExerciseId = ex.catalogExerciseId,
                        notes = ex.notes,
                    )
                },
            )
        }

        return true
    }

    /**
     * Cancels an in-progress session honestly:
     * - Never reports inflated wall-clock idle durations (durationSeconds = null).
     * - Never counts toward completed sessions, weekly consistency, or PRs.
     */
    suspend fun cancelSession(sessionId: Long) {
        val session = dao.getSessionByIdSync(sessionId) ?: return
        if (session.status != SessionStatus.IN_PROGRESS.name) return
        val now = clock.currentTimeMillis()
        dao.updateSession(
            session.copy(
                status = SessionStatus.CANCELLED.name,
                completedAtMillis = now,
                durationSeconds = null,
            ),
        )
    }

    internal fun computeReliableSessionDurationSeconds(
        startedAtMillis: Long,
        completedAtMillis: Long,
        completedSetTimestamps: List<Long>,
    ): Long? {
        val rawWallSec = ((completedAtMillis - startedAtMillis) / 1000L).coerceAtLeast(1L)
        if (completedSetTimestamps.isEmpty()) {
            // Do not display multi-hour idle clock when zero sets were recorded
            return if (rawWallSec > 3 * 3600L) null else rawWallSec
        }
        val lastSetAt = completedSetTimestamps.maxOrNull() ?: completedAtMillis
        val activeSpanSec = ((lastSetAt - startedAtMillis) / 1000L).coerceAtLeast(1L)
        val trailingIdleSec = ((completedAtMillis - lastSetAt) / 1000L).coerceAtLeast(0L)
        // If athlete left session open > 20 min after logging their final set, cap to active training span + 60s wrap-up
        return if (trailingIdleSec > 20 * 60L) {
            (activeSpanSec + 60L).coerceAtMost(rawWallSec)
        } else {
            rawWallSec
        }
    }

    enum class PlanTemplate(val label: String, val tagline: String) {
        ATHLETIC_5("5-DAY ANATOMICAL SPLIT", "Chest, Back, Shoulders, Arms, Legs & Core across 5 days"),
        UPPER_LOWER_4("4-DAY UPPER / LOWER", "Balanced anatomical 4-day strength & hypertrophy block"),
        FULL_BODY_3("3-DAY FULL BODY", "High-efficiency compound foundation across 3 training days"),
    }

    /**
     * Creates a completely blank 7-day plan from scratch so the user assigns every muscle group & exercise.
     */
    suspend fun createBlankScratchPlan(
        planName: String,
        description: String,
        createdDate: TrainingDate = clock.today(),
    ): Long {
        val trimmedName = planName.trim().ifBlank { "CUSTOM TRAINING PLAN" }
        val now = clock.currentTimeMillis()
        dao.deactivateAllPlans()
        val planId = dao.insertPlan(
            WorkoutPlanEntity(
                name = trimmedName.uppercase(),
                description = description.trim().ifBlank { "Custom user-authored anatomical training split." },
                isActive = true,
                createdDateIso = createdDate.toIsoString(),
                updatedAtMillis = now,
                isSampleData = false,
            ),
        )
        for (dow in 1..7) {
            dao.insertWorkoutDay(
                WorkoutDayEntity(
                    planId = planId,
                    dayOfWeek = dow,
                    title = if (dow == 7) "RECOVERY DAY" else "DAY $dow TRAINING",
                    muscleGroupsCsv = "",
                    isRestDay = dow == 7,
                    estimatedDurationMinutes = null,
                    heroImageKey = if (dow == 7) "recovery" else "strength",
                    sortOrder = dow - 1,
                ),
            )
        }
        return planId
    }

    /**
     * TRAINING 2.1 Muscle-Group-First Plan Creation:
     * Creates a reusable weekly anatomical schedule assigning ONLY muscle groups & rest days to Mon..Sun
     * (does NOT force the user to choose every exercise during initial plan creation).
     */
    suspend fun createMuscleSchedulePlan(
        planName: String,
        description: String,
        daySpecs: List<DayMuscleAssignmentSpec>,
        createdDate: TrainingDate = clock.today(),
        autoFillExercises: Boolean = false,
    ): Long {
        val trimmedName = planName.trim().ifBlank { "WEEKLY MUSCLE SCHEDULE" }
        val now = clock.currentTimeMillis()
        dao.deactivateAllPlans()
        val planId = dao.insertPlan(
            WorkoutPlanEntity(
                name = trimmedName.uppercase(),
                description = description.trim().ifBlank { "Flexible weekly anatomical muscle schedule." },
                isActive = true,
                createdDateIso = createdDate.toIsoString(),
                updatedAtMillis = now,
                isSampleData = false,
            ),
        )
        val specsByDow = daySpecs.associateBy { it.dayOfWeek }
        val usedExerciseIds = mutableSetOf<String>()
        for (dow in 1..7) {
            val spec = specsByDow[dow]
            val cleanMuscles = spec?.muscleGroups
                ?.map { it.trim().uppercase() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                .orEmpty()
            val isRest = spec?.isRestDay ?: cleanMuscles.isEmpty()
            val resolvedTitle = when {
                isRest -> spec?.title?.trim()?.takeIf { it.isNotEmpty() } ?: "REST DAY"
                spec != null && spec.title.isNotBlank() -> spec.title.trim()
                cleanMuscles.isNotEmpty() -> cleanMuscles.joinToString(" + ")
                else -> "DAY $dow TRAINING"
            }.uppercase()

            val dayId = dao.insertWorkoutDay(
                WorkoutDayEntity(
                    planId = planId,
                    dayOfWeek = dow,
                    title = resolvedTitle,
                    muscleGroupsCsv = if (isRest) "" else cleanMuscles.joinToString(","),
                    isRestDay = isRest,
                    estimatedDurationMinutes = if (isRest) null else 50,
                    heroImageKey = if (isRest) "recovery" else "strength",
                    sortOrder = dow - 1,
                ),
            )

            if (autoFillExercises && !isRest && cleanMuscles.isNotEmpty()) {
                val suggested = com.example.domain.usecase.RoutineGenerator.suggestExercisesForMuscles(
                    muscles = cleanMuscles,
                    targetCount = 4,
                    avoidIds = usedExerciseIds,
                )
                if (suggested.isNotEmpty()) {
                    suggested.forEach { usedExerciseIds.add(it.id) }
                    dao.insertPlannedExercises(
                        suggested.mapIndexed { idx, def ->
                            PlannedExerciseEntity(
                                workoutDayId = dayId,
                                name = def.name,
                                muscleGroup = def.primaryGroup,
                                targetSets = def.defaultSets,
                                targetReps = def.defaultReps,
                                loadType = def.loadType.name,
                                defaultWeight = def.defaultWeightKg,
                                weightUnit = WeightUnit.KG.name,
                                sortOrder = idx,
                                restSeconds = def.defaultRestSeconds,
                                catalogExerciseId = def.id,
                            )
                        },
                    )
                }
            }
        }
        return planId
    }

    /**
     * 1-tap Auto-Fill Exercises for any training day that has muscles assigned.
     * Works seamlessly for both Specific Week overrides and Default Template days.
     */
    suspend fun autoFillExercisesForDay(
        planId: Long,
        day: WorkoutDayPlan,
        weekStart: TrainingDate?,
        isSpecificWeek: Boolean,
        preferredUnit: WeightUnit = WeightUnit.KG,
        targetCount: Int = 4,
    ): Int {
        if (day.isRestDay || day.muscleGroups.isEmpty()) return 0
        val existingIds = day.exercises.mapNotNull { it.catalogExerciseId }.toSet()
        val existingNames = day.exercises.map { it.name.lowercase() }.toSet()
        val suggested = com.example.domain.usecase.RoutineGenerator.suggestExercisesForMuscles(
            muscles = day.muscleGroups,
            targetCount = targetCount,
            avoidIds = existingIds,
        ).filterNot { it.name.lowercase() in existingNames }

        if (suggested.isEmpty()) return 0

        suggested.forEach { def ->
            if (isSpecificWeek && weekStart != null) {
                addExerciseToWeekDayOverride(
                    planId = planId,
                    weekStart = weekStart,
                    dayOfWeek = day.dayOfWeek,
                    name = def.name,
                    muscleGroup = def.primaryGroup,
                    targetSets = def.defaultSets,
                    targetReps = def.defaultReps,
                    loadType = def.loadType,
                    defaultWeight = def.defaultWeightKg,
                    weightUnit = preferredUnit,
                    restSeconds = def.defaultRestSeconds,
                    catalogExerciseId = def.id,
                )
            } else {
                addPlannedExerciseToDay(
                    workoutDayId = day.id,
                    name = def.name,
                    muscleGroup = def.primaryGroup,
                    targetSets = def.defaultSets,
                    targetReps = def.defaultReps,
                    loadType = def.loadType,
                    defaultWeight = def.defaultWeightKg,
                    weightUnit = preferredUnit,
                    restSeconds = def.defaultRestSeconds,
                    catalogExerciseId = def.id,
                )
            }
        }
        return suggested.size
    }

    // --- Week-Specific Schedule Overrides (Isolates edits to ONE specific ISO week) ---

    /**
     * Saves a week-specific anatomical muscle / rest-day configuration for [weekStart] + [dayOfWeek].
     * Preserves any existing exercises on that week override (or copies template exercises if newly forked
     * and [preserveExercises] is true & muscles overlap), without ever mutating the reusable plan template,
     * other weeks, or completed workout sessions.
     */
    suspend fun saveWeekDayOverride(
        planId: Long,
        weekStart: TrainingDate,
        dayOfWeek: Int,
        title: String,
        muscleGroups: List<String>,
        isRestDay: Boolean,
        estimatedDurationMinutes: Int? = if (isRestDay) null else 50,
        explicitExercises: List<PlannedExercise>? = null,
    ): Long {
        val mondayIso = weekStart.startOfIsoWeek().toIsoString()
        val cleanMuscles = if (isRestDay) {
            emptyList()
        } else {
            muscleGroups.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct()
        }
        val resolvedTitle = title.trim().ifBlank {
            if (isRestDay) "REST DAY" else cleanMuscles.joinToString(" + ").ifBlank { "DAY $dayOfWeek TRAINING" }
        }.uppercase()

        val existingOverride = dao.getWeeklyOverrideSync(planId, mondayIso, dayOfWeek)
        val exerciseEntities: List<WeeklyOverrideExerciseEntity>? = when {
            isRestDay -> emptyList()
            explicitExercises != null -> explicitExercises.mapIndexed { idx, ex ->
                WeeklyOverrideExerciseEntity(
                    overrideId = 0,
                    name = ex.name,
                    muscleGroup = ex.muscleGroup,
                    targetSets = ex.targetSets,
                    targetReps = ex.targetReps,
                    loadType = ex.loadType.name,
                    defaultWeight = ex.defaultWeight,
                    weightUnit = ex.weightUnit.name,
                    sortOrder = idx,
                    restSeconds = ex.restSeconds,
                    catalogExerciseId = ex.catalogExerciseId,
                    notes = ex.notes,
                )
            }
            existingOverride != null -> null // Keep existing week-specific exercises intact
            else -> {
                // First time customizing this day in this week: keep any template exercises whose muscle is still assigned
                val baseDay = dao.getWorkoutDaysForPlanSync(planId).firstOrNull { it.dayOfWeek == dayOfWeek }
                val baseExercises = baseDay?.let { dao.getPlannedExercisesForDaySync(it.id) }.orEmpty()
                baseExercises
                    .filter { ex ->
                        cleanMuscles.isEmpty() || cleanMuscles.any { m ->
                            m.equals(ex.muscleGroup, ignoreCase = true) ||
                                PresetMuscleSubgroup.entries.any { sub ->
                                    (sub.displayName.equals(m, ignoreCase = true) || sub.name.equals(m, ignoreCase = true)) &&
                                        sub.parent.name.equals(ex.muscleGroup, ignoreCase = true)
                                }
                        }
                    }
                    .mapIndexed { idx, ex ->
                        WeeklyOverrideExerciseEntity(
                            overrideId = 0,
                            name = ex.name,
                            muscleGroup = ex.muscleGroup,
                            targetSets = ex.targetSets,
                            targetReps = ex.targetReps,
                            loadType = ex.loadType,
                            defaultWeight = ex.defaultWeight,
                            weightUnit = ex.weightUnit,
                            sortOrder = idx,
                            restSeconds = ex.restSeconds,
                            catalogExerciseId = ex.catalogExerciseId,
                            notes = ex.notes,
                        )
                    }
            }
        }

        return dao.upsertWeeklyDayOverrideAtomically(
            planId = planId,
            weekStartIso = mondayIso,
            dayOfWeek = dayOfWeek,
            title = resolvedTitle,
            muscleGroupsCsv = cleanMuscles.joinToString(","),
            isRestDay = isRestDay,
            estimatedDurationMinutes = if (isRestDay) null else estimatedDurationMinutes,
            heroImageKey = if (isRestDay) "recovery" else "strength",
            updatedAtMillis = clock.currentTimeMillis(),
            exercises = exerciseEntities,
        )
    }

    /**
     * Copies all 7 resolved days (including anatomical muscle splits, rest days, and planned exercises)
     * into [targetWeekStart] as week-specific overrides. Never alters the source week, reusable template,
     * or completed workout history.
     */
    suspend fun copyWeekSchedule(
        planId: Long,
        sourceDays: List<WorkoutDayPlan>,
        targetWeekStart: TrainingDate,
    ) {
        sourceDays.forEach { day ->
            saveWeekDayOverride(
                planId = planId,
                weekStart = targetWeekStart,
                dayOfWeek = day.dayOfWeek,
                title = day.title,
                muscleGroups = day.muscleGroups,
                isRestDay = day.isRestDay,
                estimatedDurationMinutes = day.estimatedDurationMinutes,
                explicitExercises = if (day.isRestDay) emptyList() else day.exercises,
            )
        }
    }

    /**
     * Swaps two weekdays ([dayOfWeekA] and [dayOfWeekB]) for a single ISO week ONLY
     * using week-specific overrides. The reusable plan template and other weeks remain untouched.
     */
    suspend fun swapWeekDays(
        planId: Long,
        weekStart: TrainingDate,
        dayOfWeekA: Int,
        dayOfWeekB: Int,
    ): Boolean {
        if (dayOfWeekA == dayOfWeekB || dayOfWeekA !in 1..7 || dayOfWeekB !in 1..7) return false
        val monday = weekStart.startOfIsoWeek()
        val mondayIso = monday.toIsoString()
        val baseDays = dao.getWorkoutDaysForPlanSync(planId).associateBy { it.dayOfWeek }

        suspend fun resolveSnapshot(dow: Int): WorkoutDayPlan? {
            val override = dao.getWeeklyOverrideSync(planId, mondayIso, dow)
            val base = baseDays[dow]
            if (override != null) {
                val exs = dao.getWeeklyOverrideExercisesSync(override.id).map { it.toDomain() }
                return WorkoutDayPlan(
                    id = base?.id ?: -override.id,
                    planId = planId,
                    dayOfWeek = dow,
                    title = override.title,
                    muscleGroups = override.muscleGroupsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    isRestDay = override.isRestDay,
                    estimatedDurationMinutes = override.estimatedDurationMinutes,
                    heroImageKey = override.heroImageKey,
                    exercises = exs,
                    isWeekCustomized = true,
                    weekOverrideId = override.id,
                )
            }
            if (base != null) {
                val exs = dao.getPlannedExercisesForDaySync(base.id).map { it.toDomain() }
                return WorkoutDayPlan(
                    id = base.id,
                    planId = base.planId,
                    dayOfWeek = base.dayOfWeek,
                    title = base.title,
                    muscleGroups = base.muscleGroupsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    isRestDay = base.isRestDay,
                    estimatedDurationMinutes = base.estimatedDurationMinutes,
                    heroImageKey = base.heroImageKey,
                    exercises = exs,
                )
            }
            return null
        }

        val resolvedA = resolveSnapshot(dayOfWeekA) ?: return false
        val resolvedB = resolveSnapshot(dayOfWeekB) ?: return false

        saveWeekDayOverride(
            planId = planId,
            weekStart = monday,
            dayOfWeek = dayOfWeekA,
            title = resolvedB.title,
            muscleGroups = resolvedB.muscleGroups,
            isRestDay = resolvedB.isRestDay,
            estimatedDurationMinutes = resolvedB.estimatedDurationMinutes,
            explicitExercises = if (resolvedB.isRestDay) emptyList() else resolvedB.exercises,
        )
        saveWeekDayOverride(
            planId = planId,
            weekStart = monday,
            dayOfWeek = dayOfWeekB,
            title = resolvedA.title,
            muscleGroups = resolvedA.muscleGroups,
            isRestDay = resolvedA.isRestDay,
            estimatedDurationMinutes = resolvedA.estimatedDurationMinutes,
            explicitExercises = if (resolvedA.isRestDay) emptyList() else resolvedA.exercises,
        )
        return true
    }

    /**
     * Restores an entire ISO week back to the reusable plan template by clearing all overrides
     * for [weekStart]. Never affects any other week or completed sessions.
     */
    suspend fun resetWeekFromTemplate(
        planId: Long,
        weekStart: TrainingDate,
    ) {
        dao.deleteWeeklyOverridesForWeek(
            planId = planId,
            weekStartIso = weekStart.startOfIsoWeek().toIsoString(),
        )
    }

    /**
     * Clears an entire ISO week into an isolated blank schedule (all 7 days set to unassigned rest days)
     * so the user can build a custom week from scratch without modifying the reusable template or prior weeks.
     */
    suspend fun clearWeekToBlank(
        planId: Long,
        weekStart: TrainingDate,
    ) {
        for (dow in 1..7) {
            saveWeekDayOverride(
                planId = planId,
                weekStart = weekStart,
                dayOfWeek = dow,
                title = "REST DAY",
                muscleGroups = emptyList(),
                isRestDay = true,
                estimatedDurationMinutes = null,
                explicitExercises = emptyList(),
            )
        }
    }

    /**
     * Adds an exercise strictly to ONE specific week's day override (never mutating the reusable template).
     * Automatically forks from the template day on first edit for that week.
     */
    suspend fun addExerciseToWeekDayOverride(
        planId: Long,
        weekStart: TrainingDate,
        dayOfWeek: Int,
        name: String,
        muscleGroup: String,
        targetSets: Int,
        targetReps: Int,
        loadType: ExerciseLoadType,
        defaultWeight: Double?,
        weightUnit: WeightUnit,
        restSeconds: Int = 90,
        catalogExerciseId: String? = null,
        notes: String = "",
    ) {
        val mondayIso = weekStart.startOfIsoWeek().toIsoString()
        val existingOverride = dao.getWeeklyOverrideSync(planId, mondayIso, dayOfWeek)
        val overrideId = if (existingOverride != null) {
            if (existingOverride.isRestDay) {
                dao.updateWeeklyOverride(
                    existingOverride.copy(
                        isRestDay = false,
                        heroImageKey = "strength",
                        updatedAtMillis = clock.currentTimeMillis(),
                    ),
                )
            }
            existingOverride.id
        } else {
            val baseDay = dao.getWorkoutDaysForPlanSync(planId).firstOrNull { it.dayOfWeek == dayOfWeek }
            val baseExercises = baseDay?.let { dao.getPlannedExercisesForDaySync(it.id) }.orEmpty()
            dao.upsertWeeklyDayOverrideAtomically(
                planId = planId,
                weekStartIso = mondayIso,
                dayOfWeek = dayOfWeek,
                title = baseDay?.title ?: "DAY $dayOfWeek TRAINING",
                muscleGroupsCsv = baseDay?.muscleGroupsCsv ?: muscleGroup.trim().uppercase(),
                isRestDay = false,
                estimatedDurationMinutes = baseDay?.estimatedDurationMinutes ?: 50,
                heroImageKey = "strength",
                updatedAtMillis = clock.currentTimeMillis(),
                exercises = baseExercises.mapIndexed { idx, ex ->
                    WeeklyOverrideExerciseEntity(
                        overrideId = 0,
                        name = ex.name,
                        muscleGroup = ex.muscleGroup,
                        targetSets = ex.targetSets,
                        targetReps = ex.targetReps,
                        loadType = ex.loadType,
                        defaultWeight = ex.defaultWeight,
                        weightUnit = ex.weightUnit,
                        sortOrder = idx,
                        restSeconds = ex.restSeconds,
                        catalogExerciseId = ex.catalogExerciseId,
                        notes = ex.notes,
                    )
                },
            )
        }

        val currentExercises = dao.getWeeklyOverrideExercisesSync(overrideId)
        dao.insertWeeklyOverrideExercises(
            listOf(
                WeeklyOverrideExerciseEntity(
                    overrideId = overrideId,
                    name = name.trim().ifBlank { "Custom Exercise" },
                    muscleGroup = muscleGroup.trim().ifBlank { PresetMuscleGroup.CHEST.name }.uppercase(),
                    targetSets = targetSets.coerceIn(1, 12),
                    targetReps = targetReps.coerceIn(1, 100),
                    loadType = loadType.name,
                    defaultWeight = if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) defaultWeight else null,
                    weightUnit = weightUnit.name,
                    sortOrder = (currentExercises.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                    restSeconds = restSeconds.coerceIn(15, 600),
                    catalogExerciseId = catalogExerciseId,
                    notes = notes.trim().take(300),
                ),
            ),
        )
    }

    suspend fun updateWeekOverrideExercise(
        overrideExerciseId: Long,
        targetSets: Int,
        targetReps: Int,
        defaultWeight: Double?,
        restSeconds: Int,
        notes: String? = null,
    ) {
        val existing = dao.getWeeklyOverrideExerciseByIdSync(overrideExerciseId) ?: return
        val loadType = parseLoadType(existing.loadType)
        dao.updateWeeklyOverrideExercise(
            existing.copy(
                targetSets = targetSets.coerceIn(1, 12),
                targetReps = targetReps.coerceIn(1, 100),
                defaultWeight = if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) defaultWeight else null,
                restSeconds = restSeconds.coerceIn(15, 600),
                notes = notes?.trim()?.take(300) ?: existing.notes,
            ),
        )
    }

    suspend fun removeWeekOverrideExercise(overrideExerciseId: Long) {
        dao.deleteWeeklyOverrideExerciseById(overrideExerciseId)
    }

    suspend fun resetWeekDayToTemplate(
        planId: Long,
        weekStart: TrainingDate,
        dayOfWeek: Int,
    ) {
        dao.deleteWeeklyOverride(
            planId = planId,
            weekStartIso = weekStart.startOfIsoWeek().toIsoString(),
            dayOfWeek = dayOfWeek,
        )
    }

    /**
     * Creates a recommended template plan grounded strictly in anatomical muscle groups
     * and verified catalog exercises.
     */
    suspend fun createStandardAthleticPlan(
        planName: String,
        description: String,
        createdDate: TrainingDate = clock.today(),
        template: PlanTemplate = PlanTemplate.ATHLETIC_5,
    ): Long {
        val trimmedName = planName.trim().ifBlank { "FOUNDATION STRENGTH" }
        val now = clock.currentTimeMillis()
        dao.deactivateAllPlans()
        val planId = dao.insertPlan(
            WorkoutPlanEntity(
                name = trimmedName.uppercase(),
                description = description.trim().ifBlank { template.tagline },
                isActive = true,
                createdDateIso = createdDate.toIsoString(),
                updatedAtMillis = now,
                isSampleData = false,
            ),
        )

        val defaultDays: List<TemplateDay> = when (template) {
            PlanTemplate.ATHLETIC_5 -> listOf(
                TemplateDay(1, "CHEST, SHOULDERS & ARMS", listOf("CHEST", "SHOULDERS", "ARMS"), false, listOf("barbell_bench_press", "standing_overhead_press", "dumbbell_lateral_raise", "overhead_tricep_extension")),
                TemplateDay(2, "LEGS & CORE", listOf("LEGS", "CORE"), false, listOf("high_bar_back_squat", "romanian_deadlift", "standing_calf_raise", "hanging_leg_raise")),
                TemplateDay(3, "RECOVERY DAY", emptyList(), true, emptyList()),
                TemplateDay(4, "BACK & ARMS", listOf("BACK", "ARMS"), false, listOf("strict_pull_up", "barbell_bent_over_row", "rope_face_pull", "dumbbell_bicep_curl")),
                TemplateDay(5, "CHEST & SHOULDERS", listOf("CHEST", "SHOULDERS"), false, listOf("incline_dumbbell_press", "chest_lean_dips", "dumbbell_lateral_raise")),
                TemplateDay(6, "LEGS, BACK & CORE", listOf("LEGS", "BACK", "CORE"), false, listOf("barbell_hip_thrust", "bulgarian_split_squat", "back_hyperextension", "pallof_press")),
                TemplateDay(7, "REST DAY", emptyList(), true, emptyList()),
            )
            PlanTemplate.UPPER_LOWER_4 -> listOf(
                TemplateDay(1, "CHEST, BACK & SHOULDERS", listOf("CHEST", "BACK", "SHOULDERS"), false, listOf("barbell_bench_press", "barbell_bent_over_row", "standing_overhead_press")),
                TemplateDay(2, "LEGS & CORE", listOf("LEGS", "CORE"), false, listOf("high_bar_back_squat", "romanian_deadlift", "hanging_leg_raise")),
                TemplateDay(3, "RECOVERY DAY", emptyList(), true, emptyList()),
                TemplateDay(4, "CHEST, BACK & ARMS", listOf("CHEST", "BACK", "ARMS"), false, listOf("incline_dumbbell_press", "strict_pull_up", "dumbbell_bicep_curl", "overhead_tricep_extension")),
                TemplateDay(5, "LEGS & CORE POWER", listOf("LEGS", "CORE"), false, listOf("barbell_hip_thrust", "bulgarian_split_squat", "standing_calf_raise", "cable_woodchop")),
                TemplateDay(6, "ACTIVE RECOVERY", emptyList(), true, emptyList()),
                TemplateDay(7, "REST DAY", emptyList(), true, emptyList()),
            )
            PlanTemplate.FULL_BODY_3 -> listOf(
                TemplateDay(1, "LEGS, CHEST & BACK", listOf("LEGS", "CHEST", "BACK"), false, listOf("high_bar_back_squat", "barbell_bench_press", "barbell_bent_over_row")),
                TemplateDay(2, "RECOVERY DAY", emptyList(), true, emptyList()),
                TemplateDay(3, "LEGS, SHOULDERS & BACK", listOf("LEGS", "SHOULDERS", "BACK"), false, listOf("romanian_deadlift", "standing_overhead_press", "strict_pull_up")),
                TemplateDay(4, "RECOVERY DAY", emptyList(), true, emptyList()),
                TemplateDay(5, "LEGS, CHEST & CORE", listOf("LEGS", "CHEST", "CORE"), false, listOf("barbell_hip_thrust", "incline_dumbbell_press", "pallof_press")),
                TemplateDay(6, "ACTIVE RECOVERY", emptyList(), true, emptyList()),
                TemplateDay(7, "REST DAY", emptyList(), true, emptyList()),
            )
        }

        defaultDays.forEachIndexed { idx, spec ->
            val dayId = dao.insertWorkoutDay(
                WorkoutDayEntity(
                    planId = planId,
                    dayOfWeek = spec.dow,
                    title = spec.title,
                    muscleGroupsCsv = spec.muscles.joinToString(","),
                    isRestDay = spec.isRest,
                    estimatedDurationMinutes = if (spec.isRest) null else 50,
                    heroImageKey = if (spec.isRest) "recovery" else "strength",
                    sortOrder = idx,
                ),
            )
            if (!spec.isRest && spec.exerciseIds.isNotEmpty()) {
                val planned = spec.exerciseIds.mapIndexedNotNull { exIdx, catalogId ->
                    val def = ExerciseReferenceCatalog.findPresetById(catalogId) ?: return@mapIndexedNotNull null
                    PlannedExerciseEntity(
                        workoutDayId = dayId,
                        name = def.name,
                        muscleGroup = def.primaryGroup,
                        targetSets = def.defaultSets,
                        targetReps = def.defaultReps,
                        loadType = def.loadType.name,
                        defaultWeight = def.defaultWeightKg,
                        weightUnit = WeightUnit.KG.name,
                        sortOrder = exIdx,
                        restSeconds = def.defaultRestSeconds,
                        catalogExerciseId = def.id,
                    )
                }
                if (planned.isNotEmpty()) {
                    dao.insertPlannedExercises(planned)
                }
            }
        }
        return planId
    }

    suspend fun activateExistingPlan(planId: Long) {
        dao.deactivateAllPlans()
        dao.activatePlan(planId, clock.currentTimeMillis())
    }

    suspend fun deactivateAllPlans() {
        dao.deactivateAllPlans()
    }

    suspend fun setPlanArchived(planId: Long, archived: Boolean) {
        val currentActive = dao.getActivePlanSync()
        dao.setPlanArchived(planId, archived, clock.currentTimeMillis())
        if (archived && currentActive?.id == planId) {
            val remaining = allPlansFlow.first().filter { !it.isArchived && it.id != planId }
            remaining.firstOrNull()?.let { nextPlan ->
                dao.activatePlan(nextPlan.id, clock.currentTimeMillis())
            }
        }
    }

    /**
     * Deep-copies an entire workout plan (all 7 days and all planned exercises + notes).
     */
    suspend fun duplicatePlan(planId: Long, newName: String? = null): Long? {
        val source = dao.getPlanByIdSync(planId) ?: return null
        val sourceDays = dao.getWorkoutDaysForPlanSync(planId)
        val now = clock.currentTimeMillis()
        val copyTitle = (newName?.trim()?.takeIf { it.isNotEmpty() } ?: "${source.name} COPY").uppercase()
        val newPlanId = dao.insertPlan(
            WorkoutPlanEntity(
                name = copyTitle,
                description = source.description,
                isActive = false,
                createdDateIso = clock.today().toIsoString(),
                updatedAtMillis = now,
                isSampleData = false,
                isArchived = false,
            ),
        )
        sourceDays.forEach { day ->
            val newDayId = dao.insertWorkoutDay(day.copy(id = 0, planId = newPlanId))
            val dayExercises = dao.getPlannedExercisesForDaySync(day.id)
            if (dayExercises.isNotEmpty()) {
                dao.insertPlannedExercises(
                    dayExercises.mapIndexed { idx, ex ->
                        ex.copy(id = 0, workoutDayId = newDayId, sortOrder = idx)
                    },
                )
            }
        }
        return newPlanId
    }

    suspend fun deletePlan(planId: Long) {
        val currentActive = dao.getActivePlanSync()
        dao.deletePlanById(planId)
        if (currentActive?.id == planId) {
            val remaining = allPlansFlow.first().filter { !it.isArchived }
            remaining.firstOrNull()?.let { nextPlan ->
                dao.activatePlan(nextPlan.id, clock.currentTimeMillis())
            }
        }
    }

    /**
     * Modifies a planned day's title, anatomical muscles, or rest-day status.
     * NEVER modifies historical WorkoutSessionEntity snapshots.
     */
    suspend fun updateWorkoutDayPlan(
        workoutDayId: Long,
        newTitle: String,
        newMuscleGroups: List<String>,
        isRestDay: Boolean,
        estimatedDurationMinutes: Int?,
    ) {
        val existing = dao.getWorkoutDaySync(workoutDayId) ?: return
        dao.updateWorkoutDay(
            existing.copy(
                title = newTitle.trim().ifBlank { existing.title }.uppercase(),
                muscleGroupsCsv = newMuscleGroups
                    .map { it.trim().uppercase() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString(","),
                isRestDay = isRestDay,
                estimatedDurationMinutes = if (isRestDay) null else estimatedDurationMinutes,
                heroImageKey = if (isRestDay) "recovery" else "strength",
            ),
        )
    }

    suspend fun swapPlanDays(dayAId: Long, dayBId: Long) {
        dao.swapDayOfWeek(dayAId, dayBId)
    }

    suspend fun duplicatePlanDay(sourceDayId: Long, targetDayId: Long) {
        val source = dao.getWorkoutDaySync(sourceDayId) ?: return
        val target = dao.getWorkoutDaySync(targetDayId) ?: return
        if (source.id == target.id) return
        val sourceExercises = dao.getPlannedExercisesForDaySync(sourceDayId)
        dao.updateWorkoutDay(
            target.copy(
                title = source.title,
                muscleGroupsCsv = source.muscleGroupsCsv,
                isRestDay = source.isRestDay,
                estimatedDurationMinutes = source.estimatedDurationMinutes,
                heroImageKey = source.heroImageKey,
            ),
        )
        dao.deletePlannedExercisesForDay(targetDayId)
        if (sourceExercises.isNotEmpty()) {
            dao.insertPlannedExercises(
                sourceExercises.mapIndexed { idx, ex ->
                    ex.copy(id = 0, workoutDayId = targetDayId, sortOrder = idx)
                },
            )
        }
    }

    suspend fun addPlannedExerciseToDay(
        workoutDayId: Long,
        name: String,
        muscleGroup: String,
        targetSets: Int,
        targetReps: Int,
        loadType: ExerciseLoadType,
        defaultWeight: Double?,
        weightUnit: WeightUnit,
        restSeconds: Int = 90,
        catalogExerciseId: String? = null,
        notes: String = "",
    ) {
        val existing = dao.getPlannedExercisesForDaySync(workoutDayId)
        dao.insertPlannedExercises(
            listOf(
                PlannedExerciseEntity(
                    workoutDayId = workoutDayId,
                    name = name.trim().ifBlank { "Custom Exercise" },
                    muscleGroup = muscleGroup.trim().ifBlank { PresetMuscleGroup.CHEST.name }.uppercase(),
                    targetSets = targetSets.coerceIn(1, 12),
                    targetReps = targetReps.coerceIn(1, 100),
                    loadType = loadType.name,
                    defaultWeight = if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) defaultWeight else null,
                    weightUnit = weightUnit.name,
                    sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                    restSeconds = restSeconds.coerceIn(15, 600),
                    catalogExerciseId = catalogExerciseId,
                    notes = notes.trim().take(300),
                ),
            ),
        )
        // If user added an exercise to a rest day, automatically flip it to an active training day
        val day = dao.getWorkoutDaySync(workoutDayId)
        if (day != null && day.isRestDay) {
            dao.updateWorkoutDay(day.copy(isRestDay = false, heroImageKey = "strength"))
        }
    }

    suspend fun updatePlannedExercise(
        exerciseId: Long,
        targetSets: Int,
        targetReps: Int,
        defaultWeight: Double?,
        restSeconds: Int,
        notes: String? = null,
    ) {
        val existing = dao.getPlannedExerciseByIdSync(exerciseId) ?: return
        val loadType = parseLoadType(existing.loadType)
        dao.updatePlannedExercise(
            existing.copy(
                targetSets = targetSets.coerceIn(1, 12),
                targetReps = targetReps.coerceIn(1, 100),
                defaultWeight = if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) defaultWeight else null,
                restSeconds = restSeconds.coerceIn(15, 600),
                notes = notes?.trim()?.take(300) ?: existing.notes,
            ),
        )
    }

    suspend fun reorderPlannedExercises(workoutDayId: Long, orderedExerciseIds: List<Long>) {
        val existing = dao.getPlannedExercisesForDaySync(workoutDayId).associateBy { it.id }
        val updated = orderedExerciseIds.mapIndexedNotNull { idx, id ->
            existing[id]?.copy(sortOrder = idx)
        }
        if (updated.isNotEmpty()) {
            dao.updatePlannedExercises(updated)
        }
    }

    suspend fun removePlannedExercise(exerciseId: Long) {
        dao.deletePlannedExerciseById(exerciseId)
    }

    // --- Custom Anatomical Muscle Groups & Custom Exercises (Isolated from Immutable Presets) ---
    suspend fun createCustomMuscleGroup(name: String, parentGroup: PresetMuscleGroup?): Long {
        val normalized = name.trim().uppercase()
        require(normalized.isNotEmpty()) { "Muscle group name cannot be blank" }
        return dao.insertCustomMuscleGroup(
            CustomMuscleGroupEntity(
                name = normalized,
                parentGroup = parentGroup?.name,
            ),
        )
    }

    suspend fun deleteCustomMuscleGroup(id: Long) {
        dao.deleteCustomMuscleGroupById(id)
    }

    suspend fun createCustomExercise(
        name: String,
        primaryGroup: String,
        secondaryGroups: List<String>,
        equipment: EquipmentCategory,
        movementType: MovementClassification,
        difficulty: ExerciseDifficulty,
        loadType: ExerciseLoadType,
        defaultSets: Int,
        defaultReps: Int,
        defaultRestSeconds: Int,
        defaultWeightKg: Double?,
        notes: String,
    ): Long {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Exercise name cannot be blank" }
        val normalizedPrimary = primaryGroup.trim().ifBlank { PresetMuscleGroup.CHEST.name }.uppercase()
        val pose = ExerciseReferenceCatalog.defaultPoseForMuscle(normalizedPrimary)
        return dao.insertCustomExercise(
            CustomExerciseEntity(
                name = trimmedName,
                primaryGroup = normalizedPrimary,
                secondaryGroupsCsv = secondaryGroups
                    .map { it.trim().uppercase() }
                    .filter { it.isNotEmpty() && it != normalizedPrimary }
                    .distinct()
                    .joinToString(","),
                equipment = equipment.name,
                movementType = movementType.name,
                difficulty = difficulty.name,
                loadType = loadType.name,
                defaultSets = defaultSets.coerceIn(1, 12),
                defaultReps = defaultReps.coerceIn(1, 100),
                defaultRestSeconds = defaultRestSeconds.coerceIn(15, 600),
                defaultWeightKg = if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) defaultWeightKg else null,
                notes = notes.trim(),
                animationPose = pose.name,
            ),
        )
    }

    suspend fun deleteCustomExercise(customEntityId: Long) {
        dao.deleteCustomExerciseById(customEntityId)
    }

    // --- Profile, Preferences & Local JSON Backup ---
    suspend fun updateDisplayName(name: String) {
        val existing = dao.getUserProfileSync()
        val formatted = name.trim().take(40).ifBlank { "ATHLETE" }.uppercase()
        if (existing != null && existing.email.isNotBlank()) {
            dao.updateAccountDisplayName(existing.email, formatted)
        }
        dao.upsertUserProfile(
            UserProfileEntity(
                id = 1,
                displayName = formatted,
                preferredUnit = existing?.preferredUnit ?: WeightUnit.KG.name,
                hasUnreadNotifications = existing?.hasUnreadNotifications ?: false,
                isSampleDataActive = existing?.isSampleDataActive ?: false,
                email = existing?.email ?: "",
                isLoggedIn = existing?.isLoggedIn ?: false,
                onboardingCompleted = existing?.onboardingCompleted ?: false,
            ),
        )
    }

    suspend fun updatePreferredUnit(unit: WeightUnit) {
        val existing = dao.getUserProfileSync()
        dao.upsertUserProfile(
            UserProfileEntity(
                id = 1,
                displayName = existing?.displayName ?: "ATHLETE",
                preferredUnit = unit.name,
                hasUnreadNotifications = existing?.hasUnreadNotifications ?: false,
                isSampleDataActive = existing?.isSampleDataActive ?: false,
                email = existing?.email ?: "",
                isLoggedIn = existing?.isLoggedIn ?: false,
                onboardingCompleted = existing?.onboardingCompleted ?: false,
            ),
        )
    }

    // --- Bodyweight & Body Measurements (Local Room Persistence) ---
    fun observeBodyMeasurements(): Flow<List<BodyMeasurementRecord>> =
        dao.observeAllBodyMeasurements().map { list -> list.map { it.toDomain() } }

    suspend fun logBodyMeasurement(
        recordedDate: TrainingDate = clock.today(),
        weightKg: Double?,
        heightCm: Double? = null,
        bodyFatPercent: Double?,
        waistCm: Double?,
        chestCm: Double?,
        armsCm: Double?,
        notes: String = "",
    ): Long {
        return dao.insertBodyMeasurement(
            BodyMeasurementEntity(
                recordedDateIso = recordedDate.toIsoString(),
                weightKg = weightKg?.takeIf { it > 0.0 }?.coerceIn(20.0, 400.0),
                heightCm = heightCm?.takeIf { it > 0.0 }?.coerceIn(80.0, 260.0),
                bodyFatPercent = bodyFatPercent?.takeIf { it > 0.0 }?.coerceIn(2.0, 65.0),
                waistCm = waistCm?.takeIf { it > 0.0 }?.coerceIn(40.0, 220.0),
                chestCm = chestCm?.takeIf { it > 0.0 }?.coerceIn(50.0, 220.0),
                armsCm = armsCm?.takeIf { it > 0.0 }?.coerceIn(15.0, 80.0),
                notes = notes.trim().take(180),
                recordedAtMillis = clock.currentTimeMillis(),
                isSampleData = false,
            ),
        )
    }

    suspend fun deleteBodyMeasurement(id: Long) {
        dao.deleteBodyMeasurementById(id)
    }

    suspend fun markNotificationsRead() {
        val existing = dao.getUserProfileSync() ?: return
        if (existing.hasUnreadNotifications) {
            dao.upsertUserProfile(existing.copy(hasUnreadNotifications = false))
        }
    }

    suspend fun resetSampleData() {
        seeder.seedSampleTrainingBlock()
    }

    suspend fun clearAllData() {
        seeder.clearAllDataToCleanSlate()
    }

    /**
     * Generates a full-fidelity offline JSON export of user preferences, all plans/days/exercises,
     * week-specific overrides, custom anatomical muscles & exercises, body measurements,
     * and complete workout history snapshots & sets.
     * NEVER exports password hashes, salts, or recovery credentials.
     */
    suspend fun exportLocalBackupJson(): String {
        val snapshot = dashboardDataFlow.first()
        val measurements = dao.getAllBodyMeasurementsSync().map { it.toDomain() }
        return TrainingBackupSerializer.exportToJson(
            snapshot = snapshot,
            exportedAtDate = clock.today(),
            bodyMeasurements = measurements,
        )
    }

    /**
     * Validates and atomically restores a TRAINING JSON backup into Room without altering
     * the user's local authentication credentials.
     */
    suspend fun importLocalBackupJson(rawJson: String): BackupRestoreResult {
        val parsed = TrainingBackupSerializer.parseAndValidate(
            rawJson = rawJson,
            fallbackDate = clock.today(),
            nowMillis = clock.currentTimeMillis(),
        ).getOrElse { err ->
            return BackupRestoreResult.Error(err.message ?: "Invalid TRAINING backup JSON.")
        }

        return runCatching {
            dao.restoreFullBackupAtomically(parsed)
            val currentProfile = dao.getUserProfileSync()
            if (currentProfile != null) {
                dao.upsertUserProfile(
                    currentProfile.copy(
                        displayName = parsed.displayName?.uppercase() ?: currentProfile.displayName,
                        preferredUnit = parsed.preferredUnit?.name ?: currentProfile.preferredUnit,
                        trainingFrequency = parsed.trainingFrequency ?: currentProfile.trainingFrequency,
                        trainingGoal = parsed.trainingGoal ?: currentProfile.trainingGoal,
                        experienceLevel = parsed.experienceLevel ?: currentProfile.experienceLevel,
                        equipmentPreference = parsed.equipmentPreference ?: currentProfile.equipmentPreference,
                        isSampleDataActive = false,
                    ),
                )
            }
            BackupRestoreResult.Success(
                plansRestored = parsed.plans.size,
                sessionsRestored = parsed.sessions.size,
                customExercisesRestored = parsed.customExercises.size,
                bodyMeasurementsRestored = parsed.bodyMeasurements.size,
            )
        }.getOrElse { err ->
            BackupRestoreResult.Error("Restore failed: ${err.message ?: "unexpected error"}")
        }
    }

    // --- Mapping helpers ---
    private fun UserProfileEntity?.toDomain(): UserProfile =
        if (this == null) {
            UserProfile(
                displayName = "ATHLETE",
                preferredUnit = WeightUnit.KG,
                hasUnreadNotifications = false,
                isSampleDataActive = false,
                email = "",
                isLoggedIn = false,
                onboardingCompleted = false,
            )
        } else {
            UserProfile(
                displayName = displayName,
                preferredUnit = parseWeightUnit(preferredUnit),
                hasUnreadNotifications = hasUnreadNotifications,
                isSampleDataActive = isSampleDataActive,
                email = email,
                isLoggedIn = isLoggedIn,
                onboardingCompleted = onboardingCompleted,
                trainingFrequency = trainingFrequency,
                trainingGoal = trainingGoal,
                experienceLevel = experienceLevel,
                equipmentPreference = equipmentPreference,
            )
        }

    private fun PlannedExerciseEntity.toDomain(): PlannedExercise = PlannedExercise(
        id = id,
        workoutDayId = workoutDayId,
        name = name,
        muscleGroup = muscleGroup,
        targetSets = targetSets,
        targetReps = targetReps,
        loadType = parseLoadType(loadType),
        defaultWeight = defaultWeight,
        weightUnit = parseWeightUnit(weightUnit),
        sortOrder = sortOrder,
        restSeconds = restSeconds,
        catalogExerciseId = catalogExerciseId,
        notes = notes,
    )

    private fun WeeklyOverrideExerciseEntity.toDomain(): PlannedExercise = PlannedExercise(
        id = id,
        workoutDayId = -overrideId,
        name = name,
        muscleGroup = muscleGroup,
        targetSets = targetSets,
        targetReps = targetReps,
        loadType = parseLoadType(loadType),
        defaultWeight = defaultWeight,
        weightUnit = parseWeightUnit(weightUnit),
        sortOrder = sortOrder,
        restSeconds = restSeconds,
        catalogExerciseId = catalogExerciseId,
        notes = notes,
    )

    private fun CompletedSetEntity.toDomain(): CompletedSetRecord = CompletedSetRecord(
        id = id,
        sessionId = sessionId,
        sessionExerciseId = sessionExerciseId,
        setNumber = setNumber,
        reps = reps,
        weight = weight,
        weightUnit = parseWeightUnit(weightUnit),
        loadType = parseLoadType(loadType),
        isPersonalRecord = isPersonalRecord,
        completedAtMillis = completedAtMillis,
        setType = parseSetType(setType),
        rpe = rpe,
        editedAtMillis = editedAtMillis,
    )

    private fun BodyMeasurementEntity.toDomain(): BodyMeasurementRecord = BodyMeasurementRecord(
        id = id,
        recordedDate = TrainingDate.fromIsoStringOrNull(recordedDateIso) ?: clock.today(),
        weightKg = weightKg,
        heightCm = heightCm,
        bodyFatPercent = bodyFatPercent,
        waistCm = waistCm,
        chestCm = chestCm,
        armsCm = armsCm,
        notes = notes,
        recordedAtMillis = recordedAtMillis,
        isSampleData = isSampleData,
    )

    private fun parseSetType(raw: String): SetType =
        SetType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SetType.WORKING

    private fun CustomMuscleGroupEntity.toDomain(): CustomMuscleGroup = CustomMuscleGroup(
        id = id,
        name = name,
        parentGroup = parentGroup?.let { raw -> PresetMuscleGroup.entries.firstOrNull { it.name == raw } },
    )

    private fun CustomExerciseEntity.toDomain(): ExerciseDefinition {
        val primaryPreset = PresetMuscleGroup.entries.firstOrNull { it.name == primaryGroup.uppercase() }
        val primarySubgroups = primaryPreset?.let { listOfNotNull(ExerciseReferenceCatalog.subgroupsFor(it).firstOrNull()) }.orEmpty()
        val secondarySubgroups = parseCsv(secondaryGroupsCsv).mapNotNull { token ->
            PresetMuscleSubgroup.entries.firstOrNull {
                it.name.equals(token, ignoreCase = true) ||
                    it.displayName.equals(token, ignoreCase = true) ||
                    it.parent.name.equals(token, ignoreCase = true)
            }
        }
        val parsedEquip = EquipmentCategory.entries.firstOrNull { it.name == equipment } ?: EquipmentCategory.DUMBBELL
        val parsedMovement = MovementClassification.entries.firstOrNull { it.name == movementType } ?: MovementClassification.COMPOUND
        val parsedDiff = ExerciseDifficulty.entries.firstOrNull { it.name == difficulty } ?: ExerciseDifficulty.INTERMEDIATE
        val parsedPose = ExerciseAnimationPose.entries.firstOrNull { it.name == animationPose }
            ?: ExerciseReferenceCatalog.defaultPoseForMuscle(primaryGroup)

        return ExerciseDefinition(
            id = "custom_$id",
            name = name,
            primaryGroup = primaryGroup.uppercase(),
            primarySubgroups = primarySubgroups,
            secondarySubgroups = secondarySubgroups,
            equipment = parsedEquip,
            movementType = parsedMovement,
            difficulty = parsedDiff,
            loadType = parseLoadType(loadType),
            defaultSets = defaultSets,
            defaultReps = defaultReps,
            recommendedRepRange = "${(defaultReps - 2).coerceAtLeast(1)}–${defaultReps + 2} reps",
            defaultRestSeconds = defaultRestSeconds,
            defaultWeightKg = defaultWeightKg,
            startingPosition = notes.ifBlank { "Custom user-authored exercise. Establish a braced, stable posture aligned with your target muscle." },
            executionSteps = if (notes.isNotBlank()) {
                listOf(notes, "Maintain controlled tempo through both concentric and eccentric phases.")
            } else {
                listOf(
                    "Initiate movement through the target primary muscle with controlled tension.",
                    "Lower under 2-second eccentric control to full comfortable range of motion.",
                )
            },
            commonMistakes = listOf("Using excessive momentum instead of controlled muscular tension."),
            breathingGuidance = "Inhale during the eccentric lowering phase; exhale smoothly through exertion.",
            alternativeIds = emptyList(),
            animationPose = parsedPose,
            isCustom = true,
            customEntityId = id,
        )
    }

    private fun parseCsv(csv: String): List<String> =
        csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    private fun parseWeightUnit(raw: String): WeightUnit =
        WeightUnit.entries.firstOrNull { it.name == raw } ?: WeightUnit.KG

    private fun parseLoadType(raw: String): ExerciseLoadType =
        ExerciseLoadType.entries.firstOrNull { it.name == raw } ?: ExerciseLoadType.EXTERNAL_WEIGHT

    private fun parseSessionStatus(raw: String): SessionStatus =
        SessionStatus.entries.firstOrNull { it.name == raw } ?: SessionStatus.COMPLETED

    private data class TemplateDay(
        val dow: Int,
        val title: String,
        val muscles: List<String>,
        val isRest: Boolean,
        val exerciseIds: List<String>,
    )
}
