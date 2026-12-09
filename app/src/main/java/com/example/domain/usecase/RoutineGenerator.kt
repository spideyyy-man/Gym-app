package com.example.domain.usecase

import com.example.domain.model.EquipmentCategory
import com.example.domain.model.EquipmentPreference
import com.example.domain.model.ExerciseDefinition
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.ExperienceLevelPreference
import com.example.domain.model.PresetMuscleGroup
import com.example.domain.model.TrainingFrequencyPreference
import com.example.domain.model.TrainingGoalPreference

data class GeneratedRoutineDay(
    val dayOfWeek: Int, // 1=Mon .. 7=Sun
    val title: String,
    val muscleGroups: List<String>,
    val isRestDay: Boolean,
    val suggestedExercises: List<ExerciseDefinition>,
    val targetSets: Int,
    val targetReps: Int,
    val restSeconds: Int,
)

data class GeneratedWeeklyRoutine(
    val planName: String,
    val description: String,
    val isConservativeDefault: Boolean,
    val days: List<GeneratedRoutineDay>,
)

/**
 * TRAINING 3.0 Intelligent, Skip-Friendly Weekly Routine Generator.
 *
 * Adapts to optional training frequency, goal, experience, and equipment preferences.
 * - Uses strictly anatomical muscle groups (CHEST, BACK, SHOULDERS, ARMS, LEGS, CORE).
 * - Never pretends one universal split fits everyone; when inputs are skipped, produces
 *   a conservative, balanced 3-day starting schedule clearly labelled as editable.
 * - Never prescribes loads based on bodyweight.
 */
object RoutineGenerator {

    fun generate(
        frequency: TrainingFrequencyPreference?,
        goal: TrainingGoalPreference?,
        experience: ExperienceLevelPreference?,
        equipment: EquipmentPreference?,
    ): GeneratedWeeklyRoutine {
        val isDefault = frequency == null &&
            (goal == null || goal == TrainingGoalPreference.UNDECIDED) &&
            (experience == null || experience == ExperienceLevelPreference.UNSPECIFIED) &&
            equipment == null

        val effectiveFrequency = frequency ?: when (experience) {
            ExperienceLevelPreference.ADVANCED -> TrainingFrequencyPreference.DAYS_5
            ExperienceLevelPreference.INTERMEDIATE -> TrainingFrequencyPreference.DAYS_4
            else -> TrainingFrequencyPreference.DAYS_3
        }

        val (sets, reps, restSec) = when (goal) {
            TrainingGoalPreference.STRENGTH -> Triple(4, 5, 150)
            TrainingGoalPreference.HYPERTROPHY -> Triple(3, 10, 90)
            TrainingGoalPreference.ATHLETIC -> Triple(3, 8, 90)
            else -> Triple(3, 10, 90)
        }

        val adjustedSets = when (experience) {
            ExperienceLevelPreference.BEGINNER -> sets.coerceAtMost(3)
            ExperienceLevelPreference.ADVANCED -> (sets + 1).coerceAtMost(5)
            else -> sets
        }

        val exerciseCountPerDay = when (experience) {
            ExperienceLevelPreference.BEGINNER -> 4
            ExperienceLevelPreference.ADVANCED -> 5
            else -> 4
        }

        val allowedEquipment: Set<EquipmentCategory> = when (equipment) {
            EquipmentPreference.HOME_BODYWEIGHT -> setOf(
                EquipmentCategory.BODYWEIGHT,
                EquipmentCategory.BAND,
            )
            EquipmentPreference.DUMBBELLS_BASIC -> setOf(
                EquipmentCategory.DUMBBELL,
                EquipmentCategory.BODYWEIGHT,
                EquipmentCategory.KETTLEBELL,
                EquipmentCategory.BAND,
            )
            else -> EquipmentCategory.entries.toSet()
        }

        val dayTemplates: List<Triple<Int, String, List<String>>> = when (effectiveFrequency) {
            TrainingFrequencyPreference.DAYS_2 -> listOf(
                Triple(1, "FULL BODY A", listOf("CHEST", "BACK", "LEGS", "CORE")),
                Triple(2, "REST DAY", emptyList()),
                Triple(3, "REST DAY", emptyList()),
                Triple(4, "FULL BODY B", listOf("SHOULDERS", "BACK", "LEGS", "ARMS")),
                Triple(5, "REST DAY", emptyList()),
                Triple(6, "REST DAY", emptyList()),
                Triple(7, "REST DAY", emptyList()),
            )
            TrainingFrequencyPreference.DAYS_3, TrainingFrequencyPreference.FLEXIBLE -> listOf(
                Triple(1, "CHEST, BACK & CORE", listOf("CHEST", "BACK", "CORE")),
                Triple(2, "REST DAY", emptyList()),
                Triple(3, "LEGS & SHOULDERS", listOf("LEGS", "SHOULDERS")),
                Triple(4, "REST DAY", emptyList()),
                Triple(5, "CHEST, BACK & ARMS", listOf("CHEST", "BACK", "ARMS")),
                Triple(6, "REST DAY", emptyList()),
                Triple(7, "REST DAY", emptyList()),
            )
            TrainingFrequencyPreference.DAYS_4 -> listOf(
                Triple(1, "CHEST, SHOULDERS & ARMS", listOf("CHEST", "SHOULDERS", "ARMS")),
                Triple(2, "LEGS & CORE", listOf("LEGS", "CORE")),
                Triple(3, "REST DAY", emptyList()),
                Triple(4, "BACK, SHOULDERS & ARMS", listOf("BACK", "SHOULDERS", "ARMS")),
                Triple(5, "LEGS & CORE", listOf("LEGS", "CORE")),
                Triple(6, "REST DAY", emptyList()),
                Triple(7, "REST DAY", emptyList()),
            )
            TrainingFrequencyPreference.DAYS_5 -> listOf(
                Triple(1, "CHEST & TRICEPS", listOf("CHEST", "ARMS")),
                Triple(2, "BACK & BICEPS", listOf("BACK", "ARMS")),
                Triple(3, "REST DAY", emptyList()),
                Triple(4, "LEGS", listOf("LEGS")),
                Triple(5, "SHOULDERS & ARMS", listOf("SHOULDERS", "ARMS")),
                Triple(6, "CORE & CONDITIONING", listOf("CORE", "BACK")),
                Triple(7, "REST DAY", emptyList()),
            )
            TrainingFrequencyPreference.DAYS_6 -> listOf(
                Triple(1, "CHEST & SHOULDERS", listOf("CHEST", "SHOULDERS")),
                Triple(2, "BACK & ARMS", listOf("BACK", "ARMS")),
                Triple(3, "LEGS & CORE", listOf("LEGS", "CORE")),
                Triple(4, "CHEST & ARMS", listOf("CHEST", "ARMS")),
                Triple(5, "BACK & SHOULDERS", listOf("BACK", "SHOULDERS")),
                Triple(6, "LEGS & CORE", listOf("LEGS", "CORE")),
                Triple(7, "REST DAY", emptyList()),
            )
        }

        val usedAcrossWeek = mutableSetOf<String>()
        val days = dayTemplates.map { (dow, title, muscles) ->
            val isRest = muscles.isEmpty()
            val picked = if (isRest) {
                emptyList()
            } else {
                pickExercisesForMuscles(
                    muscles = muscles,
                    allowedEquipment = allowedEquipment,
                    targetCount = exerciseCountPerDay,
                    avoidIds = usedAcrossWeek,
                ).also { chosen -> chosen.forEach { usedAcrossWeek.add(it.id) } }
            }
            GeneratedRoutineDay(
                dayOfWeek = dow,
                title = title,
                muscleGroups = muscles,
                isRestDay = isRest,
                suggestedExercises = picked,
                targetSets = adjustedSets,
                targetReps = reps,
                restSeconds = restSec,
            )
        }

        val goalLabel = when (goal) {
            TrainingGoalPreference.STRENGTH -> "STRENGTH"
            TrainingGoalPreference.HYPERTROPHY -> "HYPERTROPHY"
            TrainingGoalPreference.ATHLETIC -> "ATHLETIC"
            TrainingGoalPreference.GENERAL_FITNESS -> "FITNESS"
            else -> "BALANCED"
        }

        val planName = when {
            isDefault -> "STARTER 3-DAY SCHEDULE"
            effectiveFrequency == TrainingFrequencyPreference.FLEXIBLE -> "FLEXIBLE $goalLabel SCHEDULE"
            else -> "${effectiveFrequency.daysPerWeek}-DAY $goalLabel SCHEDULE"
        }

        val description = if (isDefault) {
            "Conservative, balanced starting schedule — edit any day or week freely anytime."
        } else {
            val parts = buildList {
                add(effectiveFrequency.label)
                goal?.takeIf { it != TrainingGoalPreference.UNDECIDED }?.let { add(it.label) }
                equipment?.let { add(it.label) }
            }
            "Starting schedule tailored to ${parts.joinToString(" · ")}. Fully editable week by week."
        }

        return GeneratedWeeklyRoutine(
            planName = planName,
            description = description,
            isConservativeDefault = isDefault,
            days = days,
        )
    }

    /**
     * Picks a balanced set of real exercises from the catalog matching the given anatomical
     * muscles (supports both major groups like CHEST/LEGS and subdivisions like BICEPS/TRICEPS/QUADS).
     */
    fun suggestExercisesForMuscles(
        muscles: List<String>,
        equipment: EquipmentPreference? = null,
        targetCount: Int = 4,
        avoidIds: Set<String> = emptySet(),
    ): List<ExerciseDefinition> {
        val allowedEquipment: Set<EquipmentCategory> = when (equipment) {
            EquipmentPreference.HOME_BODYWEIGHT -> setOf(
                EquipmentCategory.BODYWEIGHT,
                EquipmentCategory.BAND,
            )
            EquipmentPreference.DUMBBELLS_BASIC -> setOf(
                EquipmentCategory.DUMBBELL,
                EquipmentCategory.BODYWEIGHT,
                EquipmentCategory.KETTLEBELL,
                EquipmentCategory.BAND,
            )
            else -> EquipmentCategory.entries.toSet()
        }
        return pickExercisesForMuscles(
            muscles = muscles,
            allowedEquipment = allowedEquipment,
            targetCount = targetCount.coerceIn(1, 8),
            avoidIds = avoidIds,
        )
    }

    private fun pickExercisesForMuscles(
        muscles: List<String>,
        allowedEquipment: Set<EquipmentCategory>,
        targetCount: Int,
        avoidIds: Set<String>,
    ): List<ExerciseDefinition> {
        val catalog = ExerciseReferenceCatalog.presetExercises
        val selected = mutableListOf<ExerciseDefinition>()
        val chosenIds = mutableSetOf<String>()

        fun matchesToken(def: ExerciseDefinition, muscleToken: String): Boolean {
            val token = muscleToken.trim().uppercase()
            if (token.isEmpty()) return false
            if (def.primaryGroup.equals(token, ignoreCase = true)) return true
            if (def.primarySubgroups.any { it.displayName.equals(token, ignoreCase = true) || it.name.equals(token, ignoreCase = true) }) {
                return true
            }
            val sub = com.example.domain.model.PresetMuscleSubgroup.entries.firstOrNull {
                it.displayName.equals(token, ignoreCase = true) || it.name.equals(token, ignoreCase = true)
            }
            return sub != null && def.primaryGroup.equals(sub.parent.name, ignoreCase = true)
        }

        fun findCandidate(muscle: String, preferUnused: Boolean): ExerciseDefinition? {
            // Prefer exact primary subgroup match first, then major group match
            val exactPool = catalog.filter { def ->
                def.id !in chosenIds && (
                    def.primaryGroup.equals(muscle.trim(), ignoreCase = true) ||
                        def.primarySubgroups.any {
                            it.displayName.equals(muscle.trim(), ignoreCase = true) ||
                                it.name.equals(muscle.trim(), ignoreCase = true)
                        }
                    )
            }
            val pool = exactPool.ifEmpty {
                catalog.filter { it.id !in chosenIds && matchesToken(it, muscle) }
            }
            val eqFiltered = pool.filter { it.equipment in allowedEquipment }.ifEmpty { pool }
            if (preferUnused) {
                eqFiltered.firstOrNull { it.id !in avoidIds }?.let { return it }
            }
            return eqFiltered.firstOrNull()
        }

        // Round 1: guarantee at least one exercise per assigned muscle group
        muscles.forEach { muscle ->
            if (selected.size < targetCount) {
                findCandidate(muscle, preferUnused = true)?.let {
                    selected.add(it)
                    chosenIds.add(it.id)
                }
            }
        }
        // Round 2: fill up to targetCount cycling through assigned muscles
        var idx = 0
        var guard = 0
        while (selected.size < targetCount && muscles.isNotEmpty() && guard < 12) {
            val muscle = muscles[idx % muscles.size]
            val candidate = findCandidate(muscle, preferUnused = true)
                ?: findCandidate(muscle, preferUnused = false)
            if (candidate != null) {
                selected.add(candidate)
                chosenIds.add(candidate.id)
            }
            idx++
            guard++
        }
        return selected
    }
}
