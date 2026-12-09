package com.example.data.local

import com.example.core.time.TrainingDate
import com.example.data.repository.DashboardRawData
import com.example.domain.model.BackupRestoreResult
import com.example.domain.model.EquipmentCategory
import com.example.domain.model.ExerciseAnimationPose
import com.example.domain.model.ExerciseDifficulty
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.MovementClassification
import com.example.domain.model.PresetMuscleGroup
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full-fidelity offline JSON serializer & validated importer for TRAINING local backups.
 *
 * Security & Integrity Guarantees:
 * - NEVER exports or imports account credentials (password hashes, salts, recovery codes).
 * - Enforces strict JSON size & array bounds on import to guard against malformed payloads.
 * - Restores all plans, days, planned exercises (including notes), custom anatomical groups,
 *   custom exercises, historical session snapshots, and completed sets cleanly.
 */
object TrainingBackupSerializer {
    private const val BACKUP_SCHEMA_VERSION = 6
    private const val MAX_BACKUP_BYTES = 5 * 1024 * 1024 // 5 MB safety limit
    private const val MAX_PLANS = 100
    private const val MAX_SESSIONS = 2000

    fun exportToJson(
        snapshot: DashboardRawData,
        exportedAtDate: TrainingDate,
        bodyMeasurements: List<com.example.domain.model.BodyMeasurementRecord> = emptyList(),
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", BACKUP_SCHEMA_VERSION)
        root.put("exportedAtDate", exportedAtDate.toIsoString())

        val profileObj = JSONObject().apply {
            put("displayName", snapshot.userProfile.displayName)
            put("preferredUnit", snapshot.userProfile.preferredUnit.name)
            if (snapshot.userProfile.trainingFrequency.isNotBlank()) {
                put("trainingFrequency", snapshot.userProfile.trainingFrequency)
            }
            if (snapshot.userProfile.trainingGoal.isNotBlank()) {
                put("trainingGoal", snapshot.userProfile.trainingGoal)
            }
            if (snapshot.userProfile.experienceLevel.isNotBlank()) {
                put("experienceLevel", snapshot.userProfile.experienceLevel)
            }
            if (snapshot.userProfile.equipmentPreference.isNotBlank()) {
                put("equipmentPreference", snapshot.userProfile.equipmentPreference)
            }
        }
        root.put("profile", profileObj)

        val customMusclesArr = JSONArray()
        snapshot.customMuscleGroups.forEach { mg ->
            customMusclesArr.put(
                JSONObject().apply {
                    put("name", mg.name)
                    if (mg.parentGroup != null) put("parentGroup", mg.parentGroup.name)
                },
            )
        }
        root.put("customMuscleGroupsList", customMusclesArr)
        root.put("customMuscleGroups", snapshot.customMuscleGroups.size)

        val customExArr = JSONArray()
        snapshot.customExercises.forEach { ex ->
            customExArr.put(
                JSONObject().apply {
                    put("name", ex.name)
                    put("primaryGroup", ex.primaryGroup)
                    put("secondaryGroups", ex.secondarySubgroups.joinToString(",") { it.parent.name })
                    put("equipment", ex.equipment.name)
                    put("movementType", ex.movementType.name)
                    put("difficulty", ex.difficulty.name)
                    put("loadType", ex.loadType.name)
                    put("defaultSets", ex.defaultSets)
                    put("defaultReps", ex.defaultReps)
                    put("defaultRestSeconds", ex.defaultRestSeconds)
                    if (ex.defaultWeightKg != null) put("defaultWeightKg", ex.defaultWeightKg)
                    put("notes", ex.startingPosition)
                    put("animationPose", ex.animationPose.name)
                },
            )
        }
        root.put("customExercisesList", customExArr)
        root.put("customExercises", snapshot.customExercises.size)

        val plansArr = JSONArray()
        snapshot.allPlans.forEach { plan ->
            val daysArr = JSONArray()
            plan.days.forEach { day ->
                val exercisesArr = JSONArray()
                day.exercises.forEach { ex ->
                    exercisesArr.put(
                        JSONObject().apply {
                            put("name", ex.name)
                            put("muscleGroup", ex.muscleGroup)
                            put("targetSets", ex.targetSets)
                            put("targetReps", ex.targetReps)
                            put("loadType", ex.loadType.name)
                            if (ex.defaultWeight != null) put("defaultWeight", ex.defaultWeight)
                            put("weightUnit", ex.weightUnit.name)
                            put("sortOrder", ex.sortOrder)
                            put("restSeconds", ex.restSeconds)
                            if (ex.catalogExerciseId != null) put("catalogExerciseId", ex.catalogExerciseId)
                            if (ex.notes.isNotBlank()) put("notes", ex.notes)
                        },
                    )
                }
                daysArr.put(
                    JSONObject().apply {
                        put("dayOfWeek", day.dayOfWeek)
                        put("title", day.title)
                        put("muscleGroups", day.muscleGroups.joinToString(","))
                        put("isRestDay", day.isRestDay)
                        if (day.estimatedDurationMinutes != null) {
                            put("estimatedDurationMinutes", day.estimatedDurationMinutes)
                        }
                        put("heroImageKey", day.heroImageKey)
                        put("exercises", exercisesArr)
                    },
                )
            }
            plansArr.put(
                JSONObject().apply {
                    put("name", plan.name)
                    put("description", plan.description)
                    put("isActive", plan.isActive)
                    put("isArchived", plan.isArchived)
                    put("createdDateIso", plan.createdDate.toIsoString())
                    put("trainingDays", plan.days.count { !it.isRestDay })
                    put("days", daysArr)
                },
            )
        }
        root.put("plans", plansArr)

        val planNameById = snapshot.allPlans.associate { it.id to it.name }
        val overridesArr = JSONArray()
        snapshot.weeklyOverrides.forEach { ov ->
            val ovExercisesArr = JSONArray()
            ov.exercises.forEach { ex ->
                ovExercisesArr.put(
                    JSONObject().apply {
                        put("name", ex.name)
                        put("muscleGroup", ex.muscleGroup)
                        put("targetSets", ex.targetSets)
                        put("targetReps", ex.targetReps)
                        put("loadType", ex.loadType.name)
                        if (ex.defaultWeight != null) put("defaultWeight", ex.defaultWeight)
                        put("weightUnit", ex.weightUnit.name)
                        put("sortOrder", ex.sortOrder)
                        put("restSeconds", ex.restSeconds)
                        if (ex.catalogExerciseId != null) put("catalogExerciseId", ex.catalogExerciseId)
                        if (ex.notes.isNotBlank()) put("notes", ex.notes)
                    },
                )
            }
            overridesArr.put(
                JSONObject().apply {
                    put("planName", planNameById[ov.planId] ?: "")
                    put("weekStartIso", ov.weekStart.toIsoString())
                    put("dayOfWeek", ov.dayOfWeek)
                    put("title", ov.title)
                    put("muscleGroups", ov.muscleGroups.joinToString(","))
                    put("isRestDay", ov.isRestDay)
                    if (ov.estimatedDurationMinutes != null) put("estimatedDurationMinutes", ov.estimatedDurationMinutes)
                    put("heroImageKey", ov.heroImageKey)
                    put("updatedAtMillis", ov.updatedAtMillis)
                    put("exercises", ovExercisesArr)
                },
            )
        }
        root.put("weeklyOverrides", overridesArr)

        val sessionsArr = JSONArray()
        snapshot.allSessions.forEach { session ->
            val snapshotsArr = JSONArray()
            session.exerciseSnapshots.forEach { snap ->
                val setsArr = JSONArray()
                snap.completedSets.forEach { set ->
                    setsArr.put(
                        JSONObject().apply {
                            put("setNumber", set.setNumber)
                            put("reps", set.reps)
                            if (set.weight != null) put("weight", set.weight)
                            put("weightUnit", set.weightUnit.name)
                            put("loadType", set.loadType.name)
                            put("isPersonalRecord", set.isPersonalRecord)
                            put("completedAtMillis", set.completedAtMillis)
                            put("setType", set.setType.name)
                            if (set.rpe != null) put("rpe", set.rpe)
                            if (set.editedAtMillis != null) put("editedAtMillis", set.editedAtMillis)
                        },
                    )
                }
                snapshotsArr.put(
                    JSONObject().apply {
                        put("exerciseName", snap.exerciseName)
                        put("muscleGroup", snap.muscleGroup)
                        put("targetSets", snap.targetSets)
                        put("targetReps", snap.targetReps)
                        put("loadType", snap.loadType.name)
                        if (snap.defaultWeight != null) put("defaultWeight", snap.defaultWeight)
                        put("weightUnit", snap.weightUnit.name)
                        put("sortOrder", snap.sortOrder)
                        put("restSeconds", snap.restSeconds)
                        if (snap.catalogExerciseId != null) put("catalogExerciseId", snap.catalogExerciseId)
                        put("isSkipped", snap.isSkipped)
                        put("completedSets", setsArr)
                    },
                )
            }
            sessionsArr.put(
                JSONObject().apply {
                    put("scheduledDateIso", session.scheduledDate.toIsoString())
                    put("title", session.title)
                    put("muscleGroups", session.muscleGroups.joinToString(","))
                    put("heroImageKey", session.heroImageKey)
                    put("status", session.status.name)
                    put("startedAtMillis", session.startedAtMillis)
                    if (session.completedAtMillis != null) put("completedAtMillis", session.completedAtMillis)
                    if (session.durationSeconds != null) put("durationSeconds", session.durationSeconds)
                    put("currentExerciseIndex", session.currentExerciseIndex)
                    put("exerciseSnapshots", snapshotsArr)
                },
            )
        }
        root.put("sessions", sessionsArr)
        root.put("completedSessions", snapshot.allSessions.count { it.status == SessionStatus.COMPLETED })
        root.put("totalLoggedSets", snapshot.allSessions.sumOf { it.totalCompletedSets })

        val measurementsArr = JSONArray()
        bodyMeasurements.forEach { m ->
            measurementsArr.put(
                JSONObject().apply {
                    put("recordedDateIso", m.recordedDate.toIsoString())
                    if (m.weightKg != null) put("weightKg", m.weightKg)
                    if (m.heightCm != null) put("heightCm", m.heightCm)
                    if (m.bodyFatPercent != null) put("bodyFatPercent", m.bodyFatPercent)
                    if (m.waistCm != null) put("waistCm", m.waistCm)
                    if (m.chestCm != null) put("chestCm", m.chestCm)
                    if (m.armsCm != null) put("armsCm", m.armsCm)
                    if (m.notes.isNotBlank()) put("notes", m.notes)
                    put("recordedAtMillis", m.recordedAtMillis)
                },
            )
        }
        root.put("bodyMeasurements", measurementsArr)

        return root.toString(2)
    }

    data class ParsedBackup(
        val displayName: String?,
        val preferredUnit: WeightUnit?,
        val trainingFrequency: String? = null,
        val trainingGoal: String? = null,
        val experienceLevel: String? = null,
        val equipmentPreference: String? = null,
        val customMuscleGroups: List<CustomMuscleGroupEntity>,
        val customExercises: List<CustomExerciseEntity>,
        val plans: List<ParsedPlan>,
        val weeklyOverrides: List<ParsedWeeklyOverride> = emptyList(),
        val sessions: List<ParsedSession>,
        val bodyMeasurements: List<BodyMeasurementEntity> = emptyList(),
    )

    data class ParsedWeeklyOverride(
        val planName: String,
        val entity: WeeklyScheduleOverrideEntity,
        val exercises: List<WeeklyOverrideExerciseEntity>,
    )

    data class ParsedPlan(
        val entity: WorkoutPlanEntity,
        val days: List<ParsedDay>,
    )

    data class ParsedDay(
        val entity: WorkoutDayEntity,
        val exercises: List<PlannedExerciseEntity>,
    )

    data class ParsedSession(
        val entity: WorkoutSessionEntity,
        val snapshots: List<ParsedSnapshot>,
    )

    data class ParsedSnapshot(
        val entity: SessionExerciseSnapshotEntity,
        val sets: List<CompletedSetEntity>,
    )

    fun parseAndValidate(
        rawJson: String,
        fallbackDate: TrainingDate,
        nowMillis: Long,
    ): Result<ParsedBackup> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Paste a valid TRAINING backup JSON before restoring."))
        }
        if (trimmed.toByteArray().size > MAX_BACKUP_BYTES) {
            return Result.failure(IllegalArgumentException("Backup payload exceeds maximum supported size."))
        }
        return runCatching {
            val root = JSONObject(trimmed)
            val schemaVersion = root.optInt("schemaVersion", -1)
            if (schemaVersion < 2) {
                throw IllegalArgumentException("Unsupported or missing TRAINING backup schemaVersion.")
            }

            val profileObj = root.optJSONObject("profile")
            val displayName = profileObj?.optString("displayName")?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            val preferredUnit = profileObj?.optString("preferredUnit")?.let { raw ->
                WeightUnit.entries.firstOrNull { it.name == raw }
            }
            val trainingFrequency = profileObj?.optString("trainingFrequency")?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            val trainingGoal = profileObj?.optString("trainingGoal")?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            val experienceLevel = profileObj?.optString("experienceLevel")?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            val equipmentPreference = profileObj?.optString("equipmentPreference")?.trim()?.take(40)?.takeIf { it.isNotEmpty() }

            val customMuscles = mutableListOf<CustomMuscleGroupEntity>()
            root.optJSONArray("customMuscleGroupsList")?.let { arr ->
                for (i in 0 until arr.length().coerceAtMost(100)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim().uppercase().take(40)
                    if (name.isEmpty()) continue
                    val parentRaw = obj.optString("parentGroup").trim().uppercase()
                    val parent = PresetMuscleGroup.entries.firstOrNull { it.name == parentRaw }?.name
                    customMuscles += CustomMuscleGroupEntity(name = name, parentGroup = parent)
                }
            }

            val customExercises = mutableListOf<CustomExerciseEntity>()
            root.optJSONArray("customExercisesList")?.let { arr ->
                for (i in 0 until arr.length().coerceAtMost(200)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim().take(80)
                    if (name.isEmpty()) continue
                    val primary = obj.optString("primaryGroup").trim().uppercase().ifBlank { PresetMuscleGroup.CHEST.name }
                    val equip = EquipmentCategory.entries.firstOrNull { it.name == obj.optString("equipment") }?.name
                        ?: EquipmentCategory.DUMBBELL.name
                    val movement = MovementClassification.entries.firstOrNull { it.name == obj.optString("movementType") }?.name
                        ?: MovementClassification.COMPOUND.name
                    val diff = ExerciseDifficulty.entries.firstOrNull { it.name == obj.optString("difficulty") }?.name
                        ?: ExerciseDifficulty.INTERMEDIATE.name
                    val loadType = ExerciseLoadType.entries.firstOrNull { it.name == obj.optString("loadType") }?.name
                        ?: ExerciseLoadType.EXTERNAL_WEIGHT.name
                    val pose = ExerciseAnimationPose.entries.firstOrNull { it.name == obj.optString("animationPose") }?.name
                        ?: ExerciseReferenceCatalog.defaultPoseForMuscle(primary).name
                    val weightKg = if (obj.has("defaultWeightKg") && !obj.isNull("defaultWeightKg")) {
                        obj.optDouble("defaultWeightKg").takeIf { !it.isNaN() && it > 0.0 }
                    } else null
                    customExercises += CustomExerciseEntity(
                        name = name,
                        primaryGroup = primary,
                        secondaryGroupsCsv = obj.optString("secondaryGroups", "").take(160),
                        equipment = equip,
                        movementType = movement,
                        difficulty = diff,
                        loadType = loadType,
                        defaultSets = obj.optInt("defaultSets", 3).coerceIn(1, 12),
                        defaultReps = obj.optInt("defaultReps", 10).coerceIn(1, 100),
                        defaultRestSeconds = obj.optInt("defaultRestSeconds", 90).coerceIn(15, 600),
                        defaultWeightKg = weightKg,
                        notes = obj.optString("notes", "").take(400),
                        animationPose = pose,
                    )
                }
            }

            val parsedPlans = mutableListOf<ParsedPlan>()
            root.optJSONArray("plans")?.let { arr ->
                for (i in 0 until arr.length().coerceAtMost(MAX_PLANS)) {
                    val pObj = arr.optJSONObject(i) ?: continue
                    val pName = pObj.optString("name").trim().uppercase().take(80)
                    if (pName.isEmpty()) continue
                    val daysArr = pObj.optJSONArray("days") ?: continue
                    val createdIso = TrainingDate.fromIsoStringOrNull(pObj.optString("createdDateIso"))
                        ?.toIsoString() ?: fallbackDate.toIsoString()
                    val parsedDays = mutableListOf<ParsedDay>()
                    val seenDays = mutableSetOf<Int>()
                    for (dIdx in 0 until daysArr.length().coerceAtMost(7)) {
                        val dObj = daysArr.optJSONObject(dIdx) ?: continue
                        val dow = dObj.optInt("dayOfWeek", dIdx + 1).coerceIn(1, 7)
                        if (!seenDays.add(dow)) continue
                        val isRest = dObj.optBoolean("isRestDay", false)
                        val title = dObj.optString("title").trim().uppercase().ifBlank {
                            if (isRest) "RECOVERY DAY" else "DAY $dow TRAINING"
                        }.take(80)
                        val estMin = if (dObj.has("estimatedDurationMinutes") && !dObj.isNull("estimatedDurationMinutes")) {
                            dObj.optInt("estimatedDurationMinutes").takeIf { it > 0 }
                        } else null
                        val exercises = mutableListOf<PlannedExerciseEntity>()
                        dObj.optJSONArray("exercises")?.let { exArr ->
                            for (eIdx in 0 until exArr.length().coerceAtMost(40)) {
                                val eObj = exArr.optJSONObject(eIdx) ?: continue
                                val exName = eObj.optString("name").trim().take(80)
                                if (exName.isEmpty()) continue
                                val lt = ExerciseLoadType.entries.firstOrNull { it.name == eObj.optString("loadType") }?.name
                                    ?: ExerciseLoadType.EXTERNAL_WEIGHT.name
                                val wu = WeightUnit.entries.firstOrNull { it.name == eObj.optString("weightUnit") }?.name
                                    ?: WeightUnit.KG.name
                                val wt = if (eObj.has("defaultWeight") && !eObj.isNull("defaultWeight")) {
                                    eObj.optDouble("defaultWeight").takeIf { !it.isNaN() && it > 0.0 }
                                } else null
                                exercises += PlannedExerciseEntity(
                                    workoutDayId = 0,
                                    name = exName,
                                    muscleGroup = eObj.optString("muscleGroup", PresetMuscleGroup.CHEST.name).trim().uppercase().take(40),
                                    targetSets = eObj.optInt("targetSets", 3).coerceIn(1, 12),
                                    targetReps = eObj.optInt("targetReps", 10).coerceIn(1, 100),
                                    loadType = lt,
                                    defaultWeight = if (lt == ExerciseLoadType.EXTERNAL_WEIGHT.name) wt else null,
                                    weightUnit = wu,
                                    sortOrder = eIdx,
                                    restSeconds = eObj.optInt("restSeconds", 90).coerceIn(15, 600),
                                    catalogExerciseId = eObj.optString("catalogExerciseId").takeIf { it.isNotBlank() },
                                    notes = eObj.optString("notes", "").take(300),
                                )
                            }
                        }
                        parsedDays += ParsedDay(
                            entity = WorkoutDayEntity(
                                planId = 0,
                                dayOfWeek = dow,
                                title = title,
                                muscleGroupsCsv = if (isRest) "" else dObj.optString("muscleGroups", "").take(200),
                                isRestDay = isRest,
                                estimatedDurationMinutes = if (isRest) null else estMin,
                                heroImageKey = dObj.optString("heroImageKey", if (isRest) "recovery" else "strength").take(30),
                                sortOrder = dow - 1,
                            ),
                            exercises = exercises,
                        )
                    }
                    if (parsedDays.isNotEmpty()) {
                        parsedPlans += ParsedPlan(
                            entity = WorkoutPlanEntity(
                                name = pName,
                                description = pObj.optString("description", "").take(200),
                                isActive = pObj.optBoolean("isActive", false) && !pObj.optBoolean("isArchived", false),
                                createdDateIso = createdIso,
                                updatedAtMillis = nowMillis - i,
                                isSampleData = false,
                                isArchived = pObj.optBoolean("isArchived", false),
                            ),
                            days = parsedDays,
                        )
                    }
                }
            }

            val parsedSessions = mutableListOf<ParsedSession>()
            root.optJSONArray("sessions")?.let { arr ->
                for (i in 0 until arr.length().coerceAtMost(MAX_SESSIONS)) {
                    val sObj = arr.optJSONObject(i) ?: continue
                    val dateIso = TrainingDate.fromIsoStringOrNull(sObj.optString("scheduledDateIso"))
                        ?.toIsoString() ?: fallbackDate.toIsoString()
                    val status = SessionStatus.entries.firstOrNull { it.name == sObj.optString("status") }
                        ?: SessionStatus.COMPLETED
                    val startedAt = sObj.optLong("startedAtMillis", nowMillis).coerceAtLeast(1L)
                    val completedAt = if (sObj.has("completedAtMillis") && !sObj.isNull("completedAtMillis")) {
                        sObj.optLong("completedAtMillis").takeIf { it > 0L }
                    } else null
                    val durationSec = if (status == SessionStatus.CANCELLED) {
                        null
                    } else if (sObj.has("durationSeconds") && !sObj.isNull("durationSeconds")) {
                        sObj.optLong("durationSeconds").takeIf { it > 0L }
                    } else null

                    val snapshots = mutableListOf<ParsedSnapshot>()
                    sObj.optJSONArray("exerciseSnapshots")?.let { snapArr ->
                        for (snIdx in 0 until snapArr.length().coerceAtMost(40)) {
                            val snObj = snapArr.optJSONObject(snIdx) ?: continue
                            val exName = snObj.optString("exerciseName").trim().take(80)
                            if (exName.isEmpty()) continue
                            val lt = ExerciseLoadType.entries.firstOrNull { it.name == snObj.optString("loadType") }?.name
                                ?: ExerciseLoadType.EXTERNAL_WEIGHT.name
                            val wu = WeightUnit.entries.firstOrNull { it.name == snObj.optString("weightUnit") }?.name
                                ?: WeightUnit.KG.name
                            val defW = if (snObj.has("defaultWeight") && !snObj.isNull("defaultWeight")) {
                                snObj.optDouble("defaultWeight").takeIf { !it.isNaN() && it > 0.0 }
                            } else null

                            val sets = mutableListOf<CompletedSetEntity>()
                            snObj.optJSONArray("completedSets")?.let { setArr ->
                                for (stIdx in 0 until setArr.length().coerceAtMost(50)) {
                                    val stObj = setArr.optJSONObject(stIdx) ?: continue
                                    val reps = stObj.optInt("reps", 0)
                                    if (reps <= 0) continue
                                    val setLt = ExerciseLoadType.entries.firstOrNull { it.name == stObj.optString("loadType") }?.name
                                        ?: lt
                                    val setWu = WeightUnit.entries.firstOrNull { it.name == stObj.optString("weightUnit") }?.name
                                        ?: wu
                                    val setWeight = if (stObj.has("weight") && !stObj.isNull("weight")) {
                                        stObj.optDouble("weight").takeIf { !it.isNaN() && it > 0.0 }
                                    } else null
                                    val setType = SetType.entries.firstOrNull { it.name == stObj.optString("setType") }?.name
                                        ?: SetType.WORKING.name
                                    val setRpe = if (stObj.has("rpe") && !stObj.isNull("rpe")) {
                                        stObj.optDouble("rpe").takeIf { !it.isNaN() && it in 1.0..10.0 }
                                    } else null
                                    val editedAt = if (stObj.has("editedAtMillis") && !stObj.isNull("editedAtMillis")) {
                                        stObj.optLong("editedAtMillis").takeIf { it > 0L }
                                    } else null
                                    sets += CompletedSetEntity(
                                        sessionId = 0,
                                        sessionExerciseId = 0,
                                        setNumber = stObj.optInt("setNumber", stIdx + 1).coerceAtLeast(1),
                                        reps = reps.coerceAtMost(500),
                                        weight = if (setLt == ExerciseLoadType.EXTERNAL_WEIGHT.name) setWeight else null,
                                        weightUnit = setWu,
                                        loadType = setLt,
                                        isPersonalRecord = stObj.optBoolean("isPersonalRecord", false),
                                        completedAtMillis = stObj.optLong("completedAtMillis", startedAt),
                                        setType = setType,
                                        rpe = setRpe,
                                        editedAtMillis = editedAt,
                                    )
                                }
                            }

                            snapshots += ParsedSnapshot(
                                entity = SessionExerciseSnapshotEntity(
                                    sessionId = 0,
                                    sourcePlannedExerciseId = null,
                                    exerciseName = exName,
                                    muscleGroup = snObj.optString("muscleGroup", PresetMuscleGroup.CHEST.name).trim().uppercase().take(40),
                                    targetSets = snObj.optInt("targetSets", 3).coerceIn(1, 12),
                                    targetReps = snObj.optInt("targetReps", 10).coerceIn(1, 100),
                                    loadType = lt,
                                    defaultWeight = if (lt == ExerciseLoadType.EXTERNAL_WEIGHT.name) defW else null,
                                    weightUnit = wu,
                                    sortOrder = snIdx,
                                    restSeconds = snObj.optInt("restSeconds", 90).coerceIn(15, 600),
                                    catalogExerciseId = snObj.optString("catalogExerciseId").takeIf { it.isNotBlank() },
                                    isSkipped = snObj.optBoolean("isSkipped", false),
                                ),
                                sets = sets,
                            )
                        }
                    }

                    parsedSessions += ParsedSession(
                        entity = WorkoutSessionEntity(
                            sourcePlanId = null,
                            sourceWorkoutDayId = null,
                            scheduledDateIso = dateIso,
                            snapshotTitle = sObj.optString("title", "WORKOUT SESSION").trim().uppercase().take(80),
                            snapshotMuscleGroupsCsv = sObj.optString("muscleGroups", "").take(200),
                            snapshotHeroImageKey = sObj.optString("heroImageKey", "strength").take(30),
                            status = status.name,
                            startedAtMillis = startedAt,
                            completedAtMillis = completedAt,
                            durationSeconds = durationSec,
                            currentExerciseIndex = sObj.optInt("currentExerciseIndex", 0).coerceAtLeast(0),
                            isSampleData = false,
                        ),
                        snapshots = snapshots,
                    )
                }
            }

            val parsedOverrides = mutableListOf<ParsedWeeklyOverride>()
            root.optJSONArray("weeklyOverrides")?.let { arr ->
                for (i in 0 until arr.length().coerceAtMost(500)) {
                    val oObj = arr.optJSONObject(i) ?: continue
                    val weekStart = TrainingDate.fromIsoStringOrNull(oObj.optString("weekStartIso"))?.startOfIsoWeek()
                        ?: continue
                    val dow = oObj.optInt("dayOfWeek", 1).coerceIn(1, 7)
                    val isRest = oObj.optBoolean("isRestDay", false)
                    val title = oObj.optString("title").trim().uppercase().ifBlank {
                        if (isRest) "REST DAY" else "DAY $dow TRAINING"
                    }.take(80)
                    val estMin = if (oObj.has("estimatedDurationMinutes") && !oObj.isNull("estimatedDurationMinutes")) {
                        oObj.optInt("estimatedDurationMinutes").takeIf { it > 0 }
                    } else null
                    val ovExercises = mutableListOf<WeeklyOverrideExerciseEntity>()
                    oObj.optJSONArray("exercises")?.let { exArr ->
                        for (eIdx in 0 until exArr.length().coerceAtMost(40)) {
                            val eObj = exArr.optJSONObject(eIdx) ?: continue
                            val exName = eObj.optString("name").trim().take(80)
                            if (exName.isEmpty()) continue
                            val lt = ExerciseLoadType.entries.firstOrNull { it.name == eObj.optString("loadType") }?.name
                                ?: ExerciseLoadType.EXTERNAL_WEIGHT.name
                            val wu = WeightUnit.entries.firstOrNull { it.name == eObj.optString("weightUnit") }?.name
                                ?: WeightUnit.KG.name
                            val wt = if (eObj.has("defaultWeight") && !eObj.isNull("defaultWeight")) {
                                eObj.optDouble("defaultWeight").takeIf { !it.isNaN() && it > 0.0 }
                            } else null
                            ovExercises += WeeklyOverrideExerciseEntity(
                                overrideId = 0,
                                name = exName,
                                muscleGroup = eObj.optString("muscleGroup", PresetMuscleGroup.CHEST.name).trim().uppercase().take(40),
                                targetSets = eObj.optInt("targetSets", 3).coerceIn(1, 12),
                                targetReps = eObj.optInt("targetReps", 10).coerceIn(1, 100),
                                loadType = lt,
                                defaultWeight = if (lt == ExerciseLoadType.EXTERNAL_WEIGHT.name) wt else null,
                                weightUnit = wu,
                                sortOrder = eIdx,
                                restSeconds = eObj.optInt("restSeconds", 90).coerceIn(15, 600),
                                catalogExerciseId = eObj.optString("catalogExerciseId").takeIf { it.isNotBlank() },
                                notes = eObj.optString("notes", "").take(300),
                            )
                        }
                    }
                    parsedOverrides += ParsedWeeklyOverride(
                        planName = oObj.optString("planName", "").trim().uppercase().take(80),
                        entity = WeeklyScheduleOverrideEntity(
                            planId = 0,
                            weekStartIso = weekStart.toIsoString(),
                            dayOfWeek = dow,
                            title = title,
                            muscleGroupsCsv = if (isRest) "" else oObj.optString("muscleGroups", "").take(200),
                            isRestDay = isRest,
                            estimatedDurationMinutes = if (isRest) null else estMin,
                            heroImageKey = oObj.optString("heroImageKey", if (isRest) "recovery" else "strength").take(30),
                            updatedAtMillis = oObj.optLong("updatedAtMillis", nowMillis),
                        ),
                        exercises = ovExercises,
                    )
                }
            }

            val parsedMeasurements = mutableListOf<BodyMeasurementEntity>()
            root.optJSONArray("bodyMeasurements")?.let { arr ->
                for (i in 0 until arr.length().coerceAtMost(2000)) {
                    val mObj = arr.optJSONObject(i) ?: continue
                    val dateIso = TrainingDate.fromIsoStringOrNull(mObj.optString("recordedDateIso"))
                        ?.toIsoString() ?: fallbackDate.toIsoString()
                    val weightKg = if (mObj.has("weightKg") && !mObj.isNull("weightKg")) {
                        mObj.optDouble("weightKg").takeIf { !it.isNaN() && it > 0.0 }?.coerceIn(20.0, 400.0)
                    } else null
                    val heightCm = if (mObj.has("heightCm") && !mObj.isNull("heightCm")) {
                        mObj.optDouble("heightCm").takeIf { !it.isNaN() && it > 0.0 }?.coerceIn(80.0, 260.0)
                    } else null
                    val bf = if (mObj.has("bodyFatPercent") && !mObj.isNull("bodyFatPercent")) {
                        mObj.optDouble("bodyFatPercent").takeIf { !it.isNaN() && it > 0.0 }?.coerceIn(2.0, 65.0)
                    } else null
                    val waist = if (mObj.has("waistCm") && !mObj.isNull("waistCm")) {
                        mObj.optDouble("waistCm").takeIf { !it.isNaN() && it > 0.0 }?.coerceIn(40.0, 220.0)
                    } else null
                    val chest = if (mObj.has("chestCm") && !mObj.isNull("chestCm")) {
                        mObj.optDouble("chestCm").takeIf { !it.isNaN() && it > 0.0 }?.coerceIn(50.0, 220.0)
                    } else null
                    val arms = if (mObj.has("armsCm") && !mObj.isNull("armsCm")) {
                        mObj.optDouble("armsCm").takeIf { !it.isNaN() && it > 0.0 }?.coerceIn(15.0, 80.0)
                    } else null
                    if (weightKg == null && heightCm == null && bf == null && waist == null && chest == null && arms == null) {
                        continue
                    }
                    parsedMeasurements += BodyMeasurementEntity(
                        recordedDateIso = dateIso,
                        weightKg = weightKg,
                        heightCm = heightCm,
                        bodyFatPercent = bf,
                        waistCm = waist,
                        chestCm = chest,
                        armsCm = arms,
                        notes = mObj.optString("notes", "").take(180),
                        recordedAtMillis = mObj.optLong("recordedAtMillis", nowMillis).coerceAtLeast(1L),
                        isSampleData = false,
                    )
                }
            }

            if (
                parsedPlans.isEmpty() &&
                parsedSessions.isEmpty() &&
                customExercises.isEmpty() &&
                customMuscles.isEmpty() &&
                parsedMeasurements.isEmpty()
            ) {
                throw IllegalArgumentException("Backup JSON contains no restorable plans, sessions, measurements, or custom exercises.")
            }

            ParsedBackup(
                displayName = displayName,
                preferredUnit = preferredUnit,
                trainingFrequency = trainingFrequency,
                trainingGoal = trainingGoal,
                experienceLevel = experienceLevel,
                equipmentPreference = equipmentPreference,
                customMuscleGroups = customMuscles,
                customExercises = customExercises,
                plans = parsedPlans,
                weeklyOverrides = parsedOverrides,
                sessions = parsedSessions,
                bodyMeasurements = parsedMeasurements,
            )
        }
    }
}
