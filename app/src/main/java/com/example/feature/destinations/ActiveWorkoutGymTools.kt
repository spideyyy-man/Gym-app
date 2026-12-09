package com.example.feature.destinations

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.pressableScale
import com.example.data.local.SetType
import com.example.data.local.WeightUnit
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Triggers a crisp double-pulse haptic burst and optional audio chime when the rest timer finishes.
 * Fully wrapped in runCatching so it degrades cleanly on emulators, muted devices, or JVM tests.
 */
fun triggerRestCompleteAlert(
    context: Context,
    playSound: Boolean,
) {
    runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator != null && vibrator.hasVibrator()) {
            val timings = longArrayOf(0L, 140L, 90L, 210L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amplitudes = intArrayOf(0, 210, 0, 255)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        }
    }

    if (playSound) {
        CoroutineScope(Dispatchers.Default).launch {
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 84)
                try {
                    tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 320)
                    delay(420L)
                } finally {
                    tone.release()
                }
            }
        }
    }
}

data class PlateLoadResult(
    val barWeight: Double,
    val platesPerSide: List<Double>,
    val achievedTotal: Double,
    val remainderPerSide: Double,
) {
    fun compactPerSideLabel(unit: WeightUnit): String {
        if (platesPerSide.isEmpty()) return "BAR ONLY (${formatWeightTrimmed(barWeight)} ${unit.label})"
        val grouped = platesPerSide.groupingBy { it }.eachCount()
        val parts = grouped.entries.map { (plate, count) ->
            val pText = formatWeightTrimmed(plate)
            if (count > 1) "${count}×$pText" else pText
        }
        return "${parts.joinToString(" + ")} ${unit.label}/SIDE"
    }
}

fun defaultBarWeightFor(unit: WeightUnit): Double =
    if (unit == WeightUnit.KG) 20.0 else 45.0

fun standardPlatesFor(unit: WeightUnit): List<Double> =
    if (unit == WeightUnit.KG) {
        listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    } else {
        listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)
    }

fun computePlatesPerSide(
    totalWeight: Double,
    unit: WeightUnit,
    barWeight: Double = defaultBarWeightFor(unit),
): PlateLoadResult {
    val available = standardPlatesFor(unit)
    if (totalWeight <= barWeight) {
        return PlateLoadResult(
            barWeight = barWeight,
            platesPerSide = emptyList(),
            achievedTotal = barWeight,
            remainderPerSide = 0.0,
        )
    }
    var remainingPerSide = (totalWeight - barWeight) / 2.0
    val chosen = mutableListOf<Double>()
    for (plate in available) {
        while (remainingPerSide + 0.001 >= plate) {
            chosen += plate
            remainingPerSide -= plate
        }
    }
    val achieved = barWeight + chosen.sum() * 2.0
    return PlateLoadResult(
        barWeight = barWeight,
        platesPerSide = chosen,
        achievedTotal = (achieved * 100.0).roundToInt() / 100.0,
        remainderPerSide = if (abs(remainingPerSide) < 0.01) 0.0 else remainingPerSide,
    )
}

/**
 * Interactive IPF-style Barbell Plate Calculator modal with live Canvas barbell sleeve visual.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BarbellPlateCalculatorDialog(
    initialWeight: Double,
    unit: WeightUnit,
    onApplyWeight: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    val barOptions = if (unit == WeightUnit.KG) listOf(20.0, 15.0, 10.0) else listOf(45.0, 35.0, 25.0)
    var barWeight by remember(unit) { mutableDoubleStateOf(defaultBarWeightFor(unit)) }
    var platesPerSide by remember(initialWeight, unit) {
        mutableStateOf(computePlatesPerSide(initialWeight, unit, defaultBarWeightFor(unit)).platesPerSide)
    }

    val totalWeight = barWeight + platesPerSide.sum() * 2.0
    val availablePlates = remember(unit) { standardPlatesFor(unit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        modifier = Modifier.testTag("barbell_plate_calculator_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.FitnessCenter,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = "PLATE CALCULATOR",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.primaryText,
                    )
                    Text(
                        text = "TAP PLATES TO LOAD EACH SIDE",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.secondaryText,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Live total & per-side readout
                Surface(
                    color = colors.secondarySurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL BAR LOAD",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                                Text(
                                    text = "${formatWeightTrimmed(totalWeight)} ${unit.label}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.accent,
                                    modifier = Modifier.testTag("plate_calc_total_label"),
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "PER SIDE",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                                Text(
                                    text = "${formatWeightTrimmed(platesPerSide.sum())} ${unit.label}",
                                    style = TrainingMonoStyles.telemetryLarge,
                                    color = colors.primaryText,
                                )
                            }
                        }

                        // Visual Olympic Barbell Sleeve Canvas
                        BarbellSleeveCanvas(
                            platesPerSide = platesPerSide,
                            unit = unit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp),
                        )

                        Text(
                            text = PlateLoadResult(
                                barWeight = barWeight,
                                platesPerSide = platesPerSide,
                                achievedTotal = totalWeight,
                                remainderPerSide = 0.0,
                            ).compactPerSideLabel(unit),
                            style = TrainingMonoStyles.microCaption,
                            color = colors.secondaryText,
                        )
                    }
                }

                // Bar weight selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "BARBELL",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.mutedText,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        barOptions.forEach { option ->
                            val selected = abs(barWeight - option) < 0.01
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 52.dp, minHeight = 34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) colors.accent else colors.secondarySurface)
                                    .border(
                                        1.dp,
                                        if (selected) colors.accent else colors.divider,
                                        RoundedCornerShape(8.dp),
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        barWeight = option
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "${formatWeightTrimmed(option)} ${unit.label}",
                                    style = TrainingMonoStyles.microCaption,
                                    color = if (selected) colors.onAccent else colors.secondaryText,
                                )
                            }
                        }
                    }
                }

                // Quick add plate chips
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    availablePlates.forEach { plate ->
                        val plateColor = plateVisualColor(plate, unit)
                        Surface(
                            color = colors.secondarySurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, plateColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 62.dp, minHeight = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    platesPerSide = (platesPerSide + plate).sortedDescending()
                                }
                                .testTag("plate_add_${formatWeightTrimmed(plate)}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(plateColor),
                                )
                                Text(
                                    text = "+${formatWeightTrimmed(plate)}",
                                    style = TrainingMonoStyles.telemetrySmall,
                                    color = colors.primaryText,
                                )
                            }
                        }
                    }
                }

                // Undo last plate & Clear controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = colors.secondarySurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = platesPerSide.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (platesPerSide.isNotEmpty()) {
                                    platesPerSide = platesPerSide.dropLast(1)
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Remove last plate",
                                tint = if (platesPerSide.isNotEmpty()) colors.secondaryText else colors.mutedText,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "REMOVE LAST",
                                style = TrainingMonoStyles.microCaption,
                                color = if (platesPerSide.isNotEmpty()) colors.secondaryText else colors.mutedText,
                            )
                        }
                    }
                    Surface(
                        color = colors.secondarySurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = platesPerSide.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                platesPerSide = emptyList()
                            },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "CLEAR",
                                style = TrainingMonoStyles.microCaption,
                                color = if (platesPerSide.isNotEmpty()) colors.warning else colors.mutedText,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onApplyWeight(totalWeight)
                },
                modifier = Modifier.testTag("plate_calc_apply_button"),
            ) {
                Text(
                    text = "USE ${formatWeightTrimmed(totalWeight)} ${unit.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CLOSE", color = colors.secondaryText)
            }
        },
    )
}

@Composable
private fun BarbellSleeveCanvas(
    platesPerSide: List<Double>,
    unit: WeightUnit,
    modifier: Modifier = Modifier,
) {
    val shaftColor = Color(0xFF7A8089)
    val sleeveColor = Color(0xFF9EA5B0)
    val collarColor = Color(0xFFBDC4CF)

    Canvas(modifier = modifier) {
        val centerY = size.height / 2f
        val barThickness = 8.dp.toPx()
        val sleeveThickness = 11.dp.toPx()
        val collarX = size.width * 0.24f

        // Main bar shaft (left)
        drawRoundRect(
            color = shaftColor,
            topLeft = Offset(0f, centerY - barThickness / 2f),
            size = Size(collarX, barThickness),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )

        // Loading sleeve (right)
        drawRoundRect(
            color = sleeveColor,
            topLeft = Offset(collarX, centerY - sleeveThickness / 2f),
            size = Size(size.width - collarX - 6.dp.toPx(), sleeveThickness),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )

        // Collar flange
        val collarWidth = 7.dp.toPx()
        val collarHeight = 22.dp.toPx()
        drawRoundRect(
            color = collarColor,
            topLeft = Offset(collarX - collarWidth / 2f, centerY - collarHeight / 2f),
            size = Size(collarWidth, collarHeight),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )

        // Draw stacked plates along right sleeve
        var cursorX = collarX + collarWidth * 0.7f
        val maxSleeveEnd = size.width - 10.dp.toPx()
        val gapPx = 2.dp.toPx()

        platesPerSide.forEach { plate ->
            val heightFraction = plateHeightFraction(plate, unit)
            val plateHeight = (size.height * heightFraction).coerceIn(20.dp.toPx(), size.height - 4.dp.toPx())
            val plateWidth = plateWidthDp(plate, unit).dp.toPx()
            if (cursorX + plateWidth > maxSleeveEnd) return@forEach

            val plateColor = plateVisualColor(plate, unit)
            drawRoundRect(
                color = plateColor,
                topLeft = Offset(cursorX, centerY - plateHeight / 2f),
                size = Size(plateWidth, plateHeight),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
            // Subtle specular highlight stripe along plate edge
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(cursorX + 1.5.dp.toPx(), centerY - plateHeight / 2f + 3.dp.toPx()),
                size = Size(1.5.dp.toPx(), (plateHeight - 6.dp.toPx()).coerceAtLeast(4f)),
                cornerRadius = CornerRadius(1.dp.toPx()),
            )
            cursorX += plateWidth + gapPx
        }
    }
}

private fun plateVisualColor(plate: Double, unit: WeightUnit): Color =
    if (unit == WeightUnit.KG) {
        when {
            plate >= 25.0 -> Color(0xFFD94A4A) // IPF Red
            plate >= 20.0 -> Color(0xFF3A7BD5) // IPF Blue
            plate >= 15.0 -> Color(0xFFD9A62E) // IPF Yellow
            plate >= 10.0 -> Color(0xFF3E9C66) // IPF Green
            plate >= 5.0 -> Color(0xFFD6DBE2)  // White
            else -> Color(0xFF8B939E)          // Steel fractional
        }
    } else {
        when {
            plate >= 45.0 -> Color(0xFF3A7BD5)
            plate >= 35.0 -> Color(0xFFD9A62E)
            plate >= 25.0 -> Color(0xFF3E9C66)
            plate >= 10.0 -> Color(0xFFD6DBE2)
            else -> Color(0xFF8B939E)
        }
    }

private fun plateHeightFraction(plate: Double, unit: WeightUnit): Float =
    if (unit == WeightUnit.KG) {
        when {
            plate >= 20.0 -> 0.94f
            plate >= 15.0 -> 0.84f
            plate >= 10.0 -> 0.72f
            plate >= 5.0 -> 0.56f
            plate >= 2.5 -> 0.46f
            else -> 0.38f
        }
    } else {
        when {
            plate >= 45.0 -> 0.94f
            plate >= 35.0 -> 0.84f
            plate >= 25.0 -> 0.72f
            plate >= 10.0 -> 0.56f
            else -> 0.44f
        }
    }

private fun plateWidthDp(plate: Double, unit: WeightUnit): Float =
    if (unit == WeightUnit.KG) {
        when {
            plate >= 25.0 -> 12f
            plate >= 20.0 -> 11f
            plate >= 15.0 -> 10f
            plate >= 10.0 -> 9f
            else -> 7f
        }
    } else {
        when {
            plate >= 45.0 -> 12f
            plate >= 35.0 -> 10.5f
            plate >= 25.0 -> 9.5f
            else -> 7.5f
        }
    }

/**
 * Sleek horizontal selector for SetType (Working / Warm-up / Top Set / Drop Set).
 */
@Composable
fun SetTypeSelectorRow(
    selected: SetType,
    onSelect: (SetType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetType.entries.forEach { type ->
            val isSelected = selected == type
            val interaction = remember { MutableInteractionSource() }
            val activeAccent = setTypeAccentColor(type)
            val bg by animateColorAsState(
                targetValue = if (isSelected) activeAccent.copy(alpha = 0.18f) else colors.elevatedSurface,
                animationSpec = TrainingMotion.microTween(reducedMotion),
                label = "set_type_bg_${type.name}",
            )
            val border by animateColorAsState(
                targetValue = if (isSelected) activeAccent else colors.divider,
                animationSpec = TrainingMotion.microTween(reducedMotion),
                label = "set_type_border_${type.name}",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minHeight = 32.dp)
                    .pressableScale(interaction, pressedScale = 0.90f, pressDepthDp = 1.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(type)
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("set_type_chip_${type.name.lowercase()}"),
            ) {
                Text(
                    text = type.label,
                    style = TrainingMonoStyles.microCaption,
                    color = if (isSelected) activeAccent else colors.secondaryText,
                )
            }
        }
    }
}

/**
 * Optional compact RPE effort selector (`—`, `7`, `7.5`, `8`, `8.5`, `9`, `9.5`, `10`).
 */
@Composable
fun RpeQuickSelectorRow(
    selectedRpe: Double?,
    onSelect: (Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    val options: List<Double?> = listOf(null, 7.0, 7.5, 8.0, 8.5, 9.0, 9.5, 10.0)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "RPE",
            style = TrainingMonoStyles.microCaption,
            color = colors.mutedText,
            modifier = Modifier.padding(end = 3.dp),
        )
        options.forEach { value ->
            val isSelected = selectedRpe == value
            val label = value?.let { formatWeightTrimmed(it) } ?: "OFF"
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minWidth = 36.dp, minHeight = 28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isSelected) colors.accentSubtle else colors.elevatedSurface)
                    .border(
                        1.dp,
                        if (isSelected) colors.accent else colors.divider,
                        RoundedCornerShape(7.dp),
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(value)
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = label,
                    style = TrainingMonoStyles.microCaption,
                    color = if (isSelected) colors.accent else colors.secondaryText,
                )
            }
        }
    }
}

@Composable
fun setTypeAccentColor(type: SetType): Color {
    val colors = TrainingTheme.colors
    return when (type) {
        SetType.WORKING -> colors.primaryText
        SetType.WARMUP -> colors.secondaryText
        SetType.TOP_SET -> colors.accent
        SetType.DROP_SET -> colors.warning
    }
}

@Composable
fun SetTypeBadge(
    setType: SetType,
    modifier: Modifier = Modifier,
) {
    if (setType == SetType.WORKING) return
    val tint = setTypeAccentColor(setType)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(0.8.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = setType.shortTag,
            style = TrainingMonoStyles.microCaption,
            color = tint,
        )
    }
}

@Composable
fun RpeBadge(
    rpe: Double,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val tint = if (rpe >= 9.5) colors.warning else colors.secondaryText
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(colors.elevatedSurface)
            .border(0.8.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = "RPE ${formatWeightTrimmed(rpe)}",
            style = TrainingMonoStyles.microCaption,
            color = tint,
        )
    }
}

/**
 * Computes a realistic gym-rack weight drop (~15–20% lighter, snapped to real dumbbell/plate increments).
 * Examples: 12 kg -> 10 kg, 10 kg -> 8 kg, 60 kg -> 50 kg, 25 lb -> 20 lb.
 */
fun suggestDropWeight(previousWeight: Double, unit: WeightUnit): Double {
    if (previousWeight <= 0.0) return if (unit == WeightUnit.LB) 10.0 else 5.0
    return if (unit == WeightUnit.KG) {
        when {
            previousWeight <= 4.0 -> (previousWeight - 1.0).coerceAtLeast(1.0)
            previousWeight <= 16.0 -> (previousWeight - 2.0).coerceAtLeast(2.0)
            previousWeight <= 30.0 -> (((previousWeight * 0.80) / 2.0).roundToInt() * 2.0).coerceAtLeast(2.0)
            else -> (((previousWeight * 0.80) / 2.5).roundToInt() * 2.5).coerceAtLeast(5.0)
        }
    } else {
        when {
            previousWeight <= 30.0 -> (previousWeight - 5.0).coerceAtLeast(5.0)
            else -> (((previousWeight * 0.80) / 5.0).roundToInt() * 5.0).coerceAtLeast(5.0)
        }
    }
}

data class DropStageDraft(
    val weightText: String,
    val repsText: String,
)

/**
 * Inline multi-stage Drop Set builder directly inside the active exercise card.
 * Lets a lifter record e.g. 12 KG × 8 -> 10 KG × 4 (or even triple drops) as one set in a single tap.
 */
@Composable
fun DropSetStagesEditor(
    exerciseIndex: Int,
    mainWeightText: String,
    mainRepsText: String,
    unit: WeightUnit,
    stages: List<DropStageDraft>,
    onUpdateStage: (Int, DropStageDraft) -> Unit,
    onRemoveStage: (Int) -> Unit,
    onAddAnotherDrop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    val mainWeightVal = mainWeightText.toDoubleOrNull()
    val mainRepsVal = mainRepsText.toIntOrNull() ?: 0
    val totalReps = mainRepsVal + stages.sumOf { it.repsText.toIntOrNull() ?: 0 }

    val chainSummary = buildString {
        if (mainWeightVal != null && mainWeightVal > 0.0) {
            append("${formatWeightTrimmed(mainWeightVal)}×$mainRepsVal")
        } else {
            append("$mainRepsVal reps")
        }
        stages.forEach { st ->
            val w = st.weightText.toDoubleOrNull()
            val r = st.repsText.toIntOrNull() ?: 0
            append(" → ")
            if (w != null && w > 0.0) {
                append("${formatWeightTrimmed(w)}×$r")
            } else {
                append("$r reps")
            }
        }
        append(" ${unit.label}  ·  $totalReps REPS")
    }

    Surface(
        color = colors.warning.copy(alpha = 0.09f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("drop_set_editor_$exerciseIndex"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "DROP SET · $chainSummary",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.warning,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            stages.forEachIndexed { stageIdx, stage ->
                DropStageCompactRow(
                    label = "↳ DROP ${stageIdx + 1}",
                    weightText = stage.weightText,
                    repsText = stage.repsText,
                    unit = unit,
                    weightTag = "drop_stage_weight_${exerciseIndex}_$stageIdx",
                    repsTag = "drop_stage_reps_${exerciseIndex}_$stageIdx",
                    removeTag = "drop_stage_remove_${exerciseIndex}_$stageIdx",
                    onWeightChange = { onUpdateStage(stageIdx, stage.copy(weightText = it)) },
                    onRepsChange = { onUpdateStage(stageIdx, stage.copy(repsText = it)) },
                    onRemove = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRemoveStage(stageIdx)
                    },
                )
            }

            if (stages.size < 4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Surface(
                        color = colors.elevatedSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAddAnotherDrop()
                            }
                            .testTag("drop_stage_add_another_$exerciseIndex"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add another weight drop",
                                tint = colors.warning,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "ADD ANOTHER DROP",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.warning,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lightweight inline card inside the completed sets ledger to attach a drop immediately
 * onto the most recently logged set (e.g., already logged S1: 12 KG × 8, now attach 10 KG × 4).
 */
@Composable
fun QuickAttachDropCard(
    exerciseIndex: Int,
    parentSetNumber: Int,
    weightText: String,
    repsText: String,
    unit: WeightUnit,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current

    Surface(
        color = colors.warning.copy(alpha = 0.10f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("quick_attach_drop_card_$exerciseIndex"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "↳ ADD DROP TO SET $parentSetNumber",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.warning,
                )
                Surface(
                    color = colors.warning,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onConfirm()
                        }
                        .testTag("confirm_attach_drop_$exerciseIndex"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Save drop set",
                            tint = colors.onAccent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "SAVE DROP",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.onAccent,
                        )
                    }
                }
            }

            DropStageCompactRow(
                label = "DROP",
                weightText = weightText,
                repsText = repsText,
                unit = unit,
                weightTag = "quick_attach_drop_weight_$exerciseIndex",
                repsTag = "quick_attach_drop_reps_$exerciseIndex",
                removeTag = "cancel_attach_drop_$exerciseIndex",
                onWeightChange = onWeightChange,
                onRepsChange = onRepsChange,
                onRemove = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCancel()
                },
            )
        }
    }
}

@Composable
private fun DropStageCompactRow(
    label: String,
    weightText: String,
    repsText: String,
    unit: WeightUnit,
    weightTag: String,
    repsTag: String,
    removeTag: String,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    val weightStep = if (unit == WeightUnit.LB) 5.0 else if ((weightText.toDoubleOrNull() ?: 10.0) <= 20.0) 1.0 else 2.5

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = colors.warning,
            maxLines = 1,
        )

        // Compact Weight Stepper + Input
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1.15f)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.elevatedSurface)
                .border(1.dp, colors.divider, RoundedCornerShape(8.dp))
                .padding(horizontal = 2.dp, vertical = 2.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val cur = weightText.toDoubleOrNull() ?: 0.0
                        onWeightChange(formatWeightTrimmed((cur - weightStep).coerceAtLeast(0.5)))
                    },
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = "Decrease drop weight",
                    tint = colors.secondaryText,
                    modifier = Modifier.size(14.dp),
                )
            }
            BasicTextField(
                value = weightText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() || it == '.' }
                    if (cleaned.count { it == '.' } <= 1) onWeightChange(cleaned)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                cursorBrush = SolidColor(colors.warning),
                textStyle = TrainingMonoStyles.telemetrySmall.copy(
                    color = colors.primaryText,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag(weightTag),
            )
            Text(
                text = unit.label,
                style = TrainingMonoStyles.microCaption,
                color = colors.mutedText,
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val cur = weightText.toDoubleOrNull() ?: 0.0
                        onWeightChange(formatWeightTrimmed(cur + weightStep))
                    },
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Increase drop weight",
                    tint = colors.secondaryText,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Compact Reps Stepper + Input
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(0.95f)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.elevatedSurface)
                .border(1.dp, colors.divider, RoundedCornerShape(8.dp))
                .padding(horizontal = 2.dp, vertical = 2.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val cur = repsText.toIntOrNull() ?: 1
                        onRepsChange((cur - 1).coerceAtLeast(1).toString())
                    },
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = "Decrease drop reps",
                    tint = colors.secondaryText,
                    modifier = Modifier.size(14.dp),
                )
            }
            BasicTextField(
                value = repsText,
                onValueChange = { raw -> onRepsChange(raw.filter { it.isDigit() }) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(colors.warning),
                textStyle = TrainingMonoStyles.telemetrySmall.copy(
                    color = colors.primaryText,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag(repsTag),
            )
            Text(
                text = "R",
                style = TrainingMonoStyles.microCaption,
                color = colors.mutedText,
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val cur = repsText.toIntOrNull() ?: 0
                        onRepsChange((cur + 1).coerceAtMost(100).toString())
                    },
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Increase drop reps",
                    tint = colors.secondaryText,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.elevatedSurface)
                .clickable(onClick = onRemove)
                .testTag(removeTag),
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove drop stage",
                tint = colors.mutedText,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

