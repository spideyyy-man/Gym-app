package com.example.feature.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ActionButtonState
import com.example.core.designsystem.EditorialScreenHeroBanner
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.TrainingSecondaryButton
import com.example.core.designsystem.pressableScale
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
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
import kotlinx.coroutines.launch

private const val LB_TO_KG = 0.45359237

private val DAY_LABELS = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

/**
 * TRAINING 3.0 — Short, Personal & Skip-Friendly Onboarding (30–60 seconds).
 *
 * - Step 1: Identity (Name, KG/LBS) + independently skippable optional Height & Bodyweight
 *   (stored as dated measurements when supplied; zero BMI, zero judgement, zero load prescription).
 * - Step 2: Optional Training Preferences (Frequency, Goal, Experience, Equipment) with 1-tap Skip.
 * - Step 3: Live Generated Weekly Routine Preview adapted to preferences, with immediate
 *   day-by-day anatomical editing, Accept, or Skip Customization straight into Home.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingSetupScreen(
    repository: TrainingRepository,
    initialDisplayName: String,
    email: String,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var step by rememberSaveable { mutableIntStateOf(0) } // 0 = Identity, 1 = Preferences, 2 = Generated Routine
    var nameInput by rememberSaveable(initialDisplayName) {
        mutableStateOf(if (initialDisplayName == "ATHLETE") "" else initialDisplayName)
    }
    var selectedUnit by rememberSaveable { mutableStateOf(WeightUnit.KG) }

    // Optional measurements — independently skippable
    var heightCmInput by rememberSaveable { mutableStateOf("") }
    var heightSkipped by rememberSaveable { mutableStateOf(false) }
    var weightInput by rememberSaveable { mutableStateOf("") }
    var weightSkipped by rememberSaveable { mutableStateOf(false) }

    // Optional training preferences — every question skippable
    var selectedFrequency by rememberSaveable { mutableStateOf<TrainingFrequencyPreference?>(null) }
    var selectedGoal by rememberSaveable { mutableStateOf<TrainingGoalPreference?>(null) }
    var selectedExperience by rememberSaveable { mutableStateOf<ExperienceLevelPreference?>(null) }
    var selectedEquipment by rememberSaveable { mutableStateOf<EquipmentPreference?>(null) }

    // Generated routine preview & immediate per-day customization
    var generatedRoutine by remember {
        mutableStateOf(
            RoutineGenerator.generate(
                frequency = null,
                goal = null,
                experience = null,
                equipment = null,
            ),
        )
    }
    var customPlanName by rememberSaveable { mutableStateOf("") }
    var editingPreviewDay by remember { mutableStateOf<GeneratedRoutineDay?>(null) }
    var finishState by remember { mutableStateOf(ActionButtonState.IDLE) }

    // Regenerate baseline preview whenever preferences change prior to entering Step 2
    LaunchedEffect(selectedFrequency, selectedGoal, selectedExperience, selectedEquipment) {
        generatedRoutine = RoutineGenerator.generate(
            frequency = selectedFrequency,
            goal = selectedGoal,
            experience = selectedExperience,
            equipment = selectedEquipment,
        )
    }

    BackHandler(enabled = step > 0) {
        step -= 1
    }

    val progressFraction by animateFloatAsState(
        targetValue = (step + 1) / 3f,
        animationSpec = TrainingMotion.standardTween(reducedMotion),
        label = "onboarding_progress",
    )

    fun parseOptionalHeightCm(): Double? {
        if (heightSkipped) return null
        return heightCmInput.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it in 80.0..260.0 }
    }

    fun parseOptionalBodyWeightKg(): Double? {
        if (weightSkipped) return null
        val raw = weightInput.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val kg = if (selectedUnit == WeightUnit.LB) raw * LB_TO_KG else raw
        return kg.takeIf { it in 20.0..400.0 }
    }

    fun finishAndEnterHome(includeGeneratedSchedule: Boolean) {
        if (finishState == ActionButtonState.LOADING) return
        finishState = ActionButtonState.LOADING
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            repository.completeOnboarding(
                displayName = nameInput.ifBlank { initialDisplayName },
                preferredUnit = selectedUnit,
                selectedTemplate = null,
                buildFromScratch = false,
                customPlanName = customPlanName.trim(),
                heightCm = parseOptionalHeightCm(),
                bodyWeightKg = parseOptionalBodyWeightKg(),
                trainingFrequency = selectedFrequency?.name.orEmpty(),
                trainingGoal = selectedGoal?.name.orEmpty(),
                experienceLevel = selectedExperience?.name.orEmpty(),
                equipmentPreference = selectedEquipment?.name.orEmpty(),
                generatedRoutine = if (includeGeneratedSchedule) generatedRoutine else null,
            )
            finishState = ActionButtonState.SUCCESS
        }
    }

    editingPreviewDay?.let { targetDay ->
        OnboardingEditDayDialog(
            day = targetDay,
            onDismiss = { editingPreviewDay = null },
            onSave = { updatedDay ->
                editingPreviewDay = null
                generatedRoutine = generatedRoutine.copy(
                    days = generatedRoutine.days.map { existing ->
                        if (existing.dayOfWeek == updatedDay.dayOfWeek) updatedDay else existing
                    },
                )
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("onboarding_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Header with Step Counter + Progress Bar + Skip Shortcut
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "QUICK SETUP · STEP ${step + 1} OF 3",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.accent,
                                modifier = Modifier.testTag("onboarding_step_label"),
                            )
                            if (step == 1) {
                                TextButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        step = 2
                                    },
                                    modifier = Modifier.testTag("onboarding_skip_preferences_button"),
                                ) {
                                    Text(
                                        text = "SKIP",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                    )
                                }
                            } else if (email.isNotBlank()) {
                                Text(
                                    text = email.lowercase(),
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                EditorialStatusTag(
                                    label = "LOCAL GUEST",
                                    containerColor = colors.elevatedSurface,
                                    contentColor = colors.secondaryText,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(colors.elevatedSurface),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFraction)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.accent),
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            fadeIn(TrainingMotion.standardTween(reducedMotion)) togetherWith
                                fadeOut(TrainingMotion.microTween(reducedMotion))
                        },
                        label = "onboarding_step_transition",
                    ) { activeStep ->
                        when (activeStep) {
                            // STEP 1 — IDENTITY & OPTIONAL MEASUREMENTS
                            0 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "SET YOUR BASELINE",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = colors.primaryText,
                                    )
                                    Text(
                                        text = "Name and weight unit to start. Height and weight are optional.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                    )
                                }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "DISPLAY NAME",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.secondaryText,
                                )
                                OutlinedTextField(
                                    value = nameInput,
                                    onValueChange = { if (it.length <= 40) nameInput = it },
                                    singleLine = true,
                                    placeholder = { Text("e.g. Alex Mercer", color = colors.mutedText) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = colors.accent,
                                        unfocusedBorderColor = colors.divider,
                                        focusedTextColor = colors.primaryText,
                                        unfocusedTextColor = colors.primaryText,
                                        cursorColor = colors.accent,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_name_input"),
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "PREFERRED WEIGHT UNIT",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.secondaryText,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    WeightUnit.entries.forEach { unit ->
                                        val selected = selectedUnit == unit
                                        val unitInteraction = remember { MutableInteractionSource() }
                                        val bg by animateColorAsState(
                                            targetValue = if (selected) colors.accentSubtle else colors.secondarySurface,
                                            animationSpec = TrainingMotion.microTween(reducedMotion),
                                            label = "unit_bg_${unit.name}",
                                        )
                                        val border by animateColorAsState(
                                            targetValue = if (selected) colors.accent else colors.divider,
                                            animationSpec = TrainingMotion.microTween(reducedMotion),
                                            label = "unit_border_${unit.name}",
                                        )
                                        Surface(
                                            color = bg,
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(1.2.dp, border),
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 56.dp)
                                                .pressableScale(unitInteraction, pressedScale = 0.96f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable(
                                                    interactionSource = unitInteraction,
                                                    indication = LocalIndication.current,
                                                    role = Role.RadioButton,
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedUnit = unit
                                                    },
                                                )
                                                .testTag("onboarding_unit_${unit.name}"),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = null,
                                                        tint = colors.accent,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                }
                                                Text(
                                                    text = if (unit == WeightUnit.KG) "KILOGRAMS (KG)" else "POUNDS (LBS)",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) colors.accent else colors.primaryText,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Optional Measurements Card (independently skippable, zero BMI/judgement)
                            Surface(
                                color = colors.secondarySurface.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, colors.divider),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "OPTIONAL MEASUREMENTS",
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.accent,
                                        )
                                        Text(
                                            text = "SKIP EITHER OR BOTH",
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.mutedText,
                                        )
                                    }
                                    Text(
                                        text = "Saved privately as dated entries if entered. Never required and never used to judge or prescribe weights.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                    )

                                    // Optional Height Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = if (heightSkipped) "" else heightCmInput,
                                            onValueChange = {
                                                heightSkipped = false
                                                heightCmInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5)
                                            },
                                            enabled = !heightSkipped,
                                            singleLine = true,
                                            label = { Text("Height (cm) — optional") },
                                            placeholder = { Text("e.g. 178", color = colors.mutedText) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = colors.accent,
                                                unfocusedBorderColor = colors.divider,
                                                focusedTextColor = colors.primaryText,
                                                unfocusedTextColor = colors.primaryText,
                                                cursorColor = colors.accent,
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("onboarding_height_input"),
                                        )
                                        TextButton(
                                            onClick = {
                                                heightSkipped = !heightSkipped
                                                if (heightSkipped) heightCmInput = ""
                                            },
                                            modifier = Modifier.testTag("onboarding_skip_height"),
                                        ) {
                                            Text(
                                                text = if (heightSkipped) "SKIPPED" else "SKIP",
                                                style = TrainingMonoStyles.microCaption,
                                                color = if (heightSkipped) colors.accent else colors.secondaryText,
                                            )
                                        }
                                    }

                                    // Optional Bodyweight Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = if (weightSkipped) "" else weightInput,
                                            onValueChange = {
                                                weightSkipped = false
                                                weightInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5)
                                            },
                                            enabled = !weightSkipped,
                                            singleLine = true,
                                            label = { Text("Bodyweight (${selectedUnit.label}) — optional") },
                                            placeholder = {
                                                Text(
                                                    if (selectedUnit == WeightUnit.KG) "e.g. 76.5" else "e.g. 168",
                                                    color = colors.mutedText,
                                                )
                                            },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = colors.accent,
                                                unfocusedBorderColor = colors.divider,
                                                focusedTextColor = colors.primaryText,
                                                unfocusedTextColor = colors.primaryText,
                                                cursorColor = colors.accent,
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("onboarding_weight_input"),
                                        )
                                        TextButton(
                                            onClick = {
                                                weightSkipped = !weightSkipped
                                                if (weightSkipped) weightInput = ""
                                            },
                                            modifier = Modifier.testTag("onboarding_skip_weight"),
                                        ) {
                                            Text(
                                                text = if (weightSkipped) "SKIPPED" else "SKIP",
                                                style = TrainingMonoStyles.microCaption,
                                                color = if (weightSkipped) colors.accent else colors.secondaryText,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // STEP 2 — OPTIONAL TRAINING PREFERENCES (EVERY QUESTION SKIPPABLE)
                        1 -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            EditorialScreenHeroBanner(
                                imageRes = R.drawable.img_hero_completed,
                                eyebrow = "STEP 02 · TRAINING PREFERENCES",
                                title = "HOW DO YOU TRAIN?",
                                subtitle = "Pick any preferences you like — or tap Skip to get a balanced, editable starting routine.",
                                minHeight = 104.dp,
                            )

                            // Frequency
                            PreferenceChipSection(
                                title = "TRAINING FREQUENCY (OPTIONAL)",
                                options = TrainingFrequencyPreference.entries,
                                selected = selectedFrequency,
                                labelOf = { it.label },
                                tagOf = { pref ->
                                    if (pref == TrainingFrequencyPreference.DAYS_4) {
                                        "onboarding_choice_UPPER_LOWER_4"
                                    } else {
                                        "onboarding_freq_${pref.name}"
                                    }
                                },
                                onToggle = { picked ->
                                    selectedFrequency = if (selectedFrequency == picked) null else picked
                                },
                            )

                            // Goal
                            PreferenceChipSection(
                                title = "PRIMARY GOAL (OPTIONAL)",
                                options = TrainingGoalPreference.entries,
                                selected = selectedGoal,
                                labelOf = { it.label },
                                tagOf = { "onboarding_goal_${it.name}" },
                                onToggle = { picked ->
                                    selectedGoal = if (selectedGoal == picked) null else picked
                                },
                            )

                            // Experience
                            PreferenceChipSection(
                                title = "EXPERIENCE LEVEL (OPTIONAL)",
                                options = ExperienceLevelPreference.entries,
                                selected = selectedExperience,
                                labelOf = { it.label },
                                tagOf = { "onboarding_exp_${it.name}" },
                                onToggle = { picked ->
                                    selectedExperience = if (selectedExperience == picked) null else picked
                                },
                            )

                            // Equipment
                            PreferenceChipSection(
                                title = "AVAILABLE EQUIPMENT (OPTIONAL)",
                                options = EquipmentPreference.entries,
                                selected = selectedEquipment,
                                labelOf = { it.label },
                                tagOf = { "onboarding_equip_${it.name}" },
                                onToggle = { picked ->
                                    selectedEquipment = if (selectedEquipment == picked) null else picked
                                },
                            )
                        }

                        // STEP 3 — GENERATED WEEKLY ROUTINE PREVIEW & IMMEDIATE EDITING
                        else -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            EditorialScreenHeroBanner(
                                imageRes = R.drawable.img_quote_gym_backdrop_1796199311622,
                                eyebrow = "STEP 03 · YOUR STARTING SCHEDULE",
                                title = generatedRoutine.planName,
                                subtitle = generatedRoutine.description,
                                minHeight = 108.dp,
                            )

                            if (generatedRoutine.isConservativeDefault) {
                                Surface(
                                    color = colors.accentSubtle,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_default_routine_badge"),
                                ) {
                                    Text(
                                        text = "CONSERVATIVE DEFAULT SCHEDULE · TAP ANY DAY BELOW TO EDIT MUSCLES OR REST DAYS",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = customPlanName,
                                onValueChange = { if (it.length <= 40) customPlanName = it },
                                singleLine = true,
                                label = { Text("Schedule Name (optional)") },
                                placeholder = { Text(generatedRoutine.planName, color = colors.mutedText) },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.accent,
                                    unfocusedBorderColor = colors.divider,
                                    focusedTextColor = colors.primaryText,
                                    unfocusedTextColor = colors.primaryText,
                                    cursorColor = colors.accent,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_plan_name_input"),
                            )

                            Text(
                                text = "WEEKLY MUSCLE SCHEDULE (TAP ANY DAY TO CUSTOMIZE)",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.secondaryText,
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                generatedRoutine.days.forEach { day ->
                                    val dayLabel = DAY_LABELS.getOrElse(day.dayOfWeek - 1) { "DAY ${day.dayOfWeek}" }
                                    val musclesText = if (day.isRestDay) {
                                        "REST & RECOVERY"
                                    } else {
                                        day.muscleGroups.joinToString(" · ").ifBlank { day.title }
                                    }
                                    Surface(
                                        color = if (day.isRestDay) {
                                            colors.secondarySurface.copy(alpha = 0.65f)
                                        } else {
                                            colors.elevatedSurface.copy(alpha = 0.90f)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (day.isRestDay) colors.divider else colors.accent.copy(alpha = 0.32f),
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                editingPreviewDay = day
                                            }
                                            .testTag("onboarding_edit_day_${day.dayOfWeek}"),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Surface(
                                                    color = if (day.isRestDay) colors.background else colors.accentSubtle,
                                                    shape = RoundedCornerShape(8.dp),
                                                ) {
                                                    Text(
                                                        text = dayLabel,
                                                        style = TrainingMonoStyles.microCaption,
                                                        color = if (day.isRestDay) colors.mutedText else colors.accent,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                    )
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = musclesText,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = if (day.isRestDay) colors.secondaryText else colors.primaryText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    if (!day.isRestDay) {
                                                        Text(
                                                            text = "${day.suggestedExercises.size} starter exercises · ${day.targetSets}×${day.targetReps} · editable anytime",
                                                            style = TrainingMonoStyles.microCaption,
                                                            color = colors.mutedText,
                                                        )
                                                    }
                                                }
                                            }
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Edit $dayLabel",
                                                tint = colors.secondaryText,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Persistent Bottom Action Row (Never traps user)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (step > 0) {
                        TrainingSecondaryButton(
                            text = "BACK",
                            leadingIcon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = { step -= 1 },
                            modifier = Modifier
                                .weight(0.42f)
                                .testTag("onboarding_back_button"),
                        )
                    }
                    if (step < 2) {
                        TrainingPrimaryButton(
                            text = if (step == 0) "CONTINUE" else "GENERATE ROUTINE",
                            trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                step += 1
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_next_button"),
                        )
                    } else {
                        TrainingPrimaryButton(
                            text = "ACCEPT & ENTER HOME",
                            loadingText = "SAVING…",
                            successText = "READY",
                            buttonState = finishState,
                            trailingIcon = Icons.Filled.FitnessCenter,
                            onClick = { finishAndEnterHome(includeGeneratedSchedule = true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_finish_button"),
                        )
                    }
                }

                if (step == 2) {
                    TextButton(
                        onClick = { finishAndEnterHome(includeGeneratedSchedule = false) },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("onboarding_skip_routine_button"),
                    ) {
                        Text(
                            text = "SKIP FOR NOW · ENTER HOME WITHOUT SCHEDULE",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.secondaryText,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> PreferenceChipSection(
    title: String,
    options: List<T>,
    selected: T?,
    labelOf: (T) -> String,
    tagOf: (T) -> String,
    onToggle: (T) -> Unit,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = TrainingMonoStyles.microCaption,
            color = colors.secondaryText,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val interaction = remember { MutableInteractionSource() }
                val bg by animateColorAsState(
                    targetValue = if (isSelected) colors.accentSubtle else colors.secondarySurface,
                    animationSpec = TrainingMotion.microTween(reducedMotion),
                    label = "pref_bg_${labelOf(option)}",
                )
                val border by animateColorAsState(
                    targetValue = if (isSelected) colors.accent else colors.divider,
                    animationSpec = TrainingMotion.microTween(reducedMotion),
                    label = "pref_border_${labelOf(option)}",
                )
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, border),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .pressableScale(interaction, pressedScale = 0.95f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Checkbox,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggle(option)
                            },
                        )
                        .testTag(tagOf(option)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = labelOf(option),
                            style = TrainingMonoStyles.microCaption,
                            color = if (isSelected) colors.accent else colors.primaryText,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingEditDayDialog(
    day: GeneratedRoutineDay,
    onDismiss: () -> Unit,
    onSave: (GeneratedRoutineDay) -> Unit,
) {
    val colors = TrainingTheme.colors
    val dayLabel = DAY_LABELS.getOrElse(day.dayOfWeek - 1) { "DAY ${day.dayOfWeek}" }
    var isRest by remember(day) { mutableStateOf(day.isRestDay) }
    var selectedMuscles by remember(day) { mutableStateOf(day.muscleGroups.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        title = {
            Text(
                text = "EDIT $dayLabel",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.primaryText,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Rest Day",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.primaryText,
                    )
                    Switch(
                        checked = isRest,
                        onCheckedChange = { isRest = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.background,
                            checkedTrackColor = colors.accent,
                        ),
                        modifier = Modifier.testTag("onboarding_day_rest_switch"),
                    )
                }

                if (!isRest) {
                    Text(
                        text = "ANATOMICAL MUSCLE GROUPS",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.secondaryText,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PresetMuscleGroup.entries.forEach { mg ->
                            val active = mg.name in selectedMuscles
                            Surface(
                                color = if (active) colors.accentSubtle else colors.secondarySurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (active) colors.accent else colors.divider),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedMuscles = if (active) {
                                            selectedMuscles - mg.name
                                        } else {
                                            selectedMuscles + mg.name
                                        }
                                    }
                                    .testTag("onboarding_day_muscle_${mg.name}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = mg.name,
                                        style = TrainingMonoStyles.microCaption,
                                        color = if (active) colors.accent else colors.primaryText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val orderedMuscles = PresetMuscleGroup.entries
                        .map { it.name }
                        .filter { it in selectedMuscles }
                    val effectiveRest = isRest || orderedMuscles.isEmpty()
                    val refreshedDay = if (effectiveRest) {
                        day.copy(
                            title = "REST DAY",
                            muscleGroups = emptyList(),
                            isRestDay = true,
                            suggestedExercises = emptyList(),
                        )
                    } else {
                        val regen = RoutineGenerator.generate(
                            frequency = TrainingFrequencyPreference.DAYS_5,
                            goal = null,
                            experience = null,
                            equipment = null,
                        )
                        val starterExercises = com.example.domain.model.ExerciseReferenceCatalog.presetExercises
                            .filter { it.primaryGroup in orderedMuscles }
                            .groupBy { it.primaryGroup }
                            .values
                            .flatMap { it.take(2) }
                            .take(4)
                        day.copy(
                            title = orderedMuscles.joinToString(" & "),
                            muscleGroups = orderedMuscles,
                            isRestDay = false,
                            suggestedExercises = starterExercises.ifEmpty { regen.days.first().suggestedExercises },
                        )
                    }
                    onSave(refreshedDay)
                },
                modifier = Modifier.testTag("onboarding_edit_day_save"),
            ) {
                Text("SAVE DAY", color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = colors.secondaryText)
            }
        },
    )
}
