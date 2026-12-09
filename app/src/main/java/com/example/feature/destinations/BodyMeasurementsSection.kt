package com.example.feature.destinations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingTactileIconButton
import com.example.core.designsystem.pressableScale
import com.example.data.local.WeightUnit
import com.example.domain.model.BodyMeasurementRecord
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import java.util.Locale
import kotlin.math.abs

private const val KG_TO_LB = 2.20462262

/**
 * Local-first Bodyweight & Body Measurements Tracker displayed in Progress.
 * Persists strictly to local Room SQLite (`body_measurements`) with zero cloud dependency.
 */
@Composable
fun BodyMeasurementsSection(
    measurements: List<BodyMeasurementRecord>,
    preferredUnit: WeightUnit,
    onLogMeasurement: (
        weightKg: Double?,
        heightCm: Double?,
        bodyFatPercent: Double?,
        waistCm: Double?,
        chestCm: Double?,
        armsCm: Double?,
        notes: String,
    ) -> Unit,
    onDeleteMeasurement: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    var showLogDialog by remember { mutableStateOf(false) }
    var showHistoryLedger by remember { mutableStateOf(false) }

    val latest = measurements.firstOrNull()
    val earliest = measurements.lastOrNull()?.takeIf { measurements.size > 1 }
    val latestRecordedHeight = remember(measurements) {
        measurements.firstNotNullOfOrNull { it.heightCm }
    }
    val weightSeries = remember(measurements) {
        measurements
            .filter { it.weightKg != null }
            .sortedBy { it.recordedDate }
            .takeLast(16)
    }

    if (showLogDialog) {
        LogBodyMeasurementDialog(
            preferredUnit = preferredUnit,
            latest = latest,
            latestRecordedHeight = latestRecordedHeight,
            onDismiss = { showLogDialog = false },
            onSave = { weightKg, heightCm, bf, waist, chest, arms, notes ->
                showLogDialog = false
                onLogMeasurement(weightKg, heightCm, bf, waist, chest, arms, notes)
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_body_tracker_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorialSectionHeader(
                eyebrow = "BODY & MEASUREMENTS",
                modifier = Modifier.weight(1f),
            )
            val addInteraction = remember { MutableInteractionSource() }
            Surface(
                color = colors.accentSubtle,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .defaultMinSize(minHeight = 38.dp)
                    .pressableScale(addInteraction, pressedScale = 0.92f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = addInteraction,
                        indication = LocalIndication.current,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showLogDialog = true
                        },
                    )
                    .testTag("body_log_measurement_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Log body measurement",
                        tint = colors.accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "LOG CHECK-IN",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.accent,
                    )
                }
            }
        }

        Surface(
            color = colors.secondarySurface.copy(alpha = 0.80f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.68f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("progress_body_tracker_card"),
        ) {
            if (latest == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MonitorWeight,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "NO BODY CHECK-INS YET",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText,
                        )
                    }
                    Text(
                        text = "Track morning bodyweight, body fat %, waist, chest, and arms alongside your lifts. Everything stays private on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Primary KPI Row: Bodyweight + Body Fat %
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val latestWeightDisplay = latest.weightKg?.let { kg ->
                            val value = if (preferredUnit == WeightUnit.LB) kg * KG_TO_LB else kg
                            "${String.format(Locale.US, "%.1f", value)} ${preferredUnit.label}"
                        } ?: "—"
                        val weightDeltaLabel = remember(latest, earliest, preferredUnit) {
                            val curr = latest.weightKg
                            val base = earliest?.weightKg
                            if (curr != null && base != null) {
                                val diff = if (preferredUnit == WeightUnit.LB) (curr - base) * KG_TO_LB else (curr - base)
                                val sign = if (diff > 0.05) "+" else ""
                                "$sign${String.format(Locale.US, "%.1f", diff)} ${preferredUnit.label}"
                            } else {
                                null
                            }
                        }

                        BodyMetricTile(
                            label = "BODYWEIGHT",
                            value = latestWeightDisplay,
                            delta = weightDeltaLabel,
                            modifier = Modifier.weight(1f),
                        )

                        val latestBfDisplay = latest.bodyFatPercent?.let {
                            "${String.format(Locale.US, "%.1f", it)}%"
                        } ?: "—"
                        val bfDeltaLabel = remember(latest, earliest) {
                            val curr = latest.bodyFatPercent
                            val base = earliest?.bodyFatPercent
                            if (curr != null && base != null) {
                                val diff = curr - base
                                val sign = if (diff > 0.05) "+" else ""
                                "$sign${String.format(Locale.US, "%.1f", diff)}%"
                            } else {
                                null
                            }
                        }
                        BodyMetricTile(
                            label = "BODY FAT",
                            value = latestBfDisplay,
                            delta = bfDeltaLabel,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Tape & Stature Telemetry Strip (Height / Waist / Chest / Arms — strictly informational, zero BMI)
                    val tapeItems = listOfNotNull(
                        latestRecordedHeight?.let { "HEIGHT" to "${String.format(Locale.US, "%.0f", it)} CM" },
                        latest.waistCm?.let { "WAIST" to "${String.format(Locale.US, "%.1f", it)} CM" },
                        latest.chestCm?.let { "CHEST" to "${String.format(Locale.US, "%.1f", it)} CM" },
                        latest.armsCm?.let { "ARMS" to "${String.format(Locale.US, "%.1f", it)} CM" },
                    )
                    if (tapeItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.elevatedSurface.copy(alpha = 0.72f))
                                .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            tapeItems.forEach { (label, value) ->
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text(
                                        text = label,
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.mutedText,
                                    )
                                    Text(
                                        text = value,
                                        style = TrainingMonoStyles.telemetrySmall,
                                        color = colors.primaryText,
                                    )
                                }
                            }
                        }
                    }

                    // Bodyweight Trend Sparkline Chart (or honest insufficient-data state)
                    if (weightSeries.size >= 2) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "WEIGHT TREND (${weightSeries.size} CHECK-INS)",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                                Text(
                                    text = "LATEST ${latest.recordedDate.fullEditorialDate().uppercase()}",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.secondaryText,
                                )
                            }
                            BodyweightTrendChart(
                                entries = weightSeries,
                                preferredUnit = preferredUnit,
                                accentColor = colors.accent,
                                gridColor = colors.divider,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.elevatedSurface.copy(alpha = 0.52f))
                                    .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    } else if (weightSeries.size == 1) {
                        Text(
                            text = "Log one more bodyweight check-in to unlock your trend chart.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                        )
                    }

                    // Collapsible Check-In History Ledger
                    EditorialDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showHistoryLedger = !showHistoryLedger
                            }
                            .padding(vertical = 4.dp)
                            .testTag("body_toggle_history_button"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (showHistoryLedger) {
                                "HIDE CHECK-IN LEDGER (${measurements.size})"
                            } else {
                                "VIEW CHECK-IN LEDGER (${measurements.size})"
                            },
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                        Icon(
                            imageVector = if (showHistoryLedger) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (showHistoryLedger) "Collapse history" else "Expand history",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    if (showHistoryLedger) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            measurements.take(10).forEach { entry ->
                                val weightStr = entry.weightKg?.let { kg ->
                                    val v = if (preferredUnit == WeightUnit.LB) kg * KG_TO_LB else kg
                                    "${String.format(Locale.US, "%.1f", v)} ${preferredUnit.label}"
                                }
                                val details = listOfNotNull(
                                    weightStr,
                                    entry.heightCm?.let { "${String.format(Locale.US, "%.0f", it)} CM" },
                                    entry.bodyFatPercent?.let { "${String.format(Locale.US, "%.1f", it)}% BF" },
                                    entry.waistCm?.let { "W ${String.format(Locale.US, "%.1f", it)}" },
                                    entry.chestCm?.let { "C ${String.format(Locale.US, "%.1f", it)}" },
                                    entry.armsCm?.let { "A ${String.format(Locale.US, "%.1f", it)}" },
                                ).joinToString("  ·  ")

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.elevatedSurface.copy(alpha = 0.65f))
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                        .testTag("body_entry_row_${entry.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = entry.recordedDate.fullEditorialDate().uppercase(),
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.mutedText,
                                        )
                                        Text(
                                            text = details.ifBlank { "Check-in logged" },
                                            style = TrainingMonoStyles.telemetrySmall,
                                            color = colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (entry.notes.isNotBlank()) {
                                            Text(
                                                text = entry.notes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TrainingTactileIconButton(
                                        icon = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete check-in",
                                        containerColor = Color.Transparent,
                                        iconTint = colors.mutedText,
                                        pressedTint = colors.warning,
                                        buttonSize = 36.dp,
                                        iconSize = 18.dp,
                                        showBorder = false,
                                        onClick = { onDeleteMeasurement(entry.id) },
                                        modifier = Modifier.testTag("body_delete_entry_${entry.id}"),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BodyMetricTile(
    label: String,
    value: String,
    delta: String?,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.elevatedSurface.copy(alpha = 0.72f))
            .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = colors.mutedText,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (delta != null) {
            EditorialStatusTag(
                label = delta,
                containerColor = colors.accentSubtle,
                contentColor = colors.accent,
            )
        }
    }
}

@Composable
private fun BodyweightTrendChart(
    entries: List<BodyMeasurementRecord>,
    preferredUnit: WeightUnit,
    accentColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier,
) {
    val values = remember(entries, preferredUnit) {
        entries.mapNotNull { rec ->
            rec.weightKg?.let { kg -> if (preferredUnit == WeightUnit.LB) kg * KG_TO_LB else kg }
        }
    }
    if (values.size < 2) return
    val minVal = values.min()
    val maxVal = values.max()
    val range = (maxVal - minVal).takeIf { abs(it) > 0.05 } ?: 2.0
    val padLow = minVal - range * 0.18
    val padHigh = maxVal + range * 0.18

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val padTop = 10.dp.toPx()
            val padBottom = 14.dp.toPx()
            val usableH = (h - padTop - padBottom).coerceAtLeast(10f)

            // Subtle horizontal reference guides
            for (i in 0..2) {
                val y = padTop + usableH * (i / 2f)
                drawLine(
                    color = gridColor.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val stepX = if (values.size > 1) w / (values.size - 1) else w
            val points = values.mapIndexed { idx, v ->
                val x = idx * stepX
                val norm = ((v - padLow) / (padHigh - padLow)).toFloat().coerceIn(0f, 1f)
                val y = padTop + usableH * (1f - norm)
                Offset(x, y)
            }

            val linePath = Path().apply {
                points.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, h)
                lineTo(points.first().x, h)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.28f),
                        accentColor.copy(alpha = 0.02f),
                    ),
                    startY = padTop,
                    endY = h,
                ),
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(
                    width = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            points.forEachIndexed { idx, pt ->
                val isLast = idx == points.lastIndex
                drawCircle(
                    color = accentColor.copy(alpha = if (isLast) 0.28f else 0.14f),
                    radius = if (isLast) 6.dp.toPx() else 4.dp.toPx(),
                    center = pt,
                )
                drawCircle(
                    color = accentColor,
                    radius = if (isLast) 3.2.dp.toPx() else 2.2.dp.toPx(),
                    center = pt,
                )
            }
        }

        // Min / Max edge labels
        Text(
            text = "${String.format(Locale.US, "%.1f", maxVal)} ${preferredUnit.label}",
            style = TrainingMonoStyles.microCaption,
            color = TrainingTheme.colors.mutedText,
            modifier = Modifier.align(Alignment.TopEnd),
        )
        Text(
            text = "${String.format(Locale.US, "%.1f", minVal)} ${preferredUnit.label}",
            style = TrainingMonoStyles.microCaption,
            color = TrainingTheme.colors.mutedText,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

@Composable
private fun LogBodyMeasurementDialog(
    preferredUnit: WeightUnit,
    latest: BodyMeasurementRecord?,
    latestRecordedHeight: Double?,
    onDismiss: () -> Unit,
    onSave: (
        weightKg: Double?,
        heightCm: Double?,
        bodyFatPercent: Double?,
        waistCm: Double?,
        chestCm: Double?,
        armsCm: Double?,
        notes: String,
    ) -> Unit,
) {
    val colors = TrainingTheme.colors
    var weightText by remember {
        val prefill = latest?.weightKg?.let { kg ->
            val v = if (preferredUnit == WeightUnit.LB) kg * KG_TO_LB else kg
            String.format(Locale.US, "%.1f", v)
        } ?: ""
        mutableStateOf(prefill)
    }
    var heightText by remember {
        mutableStateOf(latestRecordedHeight?.let { String.format(Locale.US, "%.0f", it) } ?: "")
    }
    var bodyFatText by remember {
        mutableStateOf(latest?.bodyFatPercent?.let { String.format(Locale.US, "%.1f", it) } ?: "")
    }
    var waistText by remember {
        mutableStateOf(latest?.waistCm?.let { String.format(Locale.US, "%.1f", it) } ?: "")
    }
    var chestText by remember {
        mutableStateOf(latest?.chestCm?.let { String.format(Locale.US, "%.1f", it) } ?: "")
    }
    var armsText by remember {
        mutableStateOf(latest?.armsCm?.let { String.format(Locale.US, "%.1f", it) } ?: "")
    }
    var notesText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        modifier = Modifier.testTag("body_measurement_dialog"),
        title = {
            Column {
                Text(
                    text = "LOG BODY CHECK-IN",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.primaryText,
                )
                Text(
                    text = "OPTIONAL · SAVED LOCALLY · NO BMI SCORING",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.accent,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it; validationError = null },
                        label = { Text("Weight (${preferredUnit.label})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("body_weight_input"),
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it; validationError = null },
                        label = { Text("Height (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("body_height_input"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bodyFatText,
                        onValueChange = { bodyFatText = it; validationError = null },
                        label = { Text("Body Fat %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("body_fat_input"),
                    )
                    OutlinedTextField(
                        value = waistText,
                        onValueChange = { waistText = it; validationError = null },
                        label = { Text("Waist (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("body_waist_input"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = chestText,
                        onValueChange = { chestText = it; validationError = null },
                        label = { Text("Chest (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("body_chest_input"),
                    )
                    OutlinedTextField(
                        value = armsText,
                        onValueChange = { armsText = it; validationError = null },
                        label = { Text("Arms (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("body_arms_input"),
                    )
                }
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("body_notes_input"),
                )
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.warning,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val rawWeight = weightText.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                    val weightKg = rawWeight?.let {
                        if (preferredUnit == WeightUnit.LB) it / KG_TO_LB else it
                    }
                    val heightCm = heightText.trim().toDoubleOrNull()?.takeIf { it in 80.0..260.0 }
                    val bf = bodyFatText.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                    val waist = waistText.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                    val chest = chestText.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                    val arms = armsText.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                    if (weightKg == null && heightCm == null && bf == null && waist == null && chest == null && arms == null) {
                        validationError = "Enter at least one measurement to save."
                        return@TextButton
                    }
                    onSave(weightKg, heightCm, bf, waist, chest, arms, notesText.trim())
                },
                modifier = Modifier.testTag("body_save_measurement_button"),
            ) {
                Text("SAVE CHECK-IN", style = MaterialTheme.typography.labelLarge, color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = colors.secondaryText)
            }
        },
    )
}
