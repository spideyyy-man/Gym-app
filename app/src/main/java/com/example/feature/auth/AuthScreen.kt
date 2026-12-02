package com.example.feature.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ActionButtonState
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.pressableScale
import com.example.data.repository.TrainingRepository
import com.example.domain.model.AuthResult
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthMode {
    SIGN_UP,
    SIGN_IN,
    RECOVERY,
}

/**
 * TRAINING 2.0 Editorial Authentication Experience.
 *
 * - Private, high-craft athletic performance entrance with editorial typography.
 * - Supports Sign In, Create Account (with optional salted Recovery Phrase), and Offline Password Reset.
 * - Engineered with `adjustResize` + `imePadding()` + `BringIntoViewRequester` so the soft keyboard
 *   NEVER covers the Confirm Password field, Recovery Phrase field, or primary Submit CTA on any screen size.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AuthScreen(
    repository: TrainingRepository,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var mode by rememberSaveable { mutableStateOf(AuthMode.SIGN_UP) }
    var initializedDefaultMode by rememberSaveable { mutableStateOf(false) }

    var displayName by rememberSaveable { mutableStateOf("") }
    var gmail by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var recoveryPhrase by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmVisible by rememberSaveable { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var successMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var submitState by remember { mutableStateOf(ActionButtonState.IDLE) }

    val confirmBringIntoView = remember { BringIntoViewRequester() }
    val recoveryBringIntoView = remember { BringIntoViewRequester() }
    val submitBringIntoView = remember { BringIntoViewRequester() }

    LaunchedEffect(Unit) {
        if (!initializedDefaultMode) {
            val hasAccount = runCatching { repository.hasAnyRegisteredAccount() }.getOrDefault(false)
            mode = if (hasAccount) AuthMode.SIGN_IN else AuthMode.SIGN_UP
            initializedDefaultMode = true
        }
    }

    fun switchMode(target: AuthMode) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        mode = target
        errorMessage = null
        if (target != AuthMode.SIGN_IN) {
            successMessage = null
        }
        submitState = ActionButtonState.IDLE
    }

    fun performSubmit() {
        if (submitState == ActionButtonState.LOADING) return
        errorMessage = null
        successMessage = null

        if ((mode == AuthMode.SIGN_UP || mode == AuthMode.RECOVERY) && password != confirmPassword) {
            errorMessage = "Passwords do not match."
            return
        }

        scope.launch {
            submitState = ActionButtonState.LOADING
            val result = when (mode) {
                AuthMode.SIGN_UP -> repository.signUpWithGmail(
                    displayName = displayName,
                    gmail = gmail,
                    password = password,
                    recoveryCode = recoveryPhrase,
                )
                AuthMode.SIGN_IN -> repository.signInWithGmail(
                    gmail = gmail,
                    password = password,
                )
                AuthMode.RECOVERY -> repository.resetPasswordWithRecovery(
                    gmail = gmail,
                    recoveryCode = recoveryPhrase,
                    newPassword = password,
                )
            }
            when (result) {
                is AuthResult.Success -> {
                    if (mode == AuthMode.RECOVERY) {
                        submitState = ActionButtonState.IDLE
                        password = ""
                        confirmPassword = ""
                        recoveryPhrase = ""
                        mode = AuthMode.SIGN_IN
                        successMessage = "Password updated. Sign in with your new password."
                    } else {
                        submitState = ActionButtonState.SUCCESS
                    }
                }
                is AuthResult.Error -> {
                    submitState = ActionButtonState.IDLE
                    errorMessage = result.message
                }
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.divider,
        focusedTextColor = colors.primaryText,
        unfocusedTextColor = colors.primaryText,
        focusedContainerColor = colors.background.copy(alpha = 0.72f),
        unfocusedContainerColor = colors.background.copy(alpha = 0.52f),
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.secondaryText,
        focusedLeadingIconColor = colors.accent,
        unfocusedLeadingIconColor = colors.mutedText,
        cursorColor = colors.accent,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.background,
                        colors.secondarySurface.copy(alpha = 0.82f),
                        colors.background,
                    ),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("auth_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Editorial Athletic Entrance Masthead
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(22.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.accent),
                        )
                        Text(
                            text = "TRAINING",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.primaryText,
                        )
                    }
                    EditorialStatusTag(
                        label = "LOCAL VAULT",
                        containerColor = colors.accentSubtle,
                        contentColor = colors.accent,
                        borderColor = colors.accent.copy(alpha = 0.35f),
                    )
                }

                // Editorial Manifesto Headline
                Text(
                    text = when (mode) {
                        AuthMode.SIGN_UP -> "DISCIPLINE BUILT IN SILENCE.\nMEASURED IN IRON."
                        AuthMode.SIGN_IN -> "RETURN TO THE FLOOR.\nCONTINUE THE WORK."
                        AuthMode.RECOVERY -> "RECOVER YOUR VAULT.\nRESET YOUR ACCESS."
                    },
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.primaryText,
                )

                Text(
                    text = when (mode) {
                        AuthMode.SIGN_UP -> "New athlete — create a private device-local training profile secured with your Gmail and password."
                        AuthMode.SIGN_IN -> "Existing athlete — sign in to unlock your workout plans, sessions, and progression."
                        AuthMode.RECOVERY -> "Verify your Gmail and recovery phrase to set a new password offline."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )
            }

            // Clear Segmented Switcher (Existing vs. New Athlete) or Recovery Back Header
            if (mode == AuthMode.RECOVERY) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { switchMode(AuthMode.SIGN_IN) }
                        .padding(horizontal = 4.dp)
                        .testTag("auth_back_to_signin_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to sign in",
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "BACK TO SIGN IN",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accent,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.secondarySurface)
                        .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AuthModeTab(
                        label = "NEW ATHLETE",
                        sublabel = "Create Account",
                        selected = mode == AuthMode.SIGN_UP,
                        onClick = { switchMode(AuthMode.SIGN_UP) },
                        reducedMotion = reducedMotion,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_mode_signup"),
                    )
                    AuthModeTab(
                        label = "EXISTING",
                        sublabel = "Sign In",
                        selected = mode == AuthMode.SIGN_IN,
                        onClick = { switchMode(AuthMode.SIGN_IN) },
                        reducedMotion = reducedMotion,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_mode_signin"),
                    )
                }
            }

            // Editorial Form Card
            Surface(
                color = colors.secondarySurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(TrainingMotion.microTween(true)) togetherWith
                                fadeOut(TrainingMotion.microTween(true))
                        } else {
                            (fadeIn(TrainingMotion.microTween(false)) +
                                slideInVertically(TrainingMotion.standardTween(false)) { it / 18 }) togetherWith
                                (fadeOut(TrainingMotion.microTween(false)) +
                                    slideOutVertically(TrainingMotion.microTween(false)) { -it / 24 })
                        }
                    },
                    label = "auth_mode_form_transition",
                ) { activeMode ->
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (activeMode == AuthMode.SIGN_UP) {
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = {
                                    displayName = it.take(40)
                                    errorMessage = null
                                },
                                label = { Text("ATHLETE NAME") },
                                placeholder = { Text("e.g. Hamza", color = colors.mutedText) },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Filled.Person, contentDescription = null)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_name_input"),
                            )
                        }

                        OutlinedTextField(
                            value = gmail,
                            onValueChange = {
                                gmail = it.take(120)
                                errorMessage = null
                            },
                            label = { Text("GMAIL ADDRESS") },
                            placeholder = { Text("yourname@gmail.com", color = colors.mutedText) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Filled.Email, contentDescription = null)
                            },
                            supportingText = {
                                Text(
                                    text = "Private local account — no Google OAuth pop-up required",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_email_input"),
                        )

                        if (activeMode == AuthMode.RECOVERY) {
                            OutlinedTextField(
                                value = recoveryPhrase,
                                onValueChange = {
                                    recoveryPhrase = it.take(64)
                                    errorMessage = null
                                },
                                label = { Text("RECOVERY PHRASE") },
                                placeholder = { Text("Enter the phrase set at signup", color = colors.mutedText) },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Filled.Key, contentDescription = null)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_recovery_phrase_input"),
                            )
                        }

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it.take(128)
                                errorMessage = null
                            },
                            label = {
                                Text(if (activeMode == AuthMode.RECOVERY) "NEW PASSWORD" else "PASSWORD")
                            },
                            placeholder = { Text("At least 8 characters", color = colors.mutedText) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Filled.Lock, contentDescription = null)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("auth_toggle_password_visibility"),
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        tint = colors.secondaryText,
                                    )
                                }
                            },
                            supportingText = if (activeMode != AuthMode.SIGN_IN) {
                                {
                                    Text(
                                        text = "Min 8 chars · include at least 1 letter and 1 number",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.mutedText,
                                    )
                                }
                            } else {
                                null
                            },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (activeMode == AuthMode.SIGN_IN) ImeAction.Done else ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (activeMode == AuthMode.SIGN_IN) performSubmit()
                                },
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusEvent { focus ->
                                    if (focus.isFocused) {
                                        scope.launch {
                                            delay(160)
                                            submitBringIntoView.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("auth_password_input"),
                        )

                        if (activeMode == AuthMode.SIGN_UP || activeMode == AuthMode.RECOVERY) {
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it.take(128)
                                    errorMessage = null
                                },
                                label = {
                                    Text(if (activeMode == AuthMode.RECOVERY) "CONFIRM NEW PASSWORD" else "CONFIRM PASSWORD")
                                },
                                placeholder = { Text("Re-enter password", color = colors.mutedText) },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Filled.Lock, contentDescription = null)
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { confirmVisible = !confirmVisible },
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("auth_toggle_confirm_visibility"),
                                    ) {
                                        Icon(
                                            imageVector = if (confirmVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (confirmVisible) "Hide confirm password" else "Show confirm password",
                                            tint = colors.secondaryText,
                                        )
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = if (activeMode == AuthMode.SIGN_UP) ImeAction.Next else ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (activeMode == AuthMode.RECOVERY) performSubmit() },
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(confirmBringIntoView)
                                    .onFocusEvent { focus ->
                                        if (focus.isFocused) {
                                            scope.launch {
                                                delay(180)
                                                confirmBringIntoView.bringIntoView()
                                                submitBringIntoView.bringIntoView()
                                            }
                                        }
                                    }
                                    .testTag("auth_confirm_password_input"),
                            )
                        }

                        if (activeMode == AuthMode.SIGN_UP) {
                            OutlinedTextField(
                                value = recoveryPhrase,
                                onValueChange = {
                                    recoveryPhrase = it.take(64)
                                    errorMessage = null
                                },
                                label = { Text("RECOVERY PHRASE (OPTIONAL)") },
                                placeholder = { Text("e.g. iron-2026 (for offline password reset)", color = colors.mutedText) },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Filled.Key, contentDescription = null)
                                },
                                supportingText = {
                                    Text(
                                        text = "Enables local password reset if you ever forget your password",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.mutedText,
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { performSubmit() }),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(recoveryBringIntoView)
                                    .onFocusEvent { focus ->
                                        if (focus.isFocused) {
                                            scope.launch {
                                                delay(180)
                                                recoveryBringIntoView.bringIntoView()
                                                submitBringIntoView.bringIntoView()
                                            }
                                        }
                                    }
                                    .testTag("auth_recovery_phrase_input"),
                            )
                        }

                        if (activeMode == AuthMode.SIGN_IN) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = { switchMode(AuthMode.RECOVERY) },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("auth_forgot_password_button"),
                                ) {
                                    Text(
                                        text = "FORGOT PASSWORD?",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = successMessage != null) {
                            Surface(
                                color = colors.accentSubtle,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_success_banner"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = successMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.primaryText,
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = errorMessage != null) {
                            Surface(
                                color = colors.destructive.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.destructive.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_error_banner"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = colors.destructive,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.primaryText,
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(submitBringIntoView),
                        ) {
                            TrainingPrimaryButton(
                                text = when (activeMode) {
                                    AuthMode.SIGN_UP -> "ENTER TRAINING"
                                    AuthMode.SIGN_IN -> "SIGN IN"
                                    AuthMode.RECOVERY -> "RESET PASSWORD"
                                },
                                successText = "WELCOME",
                                buttonState = submitState,
                                trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                                onClick = { performSubmit() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_submit_button"),
                            )
                        }
                    }
                }
            }

            // Transparent Local-Vault Architecture Disclosure
            Surface(
                color = colors.secondarySurface.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.divider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 2.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "OFFLINE-FIRST DEVICE PROFILE VAULT",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.primaryText,
                        )
                        Text(
                            text = "Your password and optional recovery phrase are protected on this device with salted cryptographic hashing. Your plans and workout history never leave this device unless you export a backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                        )
                    }
                }
            }

            // Extra scroll clearance so focused fields & submit CTA stay reachable above any soft keyboard
            Spacer(modifier = Modifier.height(64.dp))
        }
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    sublabel: String,
    selected: Boolean,
    onClick: () -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.secondarySurface,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "auth_tab_bg_$label",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) colors.onAccent else colors.primaryText,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "auth_tab_text_$label",
    )
    val subColor by animateColorAsState(
        targetValue = if (selected) colors.onAccent.copy(alpha = 0.78f) else colors.mutedText,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "auth_tab_sub_$label",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .pressableScale(interactionSource, pressedScale = 0.95f, pressDepthDp = 1.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
        )
        Text(
            text = sublabel,
            style = TrainingMonoStyles.microCaption,
            color = subColor,
        )
    }
}
