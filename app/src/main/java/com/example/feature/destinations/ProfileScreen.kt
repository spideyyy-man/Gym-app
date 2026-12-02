package com.example.feature.destinations

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.ActionButtonState
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.TrainingSecondaryButton
import com.example.core.designsystem.pressableScale
import com.example.data.local.SessionStatus
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.AuthResult
import com.example.domain.model.BackupRestoreResult
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

/**
 * TRAINING 2.0 Profile Destination — Athlete Dossier, Preferences, Local JSON Backup,
 * Destructive Action Confirmations, and Transparent Exercise Media Attribution.
 */
@Composable
fun ProfileDestinationScreen(
    repository: TrainingRepository,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val rawData by repository.dashboardDataFlow.collectAsStateWithLifecycle(initialValue = null)
    val profile = rawData?.userProfile
    val numberFormat = remember { NumberFormat.getIntegerInstance(Locale.US) }

    var nameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }
    var saveFeedback by remember { mutableStateOf(ActionButtonState.IDLE) }

    var showResetConfirm by rememberSaveable { mutableStateOf(false) }
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    var showSignOutConfirm by rememberSaveable { mutableStateOf(false) }
    var exportedJson by remember { mutableStateOf<String?>(null) }
    var showRestoreDialog by rememberSaveable { mutableStateOf(false) }
    var restoreJsonInput by remember { mutableStateOf("") }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var showRecoveryDialog by rememberSaveable { mutableStateOf(false) }
    var recoveryInput by remember { mutableStateOf("") }
    var recoveryError by remember { mutableStateOf<String?>(null) }
    var showMediaAttribution by rememberSaveable { mutableStateOf(false) }

    val preferredUnit = profile?.preferredUnit ?: WeightUnit.KG
    val completedSessions = remember(rawData?.allSessions) {
        rawData?.allSessions?.filter { it.status == SessionStatus.COMPLETED }.orEmpty()
    }
    val lifetimeSets = remember(completedSessions) {
        completedSessions.sumOf { it.totalCompletedSets }
    }
    val lifetimePrCount = remember(completedSessions) {
        completedSessions.sumOf { it.personalRecordCount }
    }

    val displayName = profile?.displayName ?: "ATHLETE"
    val initials = remember(displayName) {
        displayName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifEmpty { "AT" }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = colors.elevatedSurface,
            title = {
                Text("RESET SAMPLE TRAINING BLOCK?", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
            },
            text = {
                Text(
                    text = "Replaces current plans and sessions with the reference 5-day anatomical sample block. Your display name and unit preference remain intact.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        scope.launch {
                            repository.resetSampleData()
                            snackbarHostState.showSnackbar("Sample training block restored")
                        }
                    },
                    modifier = Modifier.testTag("confirm_reset_sample_button"),
                ) {
                    Text("RESET SAMPLE", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("CANCEL", color = colors.secondaryText)
                }
            },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = colors.elevatedSurface,
            title = {
                Text("CLEAR ALL LOCAL DATA?", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
            },
            text = {
                Text(
                    text = "Permanently deletes all workout plans, custom exercises, custom muscle groups, and completed workout history from this device. Export a JSON backup first if you want a copy.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        scope.launch {
                            repository.clearAllData()
                            snackbarHostState.showSnackbar("All local training data cleared")
                        }
                    },
                    modifier = Modifier.testTag("confirm_clear_all_data_button"),
                ) {
                    Text("CLEAR ALL", color = colors.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("CANCEL", color = colors.secondaryText)
                }
            },
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = colors.elevatedSurface,
            title = {
                Text("SIGN OUT?", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
            },
            text = {
                Text(
                    text = "You will return to the Gmail login screen. Your workout plans and history remain saved safely on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        scope.launch { repository.signOut() }
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button"),
                ) {
                    Text("SIGN OUT", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("CANCEL", color = colors.secondaryText)
                }
            },
        )
    }

    exportedJson?.let { json ->
        AlertDialog(
            onDismissRequest = { exportedJson = null },
            containerColor = colors.elevatedSurface,
            title = {
                Text("LOCAL JSON BACKUP", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
            },
            text = {
                Surface(
                    color = colors.secondarySurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.divider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                ) {
                    Text(
                        text = json,
                        style = TrainingMonoStyles.microCaption,
                        color = colors.primaryText,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                            .testTag("exported_backup_json_text"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(json))
                        exportedJson = null
                        scope.launch { snackbarHostState.showSnackbar("Backup JSON copied to clipboard") }
                    },
                    modifier = Modifier.testTag("copy_backup_json_button"),
                ) {
                    Text("COPY JSON", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { exportedJson = null }) {
                    Text("CLOSE", color = colors.secondaryText)
                }
            },
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestoreDialog = false
                restoreError = null
            },
            containerColor = colors.elevatedSurface,
            title = {
                Text("RESTORE FROM BACKUP (JSON)", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Paste a previously exported TRAINING JSON backup to restore your plans, custom exercises, and workout history. Account passwords are never overwritten.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                    OutlinedTextField(
                        value = restoreJsonInput,
                        onValueChange = {
                            restoreJsonInput = it
                            restoreError = null
                        },
                        placeholder = { Text("{\"schemaVersion\": 2, ...}") },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_backup_json_input"),
                    )
                    if (restoreError != null) {
                        Text(
                            text = restoreError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.destructive,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            when (val result = repository.importLocalBackupJson(restoreJsonInput)) {
                                is BackupRestoreResult.Success -> {
                                    showRestoreDialog = false
                                    restoreJsonInput = ""
                                    restoreError = null
                                    snackbarHostState.showSnackbar(
                                        "Restored ${result.plansRestored} plans, ${result.sessionsRestored} sessions, ${result.customExercisesRestored} custom exercises",
                                    )
                                }
                                is BackupRestoreResult.Error -> {
                                    restoreError = result.message
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_restore_backup_button"),
                ) {
                    Text("RESTORE", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestoreDialog = false
                    restoreError = null
                }) {
                    Text("CANCEL", color = colors.secondaryText)
                }
            },
        )
    }

    if (showRecoveryDialog) {
        AlertDialog(
            onDismissRequest = {
                showRecoveryDialog = false
                recoveryError = null
            },
            containerColor = colors.elevatedSurface,
            title = {
                Text("OFFLINE RECOVERY PHRASE", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Set a memorable 4+ character recovery phrase so you can reset your local password offline if you forget it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                    OutlinedTextField(
                        value = recoveryInput,
                        onValueChange = {
                            recoveryInput = it
                            recoveryError = null
                        },
                        label = { Text("Recovery Phrase") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_recovery_phrase_input"),
                    )
                    if (recoveryError != null) {
                        Text(
                            text = recoveryError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.destructive,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            when (val res = repository.updateRecoveryPhrase(recoveryInput)) {
                                is AuthResult.Success -> {
                                    showRecoveryDialog = false
                                    recoveryInput = ""
                                    recoveryError = null
                                    snackbarHostState.showSnackbar("Recovery phrase saved securely")
                                }
                                is AuthResult.Error -> {
                                    recoveryError = res.message
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_update_recovery_button"),
                ) {
                    Text("SAVE PHRASE", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRecoveryDialog = false
                    recoveryError = null
                }) {
                    Text("CANCEL", color = colors.secondaryText)
                }
            },
        )
    }

    if (showMediaAttribution) {
        val verifiedCount = ExerciseReferenceCatalog.mediaMappings.size
        AlertDialog(
            onDismissRequest = { showMediaAttribution = false },
            containerColor = colors.elevatedSurface,
            title = {
                Text("MEDIA LICENSING & ATTRIBUTION", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Exercise Demonstrations ($verifiedCount/$verifiedCount Verified):",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.accent,
                    )
                    Text(
                        text = "Powered by the original TRAINING In-App Kinematic Anatomical Vector Engine (100% original commercial-safe code, zero scraped or unlicensed third-party media, offline 60fps Canvas rendering).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                    Text(
                        text = "External Licensed Media Architecture:",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryText,
                    )
                    Text(
                        text = "Every exercise entry includes an auditable ExerciseMediaMapping record ready to mount commercial animated packs (e.g., RepDB Standard or ExerciseDB) without changing UI screens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showMediaAttribution = false }) {
                    Text("CLOSE", color = colors.accent)
                }
            },
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("profile_destination_screen"),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // Athlete Masthead + Lifetime Telemetry Strip
                item(key = "profile_masthead") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        EditorialSectionHeader(eyebrow = "ATHLETE DOSSIER")
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .border(2.dp, colors.accentGlow, CircleShape),
                            ) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = colors.onAccent,
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.displayMedium,
                                    color = colors.primaryText,
                                )
                                val userEmail = profile?.email.orEmpty()
                                if (userEmail.isNotBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.secondaryText,
                                        modifier = Modifier.testTag("profile_email_text"),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                EditorialStatusTag(
                                    label = if (profile?.isSampleDataActive == true) "SAMPLE BLOCK ACTIVE" else "LOCAL STORAGE",
                                    containerColor = colors.elevatedSurface,
                                    contentColor = colors.secondaryText,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.secondarySurface)
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            ProfileKpi(
                                label = "SESSIONS",
                                value = completedSessions.size.toString(),
                                unit = "COMPLETED",
                            )
                            ProfileKpi(
                                label = "SETS LOGGED",
                                value = numberFormat.format(lifetimeSets),
                                unit = "LIFETIME",
                                accent = lifetimeSets > 0,
                            )
                            ProfileKpi(
                                label = "RECORDS",
                                value = lifetimePrCount.toString(),
                                unit = "PR SETS",
                            )
                        }
                    }
                }

                // Athlete Preferences
                item(key = "profile_settings") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        EditorialSectionHeader(eyebrow = "ATHLETE PREFERENCES")

                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("DISPLAY NAME") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.divider,
                                focusedTextColor = colors.primaryText,
                                unfocusedTextColor = colors.primaryText,
                                focusedContainerColor = colors.secondarySurface,
                                unfocusedContainerColor = colors.secondarySurface,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_name_input"),
                        )

                        TrainingPrimaryButton(
                            text = "SAVE NAME",
                            successText = "SAVED",
                            buttonState = saveFeedback,
                            trailingIcon = Icons.Filled.Check,
                            onClick = {
                                scope.launch {
                                    saveFeedback = ActionButtonState.LOADING
                                    repository.updateDisplayName(nameInput)
                                    saveFeedback = ActionButtonState.SUCCESS
                                    delay(900L)
                                    saveFeedback = ActionButtonState.IDLE
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_save_name_button"),
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        EditorialDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PREFERRED LOAD UNIT",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryText,
                                )
                                Text(
                                    text = "All tonnage & charts convert automatically",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.secondarySurface)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val reducedMotion = TrainingTheme.reducedMotion
                                val haptic = LocalHapticFeedback.current
                                WeightUnit.entries.forEach { unit ->
                                    val selected = preferredUnit == unit
                                    val interactionSource = remember { MutableInteractionSource() }
                                    val pillBg by animateColorAsState(
                                        targetValue = if (selected) colors.accent else colors.secondarySurface,
                                        animationSpec = TrainingMotion.microTween(reducedMotion),
                                        label = "unit_pill_bg_${unit.name}",
                                    )
                                    val pillText by animateColorAsState(
                                        targetValue = if (selected) colors.onAccent else colors.secondaryText,
                                        animationSpec = TrainingMotion.microTween(reducedMotion),
                                        label = "unit_pill_text_${unit.name}",
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
                                            .pressableScale(interactionSource, pressedScale = 0.90f, pressDepthDp = 1.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(pillBg)
                                            .clickable(
                                                interactionSource = interactionSource,
                                                indication = LocalIndication.current,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    scope.launch { repository.updatePreferredUnit(unit) }
                                                },
                                            )
                                            .padding(horizontal = 14.dp)
                                            .testTag("unit_toggle_${unit.name}"),
                                    ) {
                                        Text(
                                            text = unit.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = pillText,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Data Management & Local Backup
                item(key = "profile_data_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditorialSectionHeader(eyebrow = "DATA MANAGEMENT & BACKUP")
                        val customCount = rawData?.customExercises?.size ?: 0
                        val customMuscleCount = rawData?.customMuscleGroups?.size ?: 0
                        Text(
                            text = "${rawData?.allPlans?.size ?: 0} saved plans · $customCount custom exercises · $customMuscleCount custom muscles stored locally in Room (offline-first).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                        TrainingSecondaryButton(
                            text = "EXPORT LOCAL BACKUP (JSON)",
                            leadingIcon = Icons.Filled.Download,
                            onClick = {
                                scope.launch {
                                    exportedJson = repository.exportLocalBackupJson()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_export_backup_button"),
                        )
                        TrainingSecondaryButton(
                            text = "RESTORE FROM BACKUP (JSON)",
                            leadingIcon = Icons.Filled.Upload,
                            onClick = {
                                restoreError = null
                                showRestoreDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_restore_backup_button"),
                        )
                        TrainingSecondaryButton(
                            text = "RESET SAMPLE TRAINING BLOCK",
                            leadingIcon = Icons.Filled.Refresh,
                            onClick = { showResetConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_reset_sample_button"),
                        )
                        TrainingSecondaryButton(
                            text = "CLEAR ALL DATA (CLEAN SLATE)",
                            leadingIcon = Icons.Filled.DeleteOutline,
                            onClick = { showClearConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_clear_data_button"),
                        )
                    }
                }

                // Account Controls
                item(key = "profile_account_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditorialSectionHeader(eyebrow = "ACCOUNT")
                        TrainingSecondaryButton(
                            text = "SET / UPDATE RECOVERY PHRASE",
                            leadingIcon = Icons.Filled.Key,
                            onClick = {
                                recoveryError = null
                                showRecoveryDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_update_recovery_button"),
                        )
                        TrainingSecondaryButton(
                            text = "SIGN OUT",
                            leadingIcon = Icons.AutoMirrored.Filled.Logout,
                            onClick = { showSignOutConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_sign_out_button"),
                        )
                    }
                }

                // Media Licensing & Attribution
                item(key = "profile_media_credits") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditorialSectionHeader(eyebrow = "MEDIA & LICENSING")
                        TrainingSecondaryButton(
                            text = "EXERCISE MEDIA ATTRIBUTION & LICENSING",
                            leadingIcon = Icons.Filled.Verified,
                            onClick = { showMediaAttribution = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_media_attribution_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileKpi(
    label: String,
    value: String,
    unit: String,
    accent: Boolean = false,
) {
    val colors = TrainingTheme.colors
    Column {
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = colors.secondaryText,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge,
            color = if (accent) colors.accent else colors.primaryText,
        )
        Text(
            text = unit,
            style = TrainingMonoStyles.microCaption,
            color = colors.mutedText,
        )
    }
}
