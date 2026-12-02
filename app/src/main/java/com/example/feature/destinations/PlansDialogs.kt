package com.example.feature.destinations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AnatomicalExerciseAnimationCanvas
import com.example.core.designsystem.EditorialStatusTag
import com.example.data.local.ExerciseLoadType
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.CustomMuscleGroup
import com.example.domain.model.ExerciseDefinition
import com.example.domain.model.PlannedExercise
import com.example.domain.model.PresetMuscleGroup
import com.example.domain.model.WorkoutDayPlan
import com.example.domain.model.WorkoutPlan
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

private enum class ExercisePickerMode {
    VISUAL_CARDS,
    DROPDOWN,
    CUSTOM,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditWorkoutDayDialog(
    day: WorkoutDayPlan,
    customMuscleGroups: List<CustomMuscleGroup>,
    onDismiss: () -> Unit,
    onCreateCustomMuscle: (String) -> Unit,
    onSave: (title: String, muscles: List<String>, isRest: Boolean) -> Unit,
) {
    val colors = TrainingTheme.colors
    var title by remember(day.id) { mutableStateOf(day.title) }
    var selectedMuscles by remember(day.id) {
        mutableStateOf(day.muscleGroups.map { it.uppercase() }.toSet())
    }
    var isRest by remember(day.id) { mutableStateOf(day.isRestDay) }
    var customMuscleInput by remember { mutableStateOf("") }

    // Strictly anatomical muscle groups only — NEVER Push/Pull/Legs/Upper/Lower/Recovery
    val availableMuscles = remember(customMuscleGroups) {
        (PresetMuscleGroup.entries.map { it.name } + customMuscleGroups.map { it.name.uppercase() }).distinct()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        textContentColor = colors.secondaryText,
        shape = MaterialTheme.shapes.large,
        title = {
            Text("CONFIGURE TRAINING DAY", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("WORKOUT TITLE") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_day_title_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("REST / RECOVERY DAY", style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                        Text(
                            text = "Separate from anatomical muscle groups",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.mutedText,
                        )
                    }
                    Switch(
                        checked = isRest,
                        onCheckedChange = { isRest = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent,
                        ),
                    )
                }

                if (!isRest) {
                    Text(
                        text = "ASSIGN ANATOMICAL MUSCLE GROUPS",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.accent,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        availableMuscles.forEach { muscle ->
                            val selected = muscle in selectedMuscles
                            Surface(
                                color = if (selected) colors.accent else colors.secondarySurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) colors.accent else colors.divider,
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedMuscles = if (selected) {
                                            selectedMuscles - muscle
                                        } else {
                                            selectedMuscles + muscle
                                        }
                                    }
                                    .testTag("assign_muscle_chip_$muscle"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                    Text(
                                        text = muscle,
                                        style = TrainingMonoStyles.microCaption,
                                        color = if (selected) colors.onAccent else colors.primaryText,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = customMuscleInput,
                            onValueChange = { customMuscleInput = it },
                            placeholder = { Text("Add custom muscle (e.g. NECK)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_muscle_input"),
                        )
                        Surface(
                            color = colors.accentSubtle,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val clean = customMuscleInput.trim().uppercase()
                                    if (clean.isNotEmpty()) {
                                        onCreateCustomMuscle(clean)
                                        selectedMuscles = selectedMuscles + clean
                                        customMuscleInput = ""
                                    }
                                }
                                .testTag("add_custom_muscle_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Create custom muscle group",
                                    tint = colors.accent,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Completed historical workouts remain preserved as immutable snapshots.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val orderedMuscles = if (isRest) emptyList() else selectedMuscles.toList()
                    onSave(title, orderedMuscles, isRest)
                },
                modifier = Modifier.testTag("edit_day_save_button"),
            ) {
                Text("SAVE", style = MaterialTheme.typography.labelLarge, color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", style = MaterialTheme.typography.labelLarge, color = colors.secondaryText)
            }
        },
    )
}

/**
 * TRAINING 2.0 Contextual Exercise Picker for Plans:
 * Supports BOTH:
 * 1. VISUAL CARDS — Multi-select exercise cards filtered by anatomical muscle group (zero manual typing).
 * 2. DROPDOWN — Choose anatomical muscle group -> open exercise dropdown -> configure sets/reps/load/rest/notes.
 * 3. CUSTOM — Optional manual entry for custom user-authored exercises.
 */
@Composable
internal fun AddExerciseDialog(
    day: WorkoutDayPlan,
    availableMuscles: List<String>,
    catalogExercises: List<ExerciseDefinition>,
    preferredUnit: WeightUnit,
    onDismiss: () -> Unit,
    onAddMultipleFromCatalog: (List<ExerciseDefinition>) -> Unit,
    onAdd: (
        name: String,
        muscle: String,
        sets: Int,
        reps: Int,
        restSeconds: Int,
        loadType: ExerciseLoadType,
        defaultWeight: Double?,
        catalogExerciseId: String?,
        notes: String,
    ) -> Unit,
) {
    val colors = TrainingTheme.colors
    var pickerMode by remember { mutableStateOf(ExercisePickerMode.VISUAL_CARDS) }

    val defaultMuscle = remember(day.muscleGroups, availableMuscles) {
        day.muscleGroups.firstOrNull()?.uppercase() ?: availableMuscles.firstOrNull() ?: PresetMuscleGroup.CHEST.name
    }
    var selectedMuscle by remember(day.id) { mutableStateOf(defaultMuscle) }
    var multiSelectedIds by remember(day.id) { mutableStateOf(emptySet<String>()) }

    // Dropdown state
    var dropdownExpanded by remember { mutableStateOf(false) }
    val exercisesForMuscle = remember(catalogExercises, selectedMuscle) {
        catalogExercises.filter { it.primaryGroup.equals(selectedMuscle, ignoreCase = true) }
            .ifEmpty { catalogExercises }
    }
    var dropdownSelectedExercise by remember(selectedMuscle, exercisesForMuscle) {
        mutableStateOf(exercisesForMuscle.firstOrNull())
    }

    // Shared prescription fields for Dropdown / Custom modes
    var customName by remember { mutableStateOf("") }
    var setsInput by remember { mutableStateOf("3") }
    var repsInput by remember { mutableStateOf("10") }
    var restInput by remember { mutableStateOf("90") }
    var weightInput by remember { mutableStateOf("60") }
    var notesInput by remember { mutableStateOf("") }
    var isBodyweight by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        textContentColor = colors.secondaryText,
        shape = MaterialTheme.shapes.large,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("SELECT EXERCISES", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "${day.title.uppercase()}  ·  ANATOMICAL SELECTION",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.accent,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Mode Switcher: VISUAL | DROPDOWN | CUSTOM
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.secondarySurface)
                        .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        ExercisePickerMode.VISUAL_CARDS to "CARDS",
                        ExercisePickerMode.DROPDOWN to "DROPDOWN",
                        ExercisePickerMode.CUSTOM to "CUSTOM",
                    ).forEach { (modeItem, label) ->
                        val active = pickerMode == modeItem
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) colors.accent else colors.secondarySurface)
                                .clickable { pickerMode = modeItem }
                                .testTag("plan_picker_mode_${modeItem.name.lowercase()}"),
                        ) {
                            Text(
                                text = label,
                                style = TrainingMonoStyles.microCaption,
                                color = if (active) colors.onAccent else colors.secondaryText,
                            )
                        }
                    }
                }

                // Anatomical muscle group filter bar (prioritizes day's assigned muscles first)
                val orderedMuscles = remember(day.muscleGroups, availableMuscles) {
                    val assigned = day.muscleGroups.map { it.uppercase() }
                    (assigned + availableMuscles).distinct()
                }
                Text(
                    text = "ANATOMICAL MUSCLE GROUP",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    orderedMuscles.forEach { mg ->
                        val selected = selectedMuscle.equals(mg, ignoreCase = true)
                        Surface(
                            color = if (selected) colors.accent else colors.secondarySurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (selected) colors.accent else colors.divider),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedMuscle = mg }
                                .testTag("picker_muscle_$mg"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = mg,
                                    style = TrainingMonoStyles.microCaption,
                                    color = if (selected) colors.onAccent else colors.primaryText,
                                )
                            }
                        }
                    }
                }

                when (pickerMode) {
                    ExercisePickerMode.VISUAL_CARDS -> {
                        Text(
                            text = "TAP CARDS TO MULTI-SELECT (${multiSelectedIds.size} SELECTED)",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            exercisesForMuscle.forEach { ex ->
                                val isChecked = ex.id in multiSelectedIds
                                Surface(
                                    color = if (isChecked) colors.accentSubtle else colors.secondarySurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isChecked) colors.accent else colors.divider,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            multiSelectedIds = if (isChecked) {
                                                multiSelectedIds - ex.id
                                            } else {
                                                multiSelectedIds + ex.id
                                            }
                                        }
                                        .testTag("visual_picker_card_${ex.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(1.dp, colors.divider, RoundedCornerShape(10.dp)),
                                        ) {
                                            AnatomicalExerciseAnimationCanvas(
                                                pose = ex.animationPose,
                                                exerciseName = ex.name,
                                                isPlaying = false,
                                                showPhaseLabel = false,
                                                modifier = Modifier.matchParentSize(),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ex.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${ex.equipment.label} · ${ex.defaultSets}×${ex.defaultReps} · ${ex.defaultRestSeconds}S",
                                                style = TrainingMonoStyles.microCaption,
                                                color = colors.secondaryText,
                                                maxLines = 1,
                                            )
                                        }
                                        if (isChecked) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = colors.accent,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ExercisePickerMode.DROPDOWN -> {
                        Text(
                            text = "EXERCISE DROPDOWN (${exercisesForMuscle.size} AVAILABLE)",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                color = colors.secondarySurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { dropdownExpanded = true }
                                    .testTag("plan_exercise_dropdown_trigger"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = dropdownSelectedExercise?.name ?: "Choose an exercise",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDropDown,
                                        contentDescription = "Open exercise dropdown",
                                        tint = colors.accent,
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { dropdownExpanded = false },
                                modifier = Modifier.background(colors.elevatedSurface),
                            ) {
                                exercisesForMuscle.forEach { ex ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(ex.name, color = colors.primaryText)
                                                Text(
                                                    "${ex.equipment.label} · ${ex.movementType.label}",
                                                    style = TrainingMonoStyles.microCaption,
                                                    color = colors.mutedText,
                                                )
                                            }
                                        },
                                        onClick = {
                                            dropdownSelectedExercise = ex
                                            setsInput = ex.defaultSets.toString()
                                            repsInput = ex.defaultReps.toString()
                                            restInput = ex.defaultRestSeconds.toString()
                                            isBodyweight = ex.loadType != ExerciseLoadType.EXTERNAL_WEIGHT
                                            weightInput = ex.defaultWeightKg?.let { formatWeightTrimmed(it) } ?: ""
                                            dropdownExpanded = false
                                        },
                                        modifier = Modifier.testTag("dropdown_exercise_${ex.id}"),
                                    )
                                }
                            }
                        }

                        PrescriptionInputsBlock(
                            setsInput = setsInput,
                            onSetsChange = { setsInput = it },
                            repsInput = repsInput,
                            onRepsChange = { repsInput = it },
                            restInput = restInput,
                            onRestChange = { restInput = it },
                            weightInput = weightInput,
                            onWeightChange = { weightInput = it },
                            notesInput = notesInput,
                            onNotesChange = { notesInput = it },
                            isBodyweight = isBodyweight,
                            onBodyweightChange = { isBodyweight = it },
                            preferredUnit = preferredUnit,
                        )
                    }

                    ExercisePickerMode.CUSTOM -> {
                        OutlinedTextField(
                            value = customName,
                            onValueChange = { customName = it },
                            label = { Text("CUSTOM EXERCISE NAME") },
                            placeholder = { Text("e.g. Pendlay Row") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_exercise_name_input"),
                        )
                        PrescriptionInputsBlock(
                            setsInput = setsInput,
                            onSetsChange = { setsInput = it },
                            repsInput = repsInput,
                            onRepsChange = { repsInput = it },
                            restInput = restInput,
                            onRestChange = { restInput = it },
                            weightInput = weightInput,
                            onWeightChange = { weightInput = it },
                            notesInput = notesInput,
                            onNotesChange = { notesInput = it },
                            isBodyweight = isBodyweight,
                            onBodyweightChange = { isBodyweight = it },
                            preferredUnit = preferredUnit,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when (pickerMode) {
                        ExercisePickerMode.VISUAL_CARDS -> {
                            val chosen = catalogExercises.filter { it.id in multiSelectedIds }
                            if (chosen.isNotEmpty()) {
                                onAddMultipleFromCatalog(chosen)
                            }
                        }
                        ExercisePickerMode.DROPDOWN -> {
                            val ex = dropdownSelectedExercise ?: return@TextButton
                            val sets = setsInput.toIntOrNull()?.coerceIn(1, 12) ?: ex.defaultSets
                            val reps = repsInput.toIntOrNull()?.coerceIn(1, 100) ?: ex.defaultReps
                            val rest = restInput.toIntOrNull()?.coerceIn(15, 600) ?: ex.defaultRestSeconds
                            val loadType = if (isBodyweight) ExerciseLoadType.BODYWEIGHT else ExerciseLoadType.EXTERNAL_WEIGHT
                            val weight = if (isBodyweight) null else weightInput.toDoubleOrNull()
                            onAdd(ex.name, ex.primaryGroup, sets, reps, rest, loadType, weight, ex.id, notesInput)
                        }
                        ExercisePickerMode.CUSTOM -> {
                            val sets = setsInput.toIntOrNull()?.coerceIn(1, 12) ?: 3
                            val reps = repsInput.toIntOrNull()?.coerceIn(1, 100) ?: 10
                            val rest = restInput.toIntOrNull()?.coerceIn(15, 600) ?: 90
                            val loadType = if (isBodyweight) ExerciseLoadType.BODYWEIGHT else ExerciseLoadType.EXTERNAL_WEIGHT
                            val weight = if (isBodyweight) null else weightInput.toDoubleOrNull()
                            onAdd(
                                customName.ifBlank { "Custom Exercise" },
                                selectedMuscle,
                                sets,
                                reps,
                                rest,
                                loadType,
                                weight,
                                null,
                                notesInput,
                            )
                        }
                    }
                },
                enabled = pickerMode != ExercisePickerMode.VISUAL_CARDS || multiSelectedIds.isNotEmpty(),
                modifier = Modifier.testTag("add_exercise_confirm_button"),
            ) {
                val label = when (pickerMode) {
                    ExercisePickerMode.VISUAL_CARDS -> "ADD (${multiSelectedIds.size})"
                    ExercisePickerMode.DROPDOWN -> "ADD SELECTED"
                    ExercisePickerMode.CUSTOM -> "ADD CUSTOM"
                }
                Text(label, style = MaterialTheme.typography.labelLarge, color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", style = MaterialTheme.typography.labelLarge, color = colors.secondaryText)
            }
        },
    )
}

@Composable
private fun PrescriptionInputsBlock(
    setsInput: String,
    onSetsChange: (String) -> Unit,
    repsInput: String,
    onRepsChange: (String) -> Unit,
    restInput: String,
    onRestChange: (String) -> Unit,
    weightInput: String,
    onWeightChange: (String) -> Unit,
    notesInput: String,
    onNotesChange: (String) -> Unit,
    isBodyweight: Boolean,
    onBodyweightChange: (Boolean) -> Unit,
    preferredUnit: WeightUnit,
) {
    val colors = TrainingTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = setsInput,
                onValueChange = { onSetsChange(it.filter(Char::isDigit)) },
                label = { Text("SETS") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = repsInput,
                onValueChange = { onRepsChange(it.filter(Char::isDigit)) },
                label = { Text("REPS") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = restInput,
                onValueChange = { onRestChange(it.filter(Char::isDigit)) },
                label = { Text("REST(S)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("BODYWEIGHT ONLY", style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
            Switch(
                checked = isBodyweight,
                onCheckedChange = onBodyweightChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accent,
                ),
            )
        }
        if (!isBodyweight) {
            OutlinedTextField(
                value = weightInput,
                onValueChange = onWeightChange,
                label = { Text("TARGET LOAD (${preferredUnit.label})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedTextField(
            value = notesInput,
            onValueChange = { onNotesChange(it.take(200)) },
            label = { Text("COACHING NOTES (OPTIONAL)") },
            placeholder = { Text("e.g. 2-sec pause at bottom") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun EditExercisePrescriptionDialog(
    exercise: PlannedExercise,
    onDismiss: () -> Unit,
    onSave: (sets: Int, reps: Int, weight: Double?, restSeconds: Int, notes: String) -> Unit,
) {
    val colors = TrainingTheme.colors
    var setsInput by remember(exercise.id) { mutableStateOf(exercise.targetSets.toString()) }
    var repsInput by remember(exercise.id) { mutableStateOf(exercise.targetReps.toString()) }
    var restInput by remember(exercise.id) { mutableStateOf(exercise.restSeconds.toString()) }
    var weightInput by remember(exercise.id) {
        mutableStateOf(exercise.defaultWeight?.let { formatWeightTrimmed(it) } ?: "")
    }
    var notesInput by remember(exercise.id) { mutableStateOf(exercise.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        title = {
            Column {
                Text("EDIT PRESCRIPTION", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
                Text(exercise.name.uppercase(), style = TrainingMonoStyles.microCaption, color = colors.accent)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = setsInput,
                        onValueChange = { setsInput = it.filter(Char::isDigit) },
                        label = { Text("SETS") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = repsInput,
                        onValueChange = { repsInput = it.filter(Char::isDigit) },
                        label = { Text("REPS") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = restInput,
                        onValueChange = { restInput = it.filter(Char::isDigit) },
                        label = { Text("REST(S)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (exercise.loadType == ExerciseLoadType.EXTERNAL_WEIGHT) {
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        label = { Text("TARGET LOAD (${exercise.weightUnit.label})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it.take(200) },
                    label = { Text("NOTES (OPTIONAL)") },
                    placeholder = { Text("Tempo, grip width, cues...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_exercise_notes_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        setsInput.toIntOrNull()?.coerceIn(1, 12) ?: exercise.targetSets,
                        repsInput.toIntOrNull()?.coerceIn(1, 100) ?: exercise.targetReps,
                        weightInput.toDoubleOrNull(),
                        restInput.toIntOrNull()?.coerceIn(15, 600) ?: exercise.restSeconds,
                        notesInput,
                    )
                },
                modifier = Modifier.testTag("save_exercise_prescription_button"),
            ) {
                Text("SAVE", color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = colors.secondaryText)
            }
        },
    )
}

@Composable
internal fun PlanReviewDialog(
    plan: WorkoutPlan,
    onDismiss: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val dayShort = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
    val incompleteCount = plan.incompleteTrainingDayCount
    val totalExercises = plan.days.sumOf { it.exercises.size }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        title = {
            Column {
                Text("PLAN REVIEW", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
                Text(plan.name, style = TrainingMonoStyles.microCaption, color = colors.accent)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (incompleteCount > 0) {
                    Surface(
                        color = colors.warningSubtle,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = colors.warning,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "$incompleteCount training day(s) have 0 exercises. Add exercises or switch them to Rest Days.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primaryText,
                            )
                        }
                    }
                } else {
                    Surface(
                        color = colors.accentSubtle,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "ALL TRAINING DAYS COMPLETE · $totalExercises TOTAL EXERCISES",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                plan.days.forEach { day ->
                    val dow = dayShort.getOrElse(day.dayOfWeek - 1) { "D${day.dayOfWeek}" }
                    Surface(
                        color = colors.secondarySurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (day.isIncompleteTrainingDay) colors.warning.copy(alpha = 0.6f) else colors.divider,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$dow · ${day.title}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when {
                                        day.isRestDay -> "REST / RECOVERY"
                                        day.muscleGroups.isEmpty() -> "NO MUSCLES ASSIGNED"
                                        else -> day.muscleGroups.joinToString(", ")
                                    },
                                    style = TrainingMonoStyles.microCaption,
                                    color = if (day.isIncompleteTrainingDay) colors.warning else colors.mutedText,
                                )
                            }
                            EditorialStatusTag(
                                label = when {
                                    day.isRestDay -> "REST"
                                    day.isIncompleteTrainingDay -> "0 EX"
                                    else -> "${day.exercises.size} EX"
                                },
                                containerColor = when {
                                    day.isIncompleteTrainingDay -> colors.warningSubtle
                                    day.isRestDay -> colors.elevatedSurface
                                    else -> colors.accentSubtle
                                },
                                contentColor = when {
                                    day.isIncompleteTrainingDay -> colors.warning
                                    day.isRestDay -> colors.mutedText
                                    else -> colors.accent
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("plan_review_done_button"),
            ) {
                Text("DONE", color = colors.accent)
            }
        },
    )
}

@Composable
internal fun DuplicateDayDialog(
    sourceDay: WorkoutDayPlan,
    allDays: List<WorkoutDayPlan>,
    onDismiss: () -> Unit,
    onDuplicateTo: (targetDay: WorkoutDayPlan) -> Unit,
) {
    val colors = TrainingTheme.colors
    val dayShort = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
    val targets = allDays.filter { it.id != sourceDay.id }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        title = {
            Text("DUPLICATE ${sourceDay.title}", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Choose a destination day to copy muscles and all ${sourceDay.exercises.size} exercises into:",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
                targets.forEach { target ->
                    val label = dayShort.getOrElse(target.dayOfWeek - 1) { "DAY ${target.dayOfWeek}" }
                    Surface(
                        color = colors.secondarySurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onDuplicateTo(target) }
                            .testTag("duplicate_target_day_${target.dayOfWeek}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "$label  ·  ${target.title}",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primaryText,
                            )
                            Text(
                                text = "COPY HERE",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.accent,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = colors.secondaryText)
            }
        },
    )
}

@Composable
internal fun CreateNewPlanDialog(
    onDismiss: () -> Unit,
    onCreateFromScratch: (planName: String) -> Unit,
    onCreateFromTemplate: (planName: String, template: TrainingRepository.PlanTemplate) -> Unit,
) {
    val colors = TrainingTheme.colors
    var planName by remember { mutableStateOf("") }
    var buildFromScratch by remember { mutableStateOf(true) }
    var selectedTemplate by remember { mutableStateOf(TrainingRepository.PlanTemplate.ATHLETIC_5) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        title = {
            Text("NEW WORKOUT PLAN", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = planName,
                    onValueChange = { planName = it },
                    label = { Text("PLAN NAME") },
                    placeholder = { Text("e.g. SPRING HYPERTROPHY") },
                    singleLine = true,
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

                Text(
                    text = "START MODE",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (buildFromScratch) colors.accentSubtle else colors.secondarySurface)
                        .border(
                            1.dp,
                            if (buildFromScratch) colors.accent else colors.divider,
                            RoundedCornerShape(12.dp),
                        )
                        .clickable { buildFromScratch = true }
                        .padding(12.dp)
                        .testTag("modal_plan_option_scratch"),
                ) {
                    Column {
                        Text(
                            text = "BUILD FROM SCRATCH",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (buildFromScratch) colors.accent else colors.primaryText,
                        )
                        Text(
                            text = "Blank 7-day schedule — assign anatomical muscles & pick exercises via cards or dropdown.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                    }
                }

                TrainingRepository.PlanTemplate.entries.forEach { template ->
                    val selected = !buildFromScratch && selectedTemplate == template
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.accentSubtle else colors.secondarySurface)
                            .border(
                                1.dp,
                                if (selected) colors.accent else colors.divider,
                                RoundedCornerShape(12.dp),
                            )
                            .clickable {
                                buildFromScratch = false
                                selectedTemplate = template
                            }
                            .padding(12.dp)
                            .testTag("modal_plan_option_${template.name}"),
                    ) {
                        Column {
                            Text(
                                text = template.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) colors.accent else colors.primaryText,
                            )
                            Text(
                                text = template.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (buildFromScratch) {
                        onCreateFromScratch(planName.ifBlank { "CUSTOM ANATOMICAL SPLIT" })
                    } else {
                        onCreateFromTemplate(planName.ifBlank { selectedTemplate.label }, selectedTemplate)
                    }
                },
                modifier = Modifier.testTag("modal_confirm_create_plan_button"),
            ) {
                Text("CREATE PLAN", color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = colors.secondaryText)
            }
        },
    )
}
