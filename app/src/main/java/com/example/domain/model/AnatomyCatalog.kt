package com.example.domain.model

import com.example.data.local.ExerciseLoadType

/**
 * Primary Anatomical Muscle Group Classification System (6 preset major groups).
 * Strictly anatomical: Push, Pull, Upper, Lower, and Recovery are NEVER muscle groups.
 */
enum class PresetMuscleGroup(val displayName: String) {
    CHEST("CHEST"),
    BACK("BACK"),
    SHOULDERS("SHOULDERS"),
    ARMS("ARMS"),
    LEGS("LEGS"),
    CORE("CORE"),
}

/**
 * Preset Anatomical Subgroups (20 reference anatomical regions).
 */
enum class PresetMuscleSubgroup(
    val id: String,
    val displayName: String,
    val parent: PresetMuscleGroup,
) {
    // CHEST
    UPPER_CHEST("upper_chest", "Upper Chest", PresetMuscleGroup.CHEST),
    MIDDLE_CHEST("middle_chest", "Middle Chest", PresetMuscleGroup.CHEST),
    LOWER_CHEST("lower_chest", "Lower Chest", PresetMuscleGroup.CHEST),

    // BACK
    LATISSIMUS_DORSI("latissimus_dorsi", "Latissimus Dorsi", PresetMuscleGroup.BACK),
    TRAPEZIUS("trapezius", "Trapezius", PresetMuscleGroup.BACK),
    RHOMBOIDS("rhomboids", "Rhomboids", PresetMuscleGroup.BACK),
    LOWER_BACK("lower_back", "Lower Back", PresetMuscleGroup.BACK),

    // SHOULDERS
    ANTERIOR_DELTOID("anterior_deltoid", "Anterior Deltoid", PresetMuscleGroup.SHOULDERS),
    LATERAL_DELTOID("lateral_deltoid", "Lateral Deltoid", PresetMuscleGroup.SHOULDERS),
    POSTERIOR_DELTOID("posterior_deltoid", "Posterior Deltoid", PresetMuscleGroup.SHOULDERS),

    // ARMS
    BICEPS("biceps", "Biceps", PresetMuscleGroup.ARMS),
    TRICEPS("triceps", "Triceps", PresetMuscleGroup.ARMS),
    FOREARMS("forearms", "Forearms", PresetMuscleGroup.ARMS),

    // LEGS
    QUADRICEPS("quadriceps", "Quadriceps", PresetMuscleGroup.LEGS),
    HAMSTRINGS("hamstrings", "Hamstrings", PresetMuscleGroup.LEGS),
    GLUTES("glutes", "Glutes", PresetMuscleGroup.LEGS),
    CALVES("calves", "Calves", PresetMuscleGroup.LEGS),

    // CORE
    RECTUS_ABDOMINIS("rectus_abdominis", "Rectus Abdominis", PresetMuscleGroup.CORE),
    OBLIQUES("obliques", "Obliques", PresetMuscleGroup.CORE),
    DEEP_CORE("deep_core", "Deeper Core Muscles", PresetMuscleGroup.CORE),
}

enum class MovementClassification(val label: String) {
    COMPOUND("COMPOUND"),
    ISOLATION("ISOLATION"),
}

enum class EquipmentCategory(val label: String) {
    BARBELL("BARBELL"),
    DUMBBELL("DUMBBELL"),
    CABLE("CABLE"),
    BODYWEIGHT("BODYWEIGHT"),
    KETTLEBELL("KETTLEBELL"),
    MACHINE("MACHINE"),
    BAND("BAND"),
}

enum class ExerciseDifficulty(val label: String) {
    BEGINNER("BEGINNER"),
    INTERMEDIATE("INTERMEDIATE"),
    ADVANCED("ADVANCED"),
}

/**
 * Kinematic motion archetypes driven by the consistent in-app illustrated anatomical figure.
 */
enum class ExerciseAnimationPose {
    BENCH_PRESS,
    INCLINE_PRESS,
    DIP,
    PULL_UP,
    LAT_PULLDOWN,
    BENT_OVER_ROW,
    BACK_EXTENSION,
    OVERHEAD_PRESS,
    LATERAL_RAISE,
    FACE_PULL,
    BICEP_CURL,
    TRICEP_EXTENSION,
    WRIST_CURL,
    SQUAT,
    ROMANIAN_DEADLIFT,
    SPLIT_SQUAT,
    HIP_THRUST,
    CALF_RAISE,
    HANGING_LEG_RAISE,
    CABLE_WOODCHOP,
    PALLOF_PRESS,
    KETTLEBELL_SWING,
    PLANK_HOLD,
}

enum class ExerciseMediaType {
    IN_APP_KINEMATIC_VECTOR,
    LICENSED_LOOPING_ANIMATION,
    VERIFIED_STATIC_ILLUSTRATION,
}

enum class MediaVerificationStatus {
    VERIFIED_MATCH,
    STATIC_FALLBACK,
    PENDING_EXTERNAL_LICENSE,
}

/**
 * Auditable exercise-to-media registry record.
 * Ready to mount external licensed media (e.g., RepDB Standard / ExerciseDB) without changing UI contracts.
 */
data class ExerciseMediaMapping(
    val exerciseId: String,
    val exerciseName: String,
    val mediaType: ExerciseMediaType,
    val mediaSource: String,
    val mediaUri: String?,
    val localAssetPath: String?,
    val licenseReference: String,
    val attribution: String,
    val verificationStatus: MediaVerificationStatus,
    val animationPose: ExerciseAnimationPose,
)

data class CustomMuscleGroup(
    val id: Long,
    val name: String,
    val parentGroup: PresetMuscleGroup?,
)

/**
 * Complete structured exercise entry (supports both immutable preset reference entries and user custom exercises).
 */
data class ExerciseDefinition(
    val id: String,
    val name: String,
    val primaryGroup: String, // PresetMuscleGroup.name or custom group name
    val primarySubgroups: List<PresetMuscleSubgroup>,
    val secondarySubgroups: List<PresetMuscleSubgroup>,
    val equipment: EquipmentCategory,
    val movementType: MovementClassification,
    val difficulty: ExerciseDifficulty,
    val loadType: ExerciseLoadType,
    val defaultSets: Int,
    val defaultReps: Int,
    val recommendedRepRange: String,
    val defaultRestSeconds: Int,
    val defaultWeightKg: Double?,
    val startingPosition: String,
    val executionSteps: List<String>,
    val commonMistakes: List<String>,
    val breathingGuidance: String,
    val alternativeIds: List<String>,
    val animationPose: ExerciseAnimationPose,
    val isCustom: Boolean = false,
    val customEntityId: Long? = null,
)

/**
 * Immutable Preset Anatomical Reference Catalogue & Media Repository.
 * User-created exercises and custom muscles are merged at runtime and NEVER mutate this catalogue.
 */
object ExerciseReferenceCatalog {

    val presetExercises: List<ExerciseDefinition> = listOf(
        // ==================== CHEST ====================
        ExerciseDefinition(
            id = "barbell_bench_press",
            name = "Barbell Bench Press",
            primaryGroup = PresetMuscleGroup.CHEST.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.MIDDLE_CHEST),
            secondarySubgroups = listOf(PresetMuscleSubgroup.ANTERIOR_DELTOID, PresetMuscleSubgroup.TRICEPS),
            equipment = EquipmentCategory.BARBELL,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.INTERMEDIATE,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 4,
            defaultReps = 6,
            recommendedRepRange = "4–8 reps",
            defaultRestSeconds = 120,
            defaultWeightKg = 80.0,
            startingPosition = "Lie flat on the bench with eyes directly beneath the bar, shoulder blades retracted and depressed, feet planted firmly on the floor.",
            executionSteps = listOf(
                "Unrack the bar cleanly over the upper chest with locked elbows and stacked wrists.",
                "Lower the barbell under 2-second control to the lower sternum with elbows tucked ~45°.",
                "Pause briefly on the chest without bouncing, then drive vertically and slightly back toward the rack.",
            ),
            commonMistakes = listOf(
                "Flaring elbows to 90° and shrugging shoulders toward the ears.",
                "Bouncing the bar off the ribcage or lifting glutes off the bench.",
            ),
            breathingGuidance = "Inhale deeply at the top and brace before descending; exhale past the mid-point sticking zone.",
            alternativeIds = listOf("incline_dumbbell_press", "chest_lean_dips"),
            animationPose = ExerciseAnimationPose.BENCH_PRESS,
        ),
        ExerciseDefinition(
            id = "incline_dumbbell_press",
            name = "Incline Dumbbell Press",
            primaryGroup = PresetMuscleGroup.CHEST.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.UPPER_CHEST),
            secondarySubgroups = listOf(PresetMuscleSubgroup.MIDDLE_CHEST, PresetMuscleSubgroup.ANTERIOR_DELTOID, PresetMuscleSubgroup.TRICEPS),
            equipment = EquipmentCategory.DUMBBELL,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 10,
            recommendedRepRange = "8–12 reps",
            defaultRestSeconds = 90,
            defaultWeightKg = 30.0,
            startingPosition = "Set bench to a 30° incline. Kick dumbbells up to shoulder height with palms angled 30° inward and upper back pinned to the pad.",
            executionSteps = listOf(
                "Press both dumbbells smoothly upward in a subtle converging arc above the upper chest.",
                "Lower slowly until you feel a deep clavicular chest stretch with forearms vertical.",
                "Drive back to near-lockout without clanking the dumbbells together.",
            ),
            commonMistakes = listOf(
                "Setting the bench steeper than 45°, shifting emphasis predominantly onto anterior deltoids.",
                "Cutting range of motion short before reaching full stretch.",
            ),
            breathingGuidance = "Inhale on the controlled descent; exhale powerfully as you press upward.",
            alternativeIds = listOf("barbell_bench_press", "chest_lean_dips"),
            animationPose = ExerciseAnimationPose.INCLINE_PRESS,
        ),
        ExerciseDefinition(
            id = "chest_lean_dips",
            name = "Chest-Lean Parallel Dips",
            primaryGroup = PresetMuscleGroup.CHEST.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.LOWER_CHEST),
            secondarySubgroups = listOf(PresetMuscleSubgroup.MIDDLE_CHEST, PresetMuscleSubgroup.TRICEPS, PresetMuscleSubgroup.ANTERIOR_DELTOID),
            equipment = EquipmentCategory.BODYWEIGHT,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.INTERMEDIATE,
            loadType = ExerciseLoadType.BODYWEIGHT,
            defaultSets = 3,
            defaultReps = 10,
            recommendedRepRange = "8–15 reps",
            defaultRestSeconds = 90,
            defaultWeightKg = null,
            startingPosition = "Support yourself on parallel bars with locked arms, shoulders depressed away from ears, and torso angled 20–25° forward.",
            executionSteps = listOf(
                "Cross ankles behind you and lower with elbows tracking slightly outward.",
                "Descend smoothly until shoulders dip just below elbow level without front-shoulder pinch.",
                "Press powerfully through palms while keeping the slight forward torso lean.",
            ),
            commonMistakes = listOf(
                "Allowing shoulders to roll forward at the bottom of the rep.",
                "Staying completely vertical when aiming to bias the lower pectorals.",
            ),
            breathingGuidance = "Inhale steadily on the way down; exhale as you press back to top support.",
            alternativeIds = listOf("barbell_bench_press", "incline_dumbbell_press"),
            animationPose = ExerciseAnimationPose.DIP,
        ),

        // ==================== BACK ====================
        ExerciseDefinition(
            id = "strict_pull_up",
            name = "Strict Pull-Up",
            primaryGroup = PresetMuscleGroup.BACK.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.LATISSIMUS_DORSI),
            secondarySubgroups = listOf(PresetMuscleSubgroup.RHOMBOIDS, PresetMuscleSubgroup.BICEPS, PresetMuscleSubgroup.FOREARMS),
            equipment = EquipmentCategory.BODYWEIGHT,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.INTERMEDIATE,
            loadType = ExerciseLoadType.BODYWEIGHT,
            defaultSets = 4,
            defaultReps = 8,
            recommendedRepRange = "6–12 reps",
            defaultRestSeconds = 120,
            defaultWeightKg = null,
            startingPosition = "Hang cleanly from a pull-up bar with a pronated grip slightly wider than shoulders, ribs tucked down and glutes lightly squeezed.",
            executionSteps = listOf(
                "Initiate by depressing shoulder blades and driving elbows down toward your hips.",
                "Pull chest toward the bar until the chin clears smoothly with zero kipping.",
                "Lower under full 2-second control back into an active dead hang.",
            ),
            commonMistakes = listOf(
                "Swinging legs for momentum or craning the neck upward to fake range of motion.",
                "Stopping halfway down instead of opening the lats fully.",
            ),
            breathingGuidance = "Inhale at the hang; exhale steadily as you pull your chest toward the bar.",
            alternativeIds = listOf("wide_lat_pulldown", "barbell_bent_over_row"),
            animationPose = ExerciseAnimationPose.PULL_UP,
        ),
        ExerciseDefinition(
            id = "wide_lat_pulldown",
            name = "Wide-Grip Lat Pulldown",
            primaryGroup = PresetMuscleGroup.BACK.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.LATISSIMUS_DORSI),
            secondarySubgroups = listOf(PresetMuscleSubgroup.RHOMBOIDS, PresetMuscleSubgroup.TRAPEZIUS, PresetMuscleSubgroup.BICEPS),
            equipment = EquipmentCategory.CABLE,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 4,
            defaultReps = 10,
            recommendedRepRange = "8–12 reps",
            defaultRestSeconds = 90,
            defaultWeightKg = 60.0,
            startingPosition = "Lock thighs securely under the knee pad, grip bar 1.25× shoulder width, and lean torso back slightly (~10–15°).",
            executionSteps = listOf(
                "Depress scapulae first, then pull elbows straight downward toward the floor.",
                "Bring the bar smoothly to the upper sternum while lifting the chest slightly.",
                "Control the upward return until arms and lats reach a full overhead stretch.",
            ),
            commonMistakes = listOf(
                "Leaning far backward to turn the pulldown into a horizontal momentum row.",
                "Pulling the bar behind the neck, stressing the anterior shoulder capsule.",
            ),
            breathingGuidance = "Exhale during the downward pull; inhale as the bar returns overhead.",
            alternativeIds = listOf("strict_pull_up", "barbell_bent_over_row"),
            animationPose = ExerciseAnimationPose.LAT_PULLDOWN,
        ),
        ExerciseDefinition(
            id = "barbell_bent_over_row",
            name = "Barbell Bent-Over Row",
            primaryGroup = PresetMuscleGroup.BACK.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.RHOMBOIDS, PresetMuscleSubgroup.TRAPEZIUS),
            secondarySubgroups = listOf(PresetMuscleSubgroup.LATISSIMUS_DORSI, PresetMuscleSubgroup.LOWER_BACK, PresetMuscleSubgroup.POSTERIOR_DELTOID, PresetMuscleSubgroup.BICEPS),
            equipment = EquipmentCategory.BARBELL,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.INTERMEDIATE,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 4,
            defaultReps = 8,
            recommendedRepRange = "6–10 reps",
            defaultRestSeconds = 120,
            defaultWeightKg = 75.0,
            startingPosition = "Hinge at the hips until torso sits ~30–40° above parallel, knees soft, spine strictly neutral, arms hanging straight beneath shoulders.",
            executionSteps = listOf(
                "Brace your core and row the barbell powerfully toward the lower ribs / navel.",
                "Squeeze shoulder blades together for a beat at peak contraction.",
                "Lower the bar smoothly without letting torso angle rise or lumbar spine round.",
            ),
            commonMistakes = listOf(
                "Jerking the torso upright on every repetition.",
                "Rounding the lower back under fatigue.",
            ),
            breathingGuidance = "Brace with an inhale before rowing; exhale cleanly at the top or reset breath between reps.",
            alternativeIds = listOf("chest_supported_db_row", "wide_lat_pulldown"),
            animationPose = ExerciseAnimationPose.BENT_OVER_ROW,
        ),
        ExerciseDefinition(
            id = "chest_supported_db_row",
            name = "Chest-Supported DB Row",
            primaryGroup = PresetMuscleGroup.BACK.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.RHOMBOIDS, PresetMuscleSubgroup.TRAPEZIUS),
            secondarySubgroups = listOf(PresetMuscleSubgroup.LATISSIMUS_DORSI, PresetMuscleSubgroup.POSTERIOR_DELTOID, PresetMuscleSubgroup.BICEPS),
            equipment = EquipmentCategory.DUMBBELL,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 12,
            recommendedRepRange = "10–15 reps",
            defaultRestSeconds = 75,
            defaultWeightKg = 26.0,
            startingPosition = "Lie chest-down on a 30° incline bench with sternum anchored, feet braced, and dumbbells hanging freely at full arm extension.",
            executionSteps = listOf(
                "Pull elbows back toward the hips while keeping chest firmly planted on the pad.",
                "Hold a crisp 1-second squeeze across the mid-back and rhomboids.",
                "Lower slowly to let shoulder blades protract cleanly at the bottom.",
            ),
            commonMistakes = listOf(
                "Lifting chest off the bench to heave heavy dumbbells.",
                "Shrugging traps upward instead of drawing elbows back.",
            ),
            breathingGuidance = "Exhale as you row dumbbells upward; inhale during the slow lowering stretch.",
            alternativeIds = listOf("barbell_bent_over_row", "wide_lat_pulldown"),
            animationPose = ExerciseAnimationPose.BENT_OVER_ROW,
        ),
        ExerciseDefinition(
            id = "back_hyperextension",
            name = "45° Back Extension",
            primaryGroup = PresetMuscleGroup.BACK.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.LOWER_BACK),
            secondarySubgroups = listOf(PresetMuscleSubgroup.GLUTES, PresetMuscleSubgroup.HAMSTRINGS),
            equipment = EquipmentCategory.BODYWEIGHT,
            movementType = MovementClassification.ISOLATION,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.BODYWEIGHT,
            defaultSets = 3,
            defaultReps = 12,
            recommendedRepRange = "10–15 reps",
            defaultRestSeconds = 60,
            defaultWeightKg = null,
            startingPosition = "Adjust the pad just below your hip crease so hips hinge freely; cross arms across chest with neutral spine.",
            executionSteps = listOf(
                "Hinge smoothly forward at the hips under control until torso nears vertical.",
                "Drive hips into the pad by contracting glutes and spinal erectors to rise back to a straight line.",
                "Pause 1 second in neutral alignment without hyperextending past straight.",
            ),
            commonMistakes = listOf(
                "Over-arching the lumbar spine backward at the top of the movement.",
                "Dropping too quickly without controlling the eccentric hinge.",
            ),
            breathingGuidance = "Inhale as you hinge downward; exhale as you extend smoothly to neutral.",
            alternativeIds = listOf("romanian_deadlift", "kettlebell_swing"),
            animationPose = ExerciseAnimationPose.BACK_EXTENSION,
        ),

        // ==================== SHOULDERS ====================
        ExerciseDefinition(
            id = "standing_overhead_press",
            name = "Standing Overhead Press",
            primaryGroup = PresetMuscleGroup.SHOULDERS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.ANTERIOR_DELTOID),
            secondarySubgroups = listOf(PresetMuscleSubgroup.LATERAL_DELTOID, PresetMuscleSubgroup.TRICEPS, PresetMuscleSubgroup.DEEP_CORE),
            equipment = EquipmentCategory.BARBELL,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.INTERMEDIATE,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 4,
            defaultReps = 6,
            recommendedRepRange = "5–8 reps",
            defaultRestSeconds = 120,
            defaultWeightKg = 50.0,
            startingPosition = "Rest barbell across front delts with grip just outside shoulders, elbows slightly ahead of the bar, glutes and abs braced solid.",
            executionSteps = listOf(
                "Tuck chin slightly back to clear a straight vertical path.",
                "Press the bar directly overhead and push head gently through once the bar passes the brow.",
                "Lock out stacked over midfoot, then lower smoothly back to the front rack.",
            ),
            commonMistakes = listOf(
                "Excessive lower-back lean turning the press into a standing incline press.",
                "Pressing the bar forward in an arc away from your center of gravity.",
            ),
            breathingGuidance = "Take a braced breath before pressing; exhale at lockout or reset breath at the collarbone.",
            alternativeIds = listOf("dumbbell_lateral_raise", "incline_dumbbell_press"),
            animationPose = ExerciseAnimationPose.OVERHEAD_PRESS,
        ),
        ExerciseDefinition(
            id = "dumbbell_lateral_raise",
            name = "Dumbbell Lateral Raise",
            primaryGroup = PresetMuscleGroup.SHOULDERS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.LATERAL_DELTOID),
            secondarySubgroups = listOf(PresetMuscleSubgroup.TRAPEZIUS, PresetMuscleSubgroup.ANTERIOR_DELTOID),
            equipment = EquipmentCategory.DUMBBELL,
            movementType = MovementClassification.ISOLATION,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 15,
            recommendedRepRange = "12–20 reps",
            defaultRestSeconds = 60,
            defaultWeightKg = 10.0,
            startingPosition = "Stand tall with a slight forward torso lean (~10°), dumbbells at sides, soft elbow bend (~15°), shoulders relaxed down.",
            executionSteps = listOf(
                "Sweep dumbbells outward in the scapular plane (20–30° forward of directly sideways).",
                "Raise until arms reach shoulder height with wrists neutral—avoid hiking traps.",
                "Lower slowly over 2–3 seconds keeping continuous tension on the medial deltoid.",
            ),
            commonMistakes = listOf(
                "Using heavy dumbbells and swinging hips to heave them upward.",
                "Internally rotating thumbs sharply down, causing shoulder impingement.",
            ),
            breathingGuidance = "Exhale cleanly during the raise; inhale smoothly during the slow eccentric.",
            alternativeIds = listOf("standing_overhead_press", "rope_face_pull"),
            animationPose = ExerciseAnimationPose.LATERAL_RAISE,
        ),
        ExerciseDefinition(
            id = "rope_face_pull",
            name = "Rope Face Pull",
            primaryGroup = PresetMuscleGroup.SHOULDERS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.POSTERIOR_DELTOID),
            secondarySubgroups = listOf(PresetMuscleSubgroup.RHOMBOIDS, PresetMuscleSubgroup.TRAPEZIUS),
            equipment = EquipmentCategory.CABLE,
            movementType = MovementClassification.ISOLATION,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 15,
            recommendedRepRange = "12–20 reps",
            defaultRestSeconds = 60,
            defaultWeightKg = 20.0,
            startingPosition = "Set cable pulley at upper-chest to forehead height with rope attachment; step back into a balanced split stance.",
            executionSteps = listOf(
                "Pull the center of the rope directly toward your forehead while spreading the handles apart.",
                "Externally rotate forearms so thumbs point backward at peak contraction.",
                "Hold 1 second before returning smoothly to full arm extension.",
            ),
            commonMistakes = listOf(
                "Pulling toward the chin with elbows dropped lower than wrists.",
                "Using excessive load that forces you to lean backward for leverage.",
            ),
            breathingGuidance = "Exhale as you pull and externally rotate; inhale as arms extend forward.",
            alternativeIds = listOf("dumbbell_lateral_raise", "chest_supported_db_row"),
            animationPose = ExerciseAnimationPose.FACE_PULL,
        ),

        // ==================== ARMS ====================
        ExerciseDefinition(
            id = "dumbbell_bicep_curl",
            name = "Standing Dumbbell Curl",
            primaryGroup = PresetMuscleGroup.ARMS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.BICEPS),
            secondarySubgroups = listOf(PresetMuscleSubgroup.FOREARMS),
            equipment = EquipmentCategory.DUMBBELL,
            movementType = MovementClassification.ISOLATION,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 10,
            recommendedRepRange = "8–12 reps",
            defaultRestSeconds = 60,
            defaultWeightKg = 16.0,
            startingPosition = "Stand tall with dumbbells at sides, elbows tucked comfortably near ribs, torso braced still.",
            executionSteps = listOf(
                "Curl dumbbells upward while supinating palms fully toward the ceiling.",
                "Squeeze biceps hard at the top without swinging elbows forward excessively.",
                "Lower slowly over 2–3 seconds to full elbow extension.",
            ),
            commonMistakes = listOf(
                "Leaning backward and using lower-back momentum to start the curl.",
                "Dropping the weight rapidly on the eccentric phase.",
            ),
            breathingGuidance = "Exhale during elbow flexion; inhale steadily while lowering.",
            alternativeIds = listOf("overhead_tricep_extension", "forearm_wrist_curl"),
            animationPose = ExerciseAnimationPose.BICEP_CURL,
        ),
        ExerciseDefinition(
            id = "overhead_tricep_extension",
            name = "Overhead Cable Triceps Extension",
            primaryGroup = PresetMuscleGroup.ARMS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.TRICEPS),
            secondarySubgroups = listOf(PresetMuscleSubgroup.DEEP_CORE),
            equipment = EquipmentCategory.CABLE,
            movementType = MovementClassification.ISOLATION,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 12,
            recommendedRepRange = "10–15 reps",
            defaultRestSeconds = 60,
            defaultWeightKg = 25.0,
            startingPosition = "Face away from a low-to-mid cable stack in a staggered athletic stance, rope held overhead with elbows bent behind head.",
            executionSteps = listOf(
                "Keep upper arms locked in place pointing up and slightly forward.",
                "Extend elbows smoothly forward and upward to full triceps lockout.",
                "Return under control until forearms compress deeply behind the head.",
            ),
            commonMistakes = listOf(
                "Flaring elbows wide apart and turning the lift into a chest press.",
                "Arching the lower back instead of bracing the ribcage down.",
            ),
            breathingGuidance = "Exhale on full elbow extension; inhale into the deep overhead stretch.",
            alternativeIds = listOf("chest_lean_dips", "dumbbell_bicep_curl"),
            animationPose = ExerciseAnimationPose.TRICEP_EXTENSION,
        ),
        ExerciseDefinition(
            id = "forearm_wrist_curl",
            name = "Seated Dumbbell Wrist Curl",
            primaryGroup = PresetMuscleGroup.ARMS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.FOREARMS),
            secondarySubgroups = listOf(PresetMuscleSubgroup.BICEPS),
            equipment = EquipmentCategory.DUMBBELL,
            movementType = MovementClassification.ISOLATION,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 15,
            recommendedRepRange = "12–20 reps",
            defaultRestSeconds = 45,
            defaultWeightKg = 12.0,
            startingPosition = "Sit on a bench with forearms resting flat on thighs, palms facing up, wrists extending cleanly past the knees.",
            executionSteps = listOf(
                "Lower the dumbbells smoothly into full wrist extension, letting fingers open slightly if controlled.",
                "Curl fingers and wrists upward powerfully into full flexion.",
                "Pause 1 second at top contraction before lowering deliberately.",
            ),
            commonMistakes = listOf(
                "Lifting forearms off the thighs to use biceps momentum.",
                "Rushing through tiny partial bounces.",
            ),
            breathingGuidance = "Exhale on wrist flexion; inhale on controlled lowering.",
            alternativeIds = listOf("dumbbell_bicep_curl", "strict_pull_up"),
            animationPose = ExerciseAnimationPose.WRIST_CURL,
        ),

        // ==================== LEGS ====================
        ExerciseDefinition(
            id = "high_bar_back_squat",
            name = "High-Bar Back Squat",
            primaryGroup = PresetMuscleGroup.LEGS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.QUADRICEPS, PresetMuscleSubgroup.GLUTES),
            secondarySubgroups = listOf(PresetMuscleSubgroup.HAMSTRINGS, PresetMuscleSubgroup.LOWER_BACK, PresetMuscleSubgroup.DEEP_CORE),
            equipment = EquipmentCategory.BARBELL,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.INTERMEDIATE,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 4,
            defaultReps = 5,
            recommendedRepRange = "4–8 reps",
            defaultRestSeconds = 150,
            defaultWeightKg = 100.0,
            startingPosition = "Rest barbell squarely across upper traps, feet shoulder-width with toes angled 10–20° outward, balanced across whole foot.",
            executionSteps = listOf(
                "Take a 360° braced breath, unlock hips and knees simultaneously, and descend smoothly.",
                "Track knees over toes until hip crease passes parallel while keeping chest tall.",
                "Drive evenly through mid-foot and heel to stand back to full hip and knee extension.",
            ),
            commonMistakes = listOf(
                "Allowing knees to cave inward (valgus) out of the bottom.",
                "Heels lifting off the floor or excessive forward collapse of the chest.",
            ),
            breathingGuidance = "Big diaphragmatic inhale & brace at top; hold brace through bottom and exhale near lockout.",
            alternativeIds = listOf("bulgarian_split_squat", "romanian_deadlift"),
            animationPose = ExerciseAnimationPose.SQUAT,
        ),
        ExerciseDefinition(
            id = "romanian_deadlift",
            name = "Barbell Romanian Deadlift",
            primaryGroup = PresetMuscleGroup.LEGS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.HAMSTRINGS, PresetMuscleSubgroup.GLUTES),
            secondarySubgroups = listOf(PresetMuscleSubgroup.LOWER_BACK, PresetMuscleSubgroup.FOREARMS, PresetMuscleSubgroup.DEEP_CORE),
            equipment = EquipmentCategory.BARBELL,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.INTERMEDIATE,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 4,
            defaultReps = 8,
            recommendedRepRange = "6–10 reps",
            defaultRestSeconds = 120,
            defaultWeightKg = 90.0,
            startingPosition = "Stand tall holding barbell at hip height with lats packed tight, feet hip-width, knees unlocked at a fixed ~15° bend.",
            executionSteps = listOf(
                "Push hips horizontally backward while keeping the barbell shaving your thighs and shins.",
                "Stop as soon as hips finish traveling back and hamstring stretch peaks (typically mid-shin).",
                "Drive hips forward strongly to stand tall without leaning backward at the top.",
            ),
            commonMistakes = listOf(
                "Drifting the bar away from the legs, multiplying lower-back shear.",
                "Bending knees progressively to turn the hinge into a squat.",
            ),
            breathingGuidance = "Inhale and brace at the top before hinging; exhale powerfully while locking out hips.",
            alternativeIds = listOf("barbell_hip_thrust", "back_hyperextension"),
            animationPose = ExerciseAnimationPose.ROMANIAN_DEADLIFT,
        ),
        ExerciseDefinition(
            id = "bulgarian_split_squat",
            name = "Bulgarian Split Squat",
            primaryGroup = PresetMuscleGroup.LEGS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.QUADRICEPS, PresetMuscleSubgroup.GLUTES),
            secondarySubgroups = listOf(PresetMuscleSubgroup.HAMSTRINGS, PresetMuscleSubgroup.DEEP_CORE),
            equipment = EquipmentCategory.DUMBBELL,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.INTERMEDIATE,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 10,
            recommendedRepRange = "8–12 reps/leg",
            defaultRestSeconds = 90,
            defaultWeightKg = 24.0,
            startingPosition = "Elevate rear instep on a bench ~2–3 feet behind you, hold dumbbells at sides, load ~85% of bodyweight into the front foot.",
            executionSteps = listOf(
                "Lower your back knee smoothly downward and slightly back while maintaining a subtle torso lean.",
                "Descend until front thigh reaches parallel or deeper with front heel grounded.",
                "Drive powerfully through the front mid-foot to rise smoothly without snapping the knee.",
            ),
            commonMistakes = listOf(
                "Pushing off the rear foot instead of loading the front leg.",
                "Standing too narrow side-to-side, causing balance wobbles.",
            ),
            breathingGuidance = "Inhale on the controlled descent; exhale as you drive upward.",
            alternativeIds = listOf("high_bar_back_squat", "barbell_hip_thrust"),
            animationPose = ExerciseAnimationPose.SPLIT_SQUAT,
        ),
        ExerciseDefinition(
            id = "barbell_hip_thrust",
            name = "Barbell Hip Thrust",
            primaryGroup = PresetMuscleGroup.LEGS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.GLUTES),
            secondarySubgroups = listOf(PresetMuscleSubgroup.HAMSTRINGS, PresetMuscleSubgroup.QUADRICEPS, PresetMuscleSubgroup.DEEP_CORE),
            equipment = EquipmentCategory.BARBELL,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 4,
            defaultReps = 10,
            recommendedRepRange = "8–12 reps",
            defaultRestSeconds = 90,
            defaultWeightKg = 100.0,
            startingPosition = "Rest mid-scapulae across a sturdy bench with a padded barbell over the hip crease; position feet so shins are vertical at top.",
            executionSteps = listOf(
                "Tuck chin slightly forward and keep ribs stacked down toward pelvis.",
                "Drive through heels to extend hips fully until torso is parallel to the floor.",
                "Squeeze glutes hard for 1 second at top, then lower hips under full control.",
            ),
            commonMistakes = listOf(
                "Over-arching the lumbar spine and flaring ribs instead of posteriorly tilting pelvis.",
                "Feet positioned too close or too far, shifting tension away from glutes.",
            ),
            breathingGuidance = "Inhale at the bottom; exhale strongly as you drive hips to full extension.",
            alternativeIds = listOf("romanian_deadlift", "bulgarian_split_squat"),
            animationPose = ExerciseAnimationPose.HIP_THRUST,
        ),
        ExerciseDefinition(
            id = "standing_calf_raise",
            name = "Standing Calf Raise",
            primaryGroup = PresetMuscleGroup.LEGS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.CALVES),
            secondarySubgroups = emptyList(),
            equipment = EquipmentCategory.MACHINE,
            movementType = MovementClassification.ISOLATION,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 4,
            defaultReps = 15,
            recommendedRepRange = "12–20 reps",
            defaultRestSeconds = 60,
            defaultWeightKg = 65.0,
            startingPosition = "Place balls of feet on the raised platform edge, knees straight (not hyperextended), shoulders braced under pads.",
            executionSteps = listOf(
                "Lower heels all the way into a deep 2-second bottom stretch to eliminate Achilles bounce.",
                "Press straight up through the big-toe ball to maximum plantar flexion.",
                "Hold peak contraction for 1 full second before lowering slowly.",
            ),
            commonMistakes = listOf(
                "Bouncing rapidly off the Achilles tendon without pausing at the bottom.",
                "Rolling ankles outward onto the pinky-toe edge.",
            ),
            breathingGuidance = "Exhale as you press onto your toes; inhale smoothly into the bottom stretch.",
            alternativeIds = listOf("high_bar_back_squat"),
            animationPose = ExerciseAnimationPose.CALF_RAISE,
        ),

        // ==================== CORE ====================
        ExerciseDefinition(
            id = "hanging_leg_raise",
            name = "Hanging Straight-Leg Raise",
            primaryGroup = PresetMuscleGroup.CORE.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.RECTUS_ABDOMINIS),
            secondarySubgroups = listOf(PresetMuscleSubgroup.DEEP_CORE, PresetMuscleSubgroup.FOREARMS),
            equipment = EquipmentCategory.BODYWEIGHT,
            movementType = MovementClassification.ISOLATION,
            difficulty = ExerciseDifficulty.INTERMEDIATE,
            loadType = ExerciseLoadType.BODYWEIGHT,
            defaultSets = 3,
            defaultReps = 12,
            recommendedRepRange = "8–15 reps",
            defaultRestSeconds = 75,
            defaultWeightKg = null,
            startingPosition = "Hang cleanly from an overhead bar with shoulders gently engaged to prevent body sway.",
            executionSteps = listOf(
                "Raise straight legs cleanly above parallel while curling the pelvis upward (posterior tilt).",
                "Pause briefly at peak abdominal contraction without swinging backward.",
                "Lower slowly to a dead stop before starting the next repetition.",
            ),
            commonMistakes = listOf(
                "Swinging legs using hip momentum without curling the pelvis.",
                "Letting shoulders slump completely and swaying uncontrollably.",
            ),
            breathingGuidance = "Exhale sharply as you curl hips and legs upward; inhale on the controlled descent.",
            alternativeIds = listOf("pallof_press", "forearm_plank"),
            animationPose = ExerciseAnimationPose.HANGING_LEG_RAISE,
        ),
        ExerciseDefinition(
            id = "cable_woodchop",
            name = "High-to-Low Cable Woodchop",
            primaryGroup = PresetMuscleGroup.CORE.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.OBLIQUES),
            secondarySubgroups = listOf(PresetMuscleSubgroup.DEEP_CORE, PresetMuscleSubgroup.RECTUS_ABDOMINIS),
            equipment = EquipmentCategory.CABLE,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 12,
            recommendedRepRange = "10–15 reps/side",
            defaultRestSeconds = 60,
            defaultWeightKg = 18.0,
            startingPosition = "Stand sideways to a high cable stack with feet wider than shoulders, hands interlocked on the D-handle with straight arms.",
            executionSteps = listOf(
                "Rotate torso diagonally downward across your front hip while pivoting the rear foot smoothly.",
                "Keep arms relatively straight so rotational power drives from obliques and hips—not arm pulling.",
                "Control the diagonal return without letting the cable yank your shoulders back.",
            ),
            commonMistakes = listOf(
                "Bending elbows and pulling strictly with arms instead of rotating the ribcage.",
                "Rounding the lower back during the downward chop.",
            ),
            breathingGuidance = "Exhale firmly during the diagonal chop; inhale smoothly on the controlled return.",
            alternativeIds = listOf("pallof_press", "hanging_leg_raise"),
            animationPose = ExerciseAnimationPose.CABLE_WOODCHOP,
        ),
        ExerciseDefinition(
            id = "pallof_press",
            name = "Anti-Rotation Pallof Press",
            primaryGroup = PresetMuscleGroup.CORE.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.DEEP_CORE, PresetMuscleSubgroup.OBLIQUES),
            secondarySubgroups = listOf(PresetMuscleSubgroup.RECTUS_ABDOMINIS),
            equipment = EquipmentCategory.CABLE,
            movementType = MovementClassification.ISOLATION,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 12,
            recommendedRepRange = "10–15 reps/side",
            defaultRestSeconds = 60,
            defaultWeightKg = 15.0,
            startingPosition = "Stand perpendicular to a chest-height cable stack in an athletic quarter-squat stance, handle held tight against sternum.",
            executionSteps = listOf(
                "Brace deep core and press the handle straight forward from the center of your chest.",
                "Hold full arm extension for 2 full seconds while resisting all rotational pull.",
                "Draw hands smoothly back to sternum without letting hips or shoulders twist.",
            ),
            commonMistakes = listOf(
                "Allowing hands to drift inward toward the cable stack.",
                "Standing too close with slack cable tension.",
            ),
            breathingGuidance = "Exhale slowly through pursed lips during the 2-second press hold; inhale on return.",
            alternativeIds = listOf("cable_woodchop", "forearm_plank"),
            animationPose = ExerciseAnimationPose.PALLOF_PRESS,
        ),
        ExerciseDefinition(
            id = "kettlebell_swing",
            name = "Hardstyle Kettlebell Swing",
            primaryGroup = PresetMuscleGroup.LEGS.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.GLUTES, PresetMuscleSubgroup.HAMSTRINGS),
            secondarySubgroups = listOf(PresetMuscleSubgroup.LOWER_BACK, PresetMuscleSubgroup.DEEP_CORE, PresetMuscleSubgroup.FOREARMS),
            equipment = EquipmentCategory.KETTLEBELL,
            movementType = MovementClassification.COMPOUND,
            difficulty = ExerciseDifficulty.INTERMEDIATE,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 4,
            defaultReps = 15,
            recommendedRepRange = "12–20 reps",
            defaultRestSeconds = 75,
            defaultWeightKg = 24.0,
            startingPosition = "Stand behind the kettlebell with feet slightly wider than shoulders, hinge cleanly to grip the handle with lats packed.",
            executionSteps = listOf(
                "Hike the bell high between your upper thighs like a football snap.",
                "Snap hips explosively forward to float the bell to chest height—arms remain relaxed ropes.",
                "Wait until forearms contact ribs before hinging sharply into the next rep.",
            ),
            commonMistakes = listOf(
                "Squatting down instead of hinging hips horizontally backward.",
                "Lifting the kettlebell using front deltoids instead of hip drive.",
            ),
            breathingGuidance = "Sharp inhale on the back-hike; crisp forceful exhale at top hip snap.",
            alternativeIds = listOf("romanian_deadlift", "barbell_hip_thrust"),
            animationPose = ExerciseAnimationPose.KETTLEBELL_SWING,
        ),
        ExerciseDefinition(
            id = "forearm_plank",
            name = "RKC Hardstyle Forearm Plank",
            primaryGroup = PresetMuscleGroup.CORE.name,
            primarySubgroups = listOf(PresetMuscleSubgroup.DEEP_CORE, PresetMuscleSubgroup.RECTUS_ABDOMINIS),
            secondarySubgroups = listOf(PresetMuscleSubgroup.OBLIQUES, PresetMuscleSubgroup.GLUTES),
            equipment = EquipmentCategory.BODYWEIGHT,
            movementType = MovementClassification.ISOLATION,
            difficulty = ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.BODYWEIGHT,
            defaultSets = 3,
            defaultReps = 45,
            recommendedRepRange = "30–60 sec hold",
            defaultRestSeconds = 60,
            defaultWeightKg = null,
            startingPosition = "Place forearms parallel on the mat with elbows directly under shoulders, legs extended straight behind on toes.",
            executionSteps = listOf(
                "Posteriorly tilt your pelvis (tuck tailbone) and squeeze glutes and quads tightly.",
                "Isometrically pull elbows toward toes and toes toward elbows without moving.",
                "Maintain a straight line from ears to ankles without hip sag.",
            ),
            commonMistakes = listOf(
                "Letting hips sag downward into lower-back compression.",
                "Piking hips high into the air to escape abdominal tension.",
            ),
            breathingGuidance = "Maintain controlled shallow nasal inhales and crisp braced exhales throughout the hold.",
            alternativeIds = listOf("pallof_press", "hanging_leg_raise"),
            animationPose = ExerciseAnimationPose.PLANK_HOLD,
        ),
    ) + extendedPresetExercises

    val mediaMappings: List<ExerciseMediaMapping> = presetExercises.map { ex ->
        ExerciseMediaMapping(
            exerciseId = ex.id,
            exerciseName = ex.name,
            mediaType = ExerciseMediaType.IN_APP_KINEMATIC_VECTOR,
            mediaSource = "TRAINING In-App Kinematic Figure Engine (100% Original Vector)",
            mediaUri = null,
            localAssetPath = "compose://AnatomicalExerciseAnimationCanvas/${ex.animationPose.name}",
            licenseReference = "Original Owned Application Code (Commercial Use Permitted, $0)",
            attribution = "Original TRAINING Anatomical Vector Animation Engine. External licensed packs (e.g., RepDB Standard or ExerciseDB) plug directly into ExerciseMediaRepository.",
            verificationStatus = MediaVerificationStatus.VERIFIED_MATCH,
            animationPose = ex.animationPose,
        )
    }

    fun findPresetById(id: String): ExerciseDefinition? =
        presetExercises.firstOrNull { it.id == id }

    fun findPresetByName(name: String): ExerciseDefinition? =
        presetExercises.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    fun mediaForExercise(exercise: ExerciseDefinition): ExerciseMediaMapping =
        mediaMappings.firstOrNull { it.exerciseId == exercise.id }
            ?: ExerciseMediaMapping(
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                mediaType = ExerciseMediaType.IN_APP_KINEMATIC_VECTOR,
                mediaSource = "TRAINING Custom Exercise Vector Engine",
                mediaUri = null,
                localAssetPath = "compose://AnatomicalExerciseAnimationCanvas/${exercise.animationPose.name}",
                licenseReference = "Original Owned Application Code",
                attribution = "User-authored custom exercise mapped to consistent anatomical vector figure.",
                verificationStatus = MediaVerificationStatus.VERIFIED_MATCH,
                animationPose = exercise.animationPose,
            )

    fun mediaStatusForExercise(exercise: ExerciseDefinition): ExerciseMediaStatus {
        val mapping = mediaForExercise(exercise)
        return when {
            mapping.verificationStatus == MediaVerificationStatus.VERIFIED_MATCH &&
                mapping.mediaType != ExerciseMediaType.VERIFIED_STATIC_ILLUSTRATION -> ExerciseMediaStatus.ANIMATION_AVAILABLE
            mapping.verificationStatus == MediaVerificationStatus.STATIC_FALLBACK -> ExerciseMediaStatus.STATIC_FALLBACK
            else -> ExerciseMediaStatus.MISSING_MEDIA
        }
    }

    fun subgroupsFor(group: PresetMuscleGroup): List<PresetMuscleSubgroup> =
        PresetMuscleSubgroup.entries.filter { it.parent == group }

    fun defaultPoseForMuscle(muscleGroup: String): ExerciseAnimationPose =
        when (muscleGroup.uppercase()) {
            PresetMuscleGroup.CHEST.name -> ExerciseAnimationPose.BENCH_PRESS
            PresetMuscleGroup.BACK.name -> ExerciseAnimationPose.BENT_OVER_ROW
            PresetMuscleGroup.SHOULDERS.name -> ExerciseAnimationPose.OVERHEAD_PRESS
            PresetMuscleGroup.ARMS.name -> ExerciseAnimationPose.BICEP_CURL
            PresetMuscleGroup.LEGS.name -> ExerciseAnimationPose.SQUAT
            PresetMuscleGroup.CORE.name -> ExerciseAnimationPose.PALLOF_PRESS
            else -> ExerciseAnimationPose.SQUAT
        }
}
