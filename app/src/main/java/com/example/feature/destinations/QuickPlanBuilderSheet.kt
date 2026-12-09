package com.example.feature.destinations

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.KineticSlidingSegmentedBar
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.TrainingTactileIconButton
import com.example.core.designsystem.pressableScale
import com.example.data.repository.TrainingRepository
import com.example.domain.model.CustomMuscleGroup
import com.example.domain.model.DayMuscleAssignmentSpec
import com.example.domain.model.EquipmentPreference
import com.example.domain.model.ExperienceLevelPreference
import com.example.domain.model.PresetMuscleGroup
import com.example.domain.model.TrainingFrequencyPreference
import com.example.domain.model.TrainingGoalPreference
import com.example.domain.usecase.GeneratedRoutineDay
import com.example.domain.usecase.GeneratedWeeklyRoutine
import com.example.domain.usecase.RoutineGenerator
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

private enum class QuickPlanBuilderMode(val label: String) {
    SMART("AUTO-BUILD"),
    CUSTOM("CUSTOM"),
    TEMPLATES("TEMPLATES"),
}

private val BUILDER_DAY_NAMES = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

/**
 * Full-screen, effortless Quick Plan Builder designed to let any lifter create
 * a complete, ready-to-train weekly workout plan in under 10 seconds:
 *
 * - AUTO-BUILD (Default): Pick Days/Week (2–6) + Goal + Equipment -> instant 7-day preview
 *   with exercises already filled and inline day tweaking -> 1-tap Create & Activate.
 * - CUSTOM: 1-tap starter skeletons (3-Day / 4-Day / 5-Day / Clear), 6 clean major muscle chips
 *   (specific subdivisions tucked away cleanly), and Auto-fill Starter Exercises ON by default.
 * - TEMPLATES: Proven ready-made plans + Blank 7-day option.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickPlanBuilderSheet(
    customMuscleGroups: List<CustomMuscleGroup>,
    initialGoal: TrainingGoalPreference? = null,
    initialExperience: ExperienceLevelPreference? = null,
    initialEquipment: EquipmentPreference? = null,
    onDismiss: () -> Unit,
    onCreateGeneratedRoutine: (routine: GeneratedWeeklyRoutine, customName: String) -> Unit,
    onCreateMuscleSchedule: (planName: String, specs: List<DayMuscleAssignmentSpec>, autoFillExercises: Boolean) -> Unit,
    onCreateFromScratch: (planName: String) -> Unit,
    onCreateFromTemplate: (planName: String, template: TrainingRepository.PlanTemplate) -> Unit,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current

    var mode by remember { mutableStateOf(QuickPlanBuilderMode.SMART) }
    var customName by remember { mutableStateOf("") }
    var showRenameField by remember { mutableStateOf(false) }

    // --- AUTO-BUILD STATE ---
    var selectedFrequency by remember { mutableStateOf(TrainingFrequencyPreference.DAYS_4) }
    var selectedGoal by remember { mutableStateOf(initialGoal ?: TrainingGoalPreference.HYPERTROPHY) }
    var selectedEquipment by remember { mutableStateOf(initialEquipment ?: EquipmentPreference.FULL_GYM) }
    var generatedRoutine by remember {
        mutableStateOf(
            RoutineGenerator.generate(
                frequency = TrainingFrequencyPreference.DAYS_4,
                goal = initialGoal ?: TrainingGoalPreference.HYPERTROPHY,
                experience = initialExperience ?: ExperienceLevelPreference.INTERMEDIATE,
                equipment = initialEquipment ?: EquipmentPreference.FULL_GYM,
            ),
        )
    }
    var inlineEditingSmartDow by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(selectedFrequency, selectedGoal, selectedEquipment) {
        generatedRoutine = RoutineGenerator.generate(
            frequency = selectedFrequency,
            goal = selectedGoal,
            experience = initialExperience ?: ExperienceLevelPreference.INTERMEDIATE,
            equipment = selectedEquipment,
        )
        inlineEditingSmartDow = null
    }

    // --- CUSTOM SPLIT STATE ---
    var focusedDow by remember { mutableIntStateOf(1) }
    var dayMusclesMap by remember {
        mutableStateOf(
            mapOf(
                1 to setOf("CHEST", "TRICEPS"),
                2 to setOf("BACK", "BICEPS"),
                3 to emptySet(),
                4 to setOf("LEGS", "CORE"),
                5 to setOf("SHOULDERS", "ARMS"),
                6 to emptySet(),
                7 to emptySet(),
            ),
        )
    }
    var dayRestMap by remember {
        mutableStateOf(
            mapOf(1 to false, 2 to false, 3 to true, 4 to false, 5 to false, 6 to true, 7 to true),
        )
    }
    var autoFillExercises by remember { mutableStateOf(true) }
    var showSubdivisions by remember { mutableStateOf(false) }
    val (majorMuscles, subdivisionMuscles) = remember(customMuscleGroups) {
        anatomicalMuscleOptions(customMuscleGroups)
    }

    // --- TEMPLATES STATE ---
    var selectedTemplate by remember { mutableStateOf<TrainingRepository.PlanTemplate?>(TrainingRepository.PlanTemplate.UPPER_LOWER_4) }
    var useBlankScratch by remember { mutableStateOf(false) }

    fun applyQuickSkeleton(daysCount: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (daysCount) {
            3 -> {
                dayMusclesMap = mapOf(
                    1 to setOf("CHEST", "BACK"),
                    2 to emptySet(),
                    3 to setOf("LEGS", "CORE"),
                    4 to emptySet(),
                    5 to setOf("SHOULDERS", "ARMS"),
                    6 to emptySet(),
                    7 to emptySet(),
                )
                dayRestMap = mapOf(1 to false, 2 to true, 3 to false, 4 to true, 5 to false, 6 to true, 7 to true)
            }
            4 -> {
                dayMusclesMap = mapOf(
                    1 to setOf("CHEST", "TRICEPS"),
                    2 to setOf("BACK", "BICEPS"),
                    3 to emptySet(),
                    4 to setOf("LEGS", "CORE"),
                    5 to setOf("SHOULDERS", "ARMS"),
                    6 to emptySet(),
                    7 to emptySet(),
                )
                dayRestMap = mapOf(1 to false, 2 to false, 3 to true, 4 to false, 5 to false, 6 to true, 7 to true)
            }
            5 -> {
                dayMusclesMap = mapOf(
                    1 to setOf("CHEST"),
                    2 to setOf("BACK"),
                    3 to setOf("LEGS"),
                    4 to setOf("SHOULDERS", "CORE"),
                    5 to setOf("ARMS"),
                    6 to emptySet(),
                    7 to emptySet(),
                )
                dayRestMap = mapOf(1 to false, 2 to false, 3 to false, 4 to false, 5 to false, 6 to true, 7 to true)
            }
            else -> {
                dayMusclesMap = (1..7).associateWith { emptySet() }
                dayRestMap = (1..7).associateWith { true }
            }
        }
        focusedDow = 1
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            color = colors.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("quick_plan_builder_sheet"),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                ) {
                    // Header Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "EASY WEEKLY PLANNER",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.accent,
                            )
                            Text(
                                text = "BUILD YOUR PLAN",
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.primaryText,
                            )
                        }
                        TrainingTactileIconButton(
                            icon = Icons.Filled.Close,
                            contentDescription = "Close plan builder",
                            containerColor = colors.secondarySurface,
                            iconTint = colors.primaryText,
                            pressedTint = colors.accent,
                            buttonSize = 44.dp,
                            iconSize = 20.dp,
                            onClick = onDismiss,
                            modifier = Modifier.testTag("quick_plan_close_button"),
                        )
                    }

                    // 3-Mode Liquid Switcher
                    KineticSlidingSegmentedBar(
                        options = QuickPlanBuilderMode.entries,
                        selectedOption = mode,
                        labelOf = { it.label },
                        testTagOf = { "quick_plan_mode_${it.name.lowercase()}" },
                        onSelect = { mode = it },
                        height = 44.dp,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Scrollable Builder Body
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (mode) {
                            QuickPlanBuilderMode.SMART -> {
                                // Step 1: Days per week (large 1-tap pills)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "1. HOW MANY DAYS A WEEK?",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                    )
                                    val freqOptions = listOf(
                                        TrainingFrequencyPreference.DAYS_2 to "2",
                                        TrainingFrequencyPreference.DAYS_3 to "3",
                                        TrainingFrequencyPreference.DAYS_4 to "4",
                                        TrainingFrequencyPreference.DAYS_5 to "5",
                                        TrainingFrequencyPreference.DAYS_6 to "6",
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        freqOptions.forEach { (freq, digit) ->
                                            val isSelected = selectedFrequency == freq
                                            val bg by animateColorAsState(
                                                targetValue = if (isSelected) colors.accent else colors.secondarySurface,
                                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                                label = "freq_bg_${freq.name}",
                                            )
                                            Surface(
                                                color = bg,
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.divider),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 54.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedFrequency = freq
                                                    }
                                                    .testTag("quick_plan_days_${freq.daysPerWeek}"),
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center,
                                                    modifier = Modifier.padding(vertical = 8.dp),
                                                ) {
                                                    Text(
                                                        text = digit,
                                                        style = MaterialTheme.typography.titleLarge,
                                                        color = if (isSelected) colors.onAccent else colors.primaryText,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        text = "DAYS",
                                                        style = TrainingMonoStyles.microCaption,
                                                        color = if (isSelected) colors.onAccent.copy(alpha = 0.85f) else colors.mutedText,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Step 2: Goal
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "2. WHAT IS YOUR FOCUS?",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                    )
                                    val goalOptions = listOf(
                                        TrainingGoalPreference.HYPERTROPHY to "MUSCLE",
                                        TrainingGoalPreference.STRENGTH to "STRENGTH",
                                        TrainingGoalPreference.ATHLETIC to "ATHLETIC",
                                        TrainingGoalPreference.GENERAL_FITNESS to "FITNESS",
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        goalOptions.forEach { (goal, shortLabel) ->
                                            val isSelected = selectedGoal == goal
                                            QuickChoicePill(
                                                label = shortLabel,
                                                selected = isSelected,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    selectedGoal = goal
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("quick_plan_goal_${goal.name.lowercase()}"),
                                            )
                                        }
                                    }
                                }

                                // Step 3: Equipment
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "3. EQUIPMENT AVAILABLE",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                    )
                                    val eqOptions = listOf(
                                        EquipmentPreference.FULL_GYM to "FULL GYM",
                                        EquipmentPreference.DUMBBELLS_BASIC to "DUMBBELLS",
                                        EquipmentPreference.HOME_BODYWEIGHT to "BODYWEIGHT",
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        eqOptions.forEach { (eq, label) ->
                                            val isSelected = selectedEquipment == eq
                                            QuickChoicePill(
                                                label = label,
                                                selected = isSelected,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    selectedEquipment = eq
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("quick_plan_eq_${eq.name.lowercase()}"),
                                            )
                                        }
                                    }
                                }

                                // Live 7-Day Ready Preview (with inline 1-tap day tweak)
                                Surface(
                                    color = colors.secondarySurface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quick_plan_live_preview"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = colors.accent,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = customName.ifBlank { generatedRoutine.planName },
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.primaryText,
                                                )
                                            }
                                            Text(
                                                text = "TAP DAY TO EDIT",
                                                style = TrainingMonoStyles.microCaption,
                                                color = colors.mutedText,
                                            )
                                        }

                                        generatedRoutine.days.forEach { day ->
                                            val isEditingThis = inlineEditingSmartDow == day.dayOfWeek
                                            SmartPreviewDayRow(
                                                day = day,
                                                isEditing = isEditingThis,
                                                onToggleEdit = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    inlineEditingSmartDow = if (isEditingThis) null else day.dayOfWeek
                                                },
                                                onUpdateDay = { updated ->
                                                    generatedRoutine = generatedRoutine.copy(
                                                        days = generatedRoutine.days.map {
                                                            if (it.dayOfWeek == updated.dayOfWeek) updated else it
                                                        },
                                                    )
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            QuickPlanBuilderMode.CUSTOM -> {
                                // 1-tap starting layouts so user doesn't start from an empty void
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "QUICK START LAYOUT (OPTIONAL)",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.secondaryText,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        listOf(
                                            3 to "3-DAY",
                                            4 to "4-DAY",
                                            5 to "5-DAY",
                                            0 to "CLEAR",
                                        ).forEach { (daysCount, label) ->
                                            Surface(
                                                color = colors.secondarySurface,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, colors.divider),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { applyQuickSkeleton(daysCount) }
                                                    .testTag("custom_skeleton_$daysCount"),
                                            ) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                                    Text(
                                                        text = label,
                                                        style = TrainingMonoStyles.microCaption,
                                                        color = if (daysCount == 0) colors.mutedText else colors.accent,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Mon–Sun Day Strip
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "TAP A DAY TO PICK MUSCLES",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        (1..7).forEach { dow ->
                                            val isFocused = focusedDow == dow
                                            val isDayRest = dayRestMap[dow] == true
                                            val muscles = dayMusclesMap[dow].orEmpty()
                                            val shortSummary = when {
                                                isDayRest -> "REST"
                                                muscles.isEmpty() -> "EMPTY"
                                                else -> muscles.first().take(5) + if (muscles.size > 1) "+${muscles.size - 1}" else ""
                                            }
                                            Surface(
                                                color = if (isFocused) colors.accent else colors.secondarySurface,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, if (isFocused) colors.accent else colors.divider),
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 64.dp, minHeight = 52.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        focusedDow = dow
                                                    }
                                                    .testTag("modal_schedule_day_$dow"),
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                ) {
                                                    Text(
                                                        text = BUILDER_DAY_NAMES[dow - 1],
                                                        style = TrainingMonoStyles.microCaption,
                                                        color = if (isFocused) colors.onAccent else colors.primaryText,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        text = shortSummary,
                                                        style = TrainingMonoStyles.microCaption,
                                                        color = if (isFocused) colors.onAccent.copy(alpha = 0.85f) else colors.mutedText,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Focused Day Muscle Picker Card
                                val currentIsRest = dayRestMap[focusedDow] == true
                                val currentMuscles = dayMusclesMap[focusedDow].orEmpty()
                                Surface(
                                    color = colors.secondarySurface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, colors.divider),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column {
                                                Text(
                                                    text = "${BUILDER_DAY_NAMES[focusedDow - 1]} WORKOUT",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.primaryText,
                                                )
                                                Text(
                                                    text = if (currentIsRest) "Rest & recovery day" else if (currentMuscles.isEmpty()) "Tap muscles below" else currentMuscles.joinToString(" + "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (currentIsRest) colors.mutedText else colors.accent,
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = "REST",
                                                    style = TrainingMonoStyles.microCaption,
                                                    color = colors.secondaryText,
                                                )
                                                Switch(
                                                    checked = currentIsRest,
                                                    onCheckedChange = { checked ->
                                                        dayRestMap = dayRestMap + (focusedDow to checked)
                                                    },
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = colors.onAccent,
                                                        checkedTrackColor = colors.accent,
                                                    ),
                                                    modifier = Modifier.testTag("modal_day_rest_switch"),
                                                )
                                            }
                                        }

                                        if (!currentIsRest) {
                                            // 6 Clean Big Anatomical Muscles
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                majorMuscles.forEach { mg ->
                                                    val selected = mg in currentMuscles
                                                    MuscleSelectionChip(
                                                        label = mg,
                                                        selected = selected,
                                                        onClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            val updated = if (selected) currentMuscles - mg else currentMuscles + mg
                                                            dayMusclesMap = dayMusclesMap + (focusedDow to updated)
                                                        },
                                                        testTag = "modal_muscle_chip_$mg",
                                                    )
                                                }
                                            }

                                            // Collapsible Specific Muscles Drawer (keeps UI calm!)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { showSubdivisions = !showSubdivisions }
                                                    .padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = if (showSubdivisions) "HIDE SPECIFIC MUSCLES" else "+ SPECIFIC MUSCLES (BICEPS, TRICEPS, QUADS…)",
                                                    style = TrainingMonoStyles.microCaption,
                                                    color = colors.secondaryText,
                                                )
                                                Icon(
                                                    imageVector = if (showSubdivisions) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                    contentDescription = null,
                                                    tint = colors.secondaryText,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }

                                            AnimatedVisibility(visible = showSubdivisions) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    subdivisionMuscles.forEach { sub ->
                                                        val selected = sub in currentMuscles
                                                        MuscleSelectionChip(
                                                            label = sub,
                                                            selected = selected,
                                                            onClick = {
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                val updated = if (selected) currentMuscles - sub else currentMuscles + sub
                                                                dayMusclesMap = dayMusclesMap + (focusedDow to updated)
                                                            },
                                                            testTag = "modal_muscle_chip_${sub.replace(" ", "_")}",
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Auto-fill starter exercises toggle (ON by default!)
                                Surface(
                                    color = colors.secondarySurface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, if (autoFillExercises) colors.accent.copy(alpha = 0.45f) else colors.divider),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "AUTO-FILL STARTER EXERCISES",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.primaryText,
                                            )
                                            Text(
                                                text = "Adds 4 matching exercises per training day so you can start right away. Edit anytime.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.secondaryText,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Switch(
                                            checked = autoFillExercises,
                                            onCheckedChange = { autoFillExercises = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = colors.onAccent,
                                                checkedTrackColor = colors.accent,
                                            ),
                                            modifier = Modifier.testTag("custom_plan_autofill_switch"),
                                        )
                                    }
                                }
                            }

                            QuickPlanBuilderMode.TEMPLATES -> {
                                Text(
                                    text = "PICK A PROVEN SCHEDULE — READY TO LOG IMMEDIATELY",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.accent,
                                )
                                TrainingRepository.PlanTemplate.entries.forEach { template ->
                                    val isSelected = !useBlankScratch && selectedTemplate == template
                                    Surface(
                                        color = if (isSelected) colors.accentSubtle else colors.secondarySurface,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.2.dp, if (isSelected) colors.accent else colors.divider),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                useBlankScratch = false
                                                selectedTemplate = template
                                            }
                                            .testTag("modal_plan_option_${template.name}"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(
                                                    text = template.label,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (isSelected) colors.accent else colors.primaryText,
                                                )
                                                Text(
                                                    text = template.tagline,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.secondaryText,
                                                )
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = "Selected",
                                                    tint = colors.accent,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                // Blank 7-day option at the bottom
                                Surface(
                                    color = if (useBlankScratch) colors.accentSubtle else colors.secondarySurface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.2.dp, if (useBlankScratch) colors.accent else colors.divider),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            useBlankScratch = true
                                        }
                                        .testTag("modal_plan_option_scratch"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = "EMPTY 7-DAY CANVAS",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (useBlankScratch) colors.accent else colors.primaryText,
                                            )
                                            Text(
                                                text = "Start completely blank and configure days later.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.secondaryText,
                                            )
                                        }
                                        if (useBlankScratch) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                tint = colors.accent,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Optional Plan Name (collapsed by default so zero typing is needed!)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showRenameField = !showRenameField }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (customName.isNotBlank()) "PLAN NAME: ${customName.uppercase()}" else "+ RENAME PLAN (OPTIONAL)",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                                Icon(
                                    imageVector = if (showRenameField) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    tint = colors.mutedText,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            AnimatedVisibility(visible = showRenameField) {
                                OutlinedTextField(
                                    value = customName,
                                    onValueChange = { if (it.length <= 40) customName = it },
                                    label = { Text("CUSTOM PLAN NAME") },
                                    placeholder = { Text("e.g. WINTER STRENGTH") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = colors.accent,
                                        unfocusedBorderColor = colors.divider,
                                        focusedTextColor = colors.primaryText,
                                        unfocusedTextColor = colors.primaryText,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("modal_new_plan_name_input"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Sticky Bottom CTA Bar
                    EditorialDivider()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.background)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        val ctaLabel = when (mode) {
                            QuickPlanBuilderMode.SMART -> "CREATE & ACTIVATE PLAN"
                            QuickPlanBuilderMode.CUSTOM -> if (autoFillExercises) "CREATE PLAN WITH EXERCISES" else "SAVE MUSCLE SCHEDULE"
                            QuickPlanBuilderMode.TEMPLATES -> if (useBlankScratch) "CREATE BLANK PLAN" else "ACTIVATE TEMPLATE"
                        }
                        TrainingPrimaryButton(
                            text = ctaLabel,
                            trailingIcon = Icons.Filled.Check,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                when (mode) {
                                    QuickPlanBuilderMode.SMART -> {
                                        onCreateGeneratedRoutine(generatedRoutine, customName.trim())
                                    }
                                    QuickPlanBuilderMode.CUSTOM -> {
                                        val specs = (1..7).map { dow ->
                                            val isRest = dayRestMap[dow] == true
                                            val muscles = if (isRest) emptyList() else dayMusclesMap[dow].orEmpty().toList()
                                            DayMuscleAssignmentSpec(
                                                dayOfWeek = dow,
                                                title = if (isRest) "REST DAY" else muscles.joinToString(" + "),
                                                muscleGroups = muscles,
                                                isRestDay = isRest,
                                            )
                                        }
                                        val activeDays = specs.count { !it.isRestDay && it.muscleGroups.isNotEmpty() }
                                        val defaultName = if (activeDays > 0) "${activeDays}-DAY CUSTOM SPLIT" else "WEEKLY MUSCLE SCHEDULE"
                                        onCreateMuscleSchedule(
                                            customName.trim().ifBlank { defaultName },
                                            specs,
                                            autoFillExercises,
                                        )
                                    }
                                    QuickPlanBuilderMode.TEMPLATES -> {
                                        if (useBlankScratch || selectedTemplate == null) {
                                            onCreateFromScratch(customName.trim().ifBlank { "CUSTOM ANATOMICAL SPLIT" })
                                        } else {
                                            val tpl = selectedTemplate!!
                                            onCreateFromTemplate(customName.trim().ifBlank { tpl.label }, tpl)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("modal_confirm_create_plan_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) colors.accentSubtle else colors.secondarySurface,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "choice_pill_bg_$label",
    )
    val border by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "choice_pill_border_$label",
    )
    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .pressableScale(interaction, pressedScale = 0.94f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick,
            ),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            Text(
                text = label,
                style = TrainingMonoStyles.microCaption,
                color = if (selected) colors.accent else colors.primaryText,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartPreviewDayRow(
    day: GeneratedRoutineDay,
    isEditing: Boolean,
    onToggleEdit: () -> Unit,
    onUpdateDay: (GeneratedRoutineDay) -> Unit,
) {
    val colors = TrainingTheme.colors
    val dayLabel = BUILDER_DAY_NAMES.getOrElse(day.dayOfWeek - 1) { "DAY ${day.dayOfWeek}" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isEditing) colors.elevatedSurface else colors.background.copy(alpha = 0.55f))
            .border(1.dp, if (isEditing) colors.accent.copy(alpha = 0.55f) else colors.divider.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .clickable(onClick = onToggleEdit)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("smart_preview_day_${day.dayOfWeek}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = dayLabel,
                    style = TrainingMonoStyles.microCaption,
                    color = if (day.isRestDay) colors.mutedText else colors.accent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(36.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (day.isRestDay) "REST DAY" else day.muscleGroups.joinToString(" + ").ifBlank { day.title },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (day.isRestDay) colors.mutedText else colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!day.isRestDay && day.suggestedExercises.isNotEmpty()) {
                        Text(
                            text = "${day.suggestedExercises.size} exercises · ${day.targetSets}×${day.targetReps}",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.secondaryText,
                        )
                    }
                }
            }
            EditorialStatusTag(
                label = if (isEditing) "DONE" else if (day.isRestDay) "REST" else "EDIT",
                containerColor = if (isEditing) colors.accentSubtle else colors.elevatedSurface,
                contentColor = if (isEditing) colors.accent else colors.secondaryText,
            )
        }

        AnimatedVisibility(visible = isEditing) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorialDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "REST DAY",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.secondaryText,
                    )
                    Switch(
                        checked = day.isRestDay,
                        onCheckedChange = { rest ->
                            if (rest) {
                                onUpdateDay(day.copy(isRestDay = true, title = "REST DAY", muscleGroups = emptyList(), suggestedExercises = emptyList()))
                            } else {
                                val fallback = listOf("CHEST", "BACK")
                                val ex = RoutineGenerator.suggestExercisesForMuscles(fallback, targetCount = 4)
                                onUpdateDay(day.copy(isRestDay = false, title = fallback.joinToString(" + "), muscleGroups = fallback, suggestedExercises = ex))
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent,
                        ),
                    )
                }
                if (!day.isRestDay) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PresetMuscleGroup.entries.map { it.name }.forEach { mg ->
                            val selected = day.muscleGroups.any { it.equals(mg, ignoreCase = true) }
                            MuscleSelectionChip(
                                label = mg,
                                selected = selected,
                                onClick = {
                                    val next = if (selected) {
                                        day.muscleGroups.filterNot { it.equals(mg, ignoreCase = true) }
                                    } else {
                                        day.muscleGroups + mg
                                    }
                                    val clean = next.ifEmpty { listOf(mg) }
                                    val nextEx = RoutineGenerator.suggestExercisesForMuscles(clean, targetCount = 4)
                                    onUpdateDay(
                                        day.copy(
                                            muscleGroups = clean,
                                            title = clean.joinToString(" + "),
                                            suggestedExercises = nextEx,
                                        ),
                                    )
                                },
                                testTag = "smart_day_${day.dayOfWeek}_muscle_$mg",
                            )
                        }
                    }
                }
            }
        }
    }
}
