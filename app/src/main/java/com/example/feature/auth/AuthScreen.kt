package com.example.feature.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusEvent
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
import androidx.compose.material.icons.filled.Bolt
import com.example.R
import com.example.core.designsystem.ActionButtonState
import com.example.core.designsystem.EditorialStaggerReveal
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.pressableScale
import com.example.core.security.PasswordHasher
import com.example.data.local.SampleDataSeeder
import com.example.data.repository.TrainingRepository
import com.example.domain.model.AuthResult
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * TRAINING 2.1 Cinematic Editorial Authentication Experience.
 *
 * Synthesizes high-craft dark athletic UI patterns (Nike / WHOOP / Equinox / Dribbble motion):
 * - Full-bleed crossfading dark gym & barbell photography with slow Ken Burns zoom + scroll parallax
 * - Floating chalk-dust embers & ambient acid-lime light aura canvas
 * - Animated kinetic barbell crest + live telemetry equalizer pill
 * - Effortless 1-tap Quick Login strip + smooth FocusRequester keyboard stepping
 * - Liquid sliding-pill switcher between NEW ATHLETE (Sign Up) and EXISTING (Sign In)
 * - Frosted obsidian glass card with rotating specular rim highlight + horizontal error shake
 * - Celebratory sign-in / sign-up success feedback via [onAuthSuccess]
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AuthScreen(
    repository: TrainingRepository,
    onAuthSuccess: (title: String, subtitle: String) -> Unit = { _, _ -> },
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val scope = coroutineScope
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
    var isLaunchingDemo by remember { mutableStateOf(false) }
    var errorShakeCount by remember { mutableIntStateOf(0) }

    val emailFocusRequester = remember { FocusRequester() }
    val passwordFocusRequester = remember { FocusRequester() }
    val confirmFocusRequester = remember { FocusRequester() }
    val recoveryFocusRequester = remember { FocusRequester() }

    val confirmBringIntoView = remember { BringIntoViewRequester() }
    val recoveryBringIntoView = remember { BringIntoViewRequester() }
    val submitBringIntoView = remember { BringIntoViewRequester() }

    val isGmailValid by remember(gmail) {
        derivedStateOf { gmail.isNotBlank() && PasswordHasher.validateGmail(gmail) == null }
    }
    val passwordsMatch by remember(password, confirmPassword) {
        derivedStateOf { confirmPassword.isNotEmpty() && password == confirmPassword }
    }

    LaunchedEffect(Unit) {
        if (!initializedDefaultMode) {
            val hasPersonalAccount = runCatching { repository.hasAnyRegisteredAccount() }.getOrDefault(false)
            mode = if (hasPersonalAccount) AuthMode.SIGN_IN else AuthMode.SIGN_UP
            initializedDefaultMode = true
        }
    }

    fun triggerError(message: String) {
        errorMessage = message
        errorShakeCount++
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun switchMode(target: AuthMode) {
        if (mode == target) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        mode = target
        errorMessage = null
        if (target != AuthMode.SIGN_IN) {
            successMessage = null
        }
        submitState = ActionButtonState.IDLE
    }

    fun performSubmit() {
        if (submitState == ActionButtonState.LOADING || isLaunchingDemo) return
        errorMessage = null
        successMessage = null

        if ((mode == AuthMode.SIGN_UP || mode == AuthMode.RECOVERY) && password != confirmPassword) {
            triggerError("Passwords do not match.")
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
                        val cleanName = displayName.trim().uppercase()
                        if (mode == AuthMode.SIGN_UP) {
                            onAuthSuccess(
                                "Account Created Successfully",
                                "Welcome to TRAINING${if (cleanName.isNotBlank()) ", $cleanName" else ""}. Let's personalize your setup.",
                            )
                        } else {
                            onAuthSuccess(
                                "Signed In Successfully",
                                "Welcome back — your training plans & progress are unlocked.",
                            )
                        }
                    }
                }
                is AuthResult.Error -> {
                    submitState = ActionButtonState.IDLE
                    triggerError(result.message)
                }
            }
        }
    }

    fun launchDemoTestAccount() {
        if (isLaunchingDemo || submitState == ActionButtonState.LOADING) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        successMessage = null
        scope.launch {
            isLaunchingDemo = true
            val result = runCatching { repository.signInAsDemoTestAccount(regenerateRandomData = true) }
                .getOrElse { AuthResult.Error("Unable to load test account right now.") }
            when (result) {
                is AuthResult.Success -> {
                    onAuthSuccess(
                        "Signed In · Test Account Active",
                        "Welcome back, ${SampleDataSeeder.TEST_ACCOUNT_DISPLAY_NAME}. 5 weeks of random workouts loaded.",
                    )
                }
                is AuthResult.Error -> {
                    isLaunchingDemo = false
                    triggerError(result.message)
                }
            }
        }
    }

    fun launchLocalGuestSetup() {
        if (isLaunchingDemo || submitState == ActionButtonState.LOADING) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        successMessage = null
        scope.launch {
            isLaunchingDemo = true
            val result = runCatching { repository.startLocalGuestMode() }
                .getOrElse { AuthResult.Error("Unable to start local mode right now.") }
            when (result) {
                is AuthResult.Success -> {
                    onAuthSuccess(
                        "Quick Local Mode Ready",
                        "Pick your starter split and begin lifting immediately.",
                    )
                }
                is AuthResult.Error -> {
                    isLaunchingDemo = false
                    triggerError(result.message)
                }
            }
        }
    }

    fun autofillDemoCredentials() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        mode = AuthMode.SIGN_IN
        gmail = SampleDataSeeder.TEST_ACCOUNT_EMAIL
        password = SampleDataSeeder.TEST_ACCOUNT_PASSWORD
        errorMessage = null
        successMessage = "Test credentials filled — tap SIGN IN to enter with 5 weeks of random data."
        scope.launch {
            scrollState.animateScrollTo(0)
        }
    }

    val backdropRes = when (mode) {
        AuthMode.SIGN_UP -> R.drawable.img_auth_signup_pulse_1796211062661
        AuthMode.SIGN_IN -> R.drawable.img_auth_hero_forge_1796211057746
        AuthMode.RECOVERY -> R.drawable.img_quote_gym_backdrop_1796199311622
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.divider.copy(alpha = 0.9f),
        focusedTextColor = colors.primaryText,
        unfocusedTextColor = colors.primaryText,
        focusedContainerColor = colors.background.copy(alpha = 0.80f),
        unfocusedContainerColor = colors.background.copy(alpha = 0.58f),
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.secondaryText,
        focusedLeadingIconColor = colors.accent,
        unfocusedLeadingIconColor = colors.mutedText,
        cursorColor = colors.accent,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("auth_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Layer 1: Full-bleed edge-to-edge living cinematic gym photography + ambient embers
        AuthCinematicBackdrop(
            backdropRes = backdropRes,
            scrollOffsetPx = scrollState.value,
            reducedMotion = reducedMotion,
            modifier = Modifier.fillMaxSize(),
        )

        // Layer 2: Scrollable glassmorphic editorial interface with strict inset + keyboard safety
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Kinetic Brand Header + Animated Crest
            EditorialStaggerReveal(staggerIndex = 0, revealKey = "auth_header") {
                AuthKineticBrandHeader(reducedMotion = reducedMotion)
            }

            // Generous breathing space letting the dramatic overhead barbell / chalked grip art shine
            Spacer(modifier = Modifier.height(42.dp))

            // Animated Editorial Manifesto Headline per Auth Mode
            EditorialStaggerReveal(staggerIndex = 1, revealKey = "auth_manifesto") {
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(TrainingMotion.microTween(true)) togetherWith
                                fadeOut(TrainingMotion.microTween(true))
                        } else {
                            (fadeIn(TrainingMotion.standardTween(false)) +
                                slideInVertically(TrainingMotion.standardTween(false)) { it / 6 }) togetherWith
                                (fadeOut(TrainingMotion.microTween(false)) +
                                    slideOutVertically(TrainingMotion.microTween(false)) { -it / 8 })
                        }
                    },
                    label = "auth_headline_transition",
                ) { activeMode ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = when (activeMode) {
                                AuthMode.SIGN_UP -> "FORGED IN SILENCE.\nMEASURED IN IRON."
                                AuthMode.SIGN_IN -> "RETURN TO THE FLOOR.\nCONTINUE THE WORK."
                                AuthMode.RECOVERY -> "UNLOCK YOUR VAULT.\nRESET YOUR ACCESS."
                            },
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.primaryText,
                        )
                        Text(
                            text = when (activeMode) {
                                AuthMode.SIGN_UP -> "Local offline account stored on this device (not Google Sign-In). Or tap Local Guest below."
                                AuthMode.SIGN_IN -> "Local offline sign-in on this device (not Google Sign-In). Your plans & history stay private."
                                AuthMode.RECOVERY -> "Verify your local email and recovery phrase to reset your offline password."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText,
                        )
                    }
                }
            }

            // Liquid Sliding-Pill Mode Switcher OR Recovery Back Row
            EditorialStaggerReveal(staggerIndex = 2, revealKey = "auth_switcher") {
                if (mode == AuthMode.RECOVERY) {
                    val backInteraction = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .pressableScale(backInteraction, pressedScale = 0.94f, pressDepthDp = 1.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = backInteraction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = { switchMode(AuthMode.SIGN_IN) },
                            )
                            .padding(horizontal = 6.dp)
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
                    AuthSlidingModeSwitcher(
                        mode = mode,
                        onSelectMode = { switchMode(it) },
                        reducedMotion = reducedMotion,
                    )
                }
            }

            // Effortless 1-Tap Quick Demo Entry Pill (visible above the fold, zero scrolling needed)
            if (mode != AuthMode.RECOVERY) {
                val quickDemoInteraction = remember { MutableInteractionSource() }
                Surface(
                    color = colors.accentSubtle,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .pressableScale(quickDemoInteraction, pressedScale = 0.97f, pressDepthDp = 1.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            enabled = !isLaunchingDemo,
                            interactionSource = quickDemoInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = { launchDemoTestAccount() },
                        )
                        .testTag("auth_quick_demo_pill"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (isLaunchingDemo) "LOADING TEST ACCOUNT..." else "1-TAP TEST LOGIN · 5 WKS DATA",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.primaryText,
                            )
                        }
                        Text(
                            text = "ENTER →",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                    }
                }

                // 1-Tap Password-Free Local Guest Start (zero email/password friction at the gym)
                val guestInteraction = remember { MutableInteractionSource() }
                Surface(
                    color = colors.secondarySurface.copy(alpha = 0.76f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .pressableScale(guestInteraction, pressedScale = 0.97f, pressDepthDp = 1.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            enabled = !isLaunchingDemo,
                            interactionSource = guestInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = { launchLocalGuestSetup() },
                        )
                        .testTag("auth_guest_start_pill"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = colors.secondaryText,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "START WITHOUT ACCOUNT · LOCAL",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.primaryText,
                            )
                        }
                        Text(
                            text = "SKIP →",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.secondaryText,
                        )
                    }
                }
            }

            // Frosted Glassmorphic Form Container with animated rim glow + error shake
            EditorialStaggerReveal(staggerIndex = 3, revealKey = "auth_glass_card") {
                AuthGlassContainer(
                    shakeTrigger = errorShakeCount,
                    reducedMotion = reducedMotion,
                ) {
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(TrainingMotion.microTween(true)) togetherWith
                                    fadeOut(TrainingMotion.microTween(true))
                            } else {
                                (fadeIn(TrainingMotion.standardTween(false)) +
                                    slideInVertically(TrainingMotion.standardTween(false)) { it / 16 }) togetherWith
                                    (fadeOut(TrainingMotion.microTween(false)) +
                                        slideOutVertically(TrainingMotion.microTween(false)) { -it / 22 })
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
                                    trailingIcon = {
                                        AnimatedVisibility(
                                            visible = displayName.trim().length >= 2,
                                            enter = scaleIn(TrainingMotion.popSpring(reducedMotion)) + fadeIn(),
                                            exit = scaleOut() + fadeOut(),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "Valid name",
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Next,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { runCatching { emailFocusRequester.requestFocus() } },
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
                                trailingIcon = {
                                    AnimatedVisibility(
                                        visible = isGmailValid,
                                        enter = scaleIn(TrainingMotion.popSpring(reducedMotion)) + fadeIn(),
                                        exit = scaleOut() + fadeOut(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Valid Gmail address",
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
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
                                keyboardActions = KeyboardActions(
                                    onNext = {
                                        runCatching {
                                            if (activeMode == AuthMode.RECOVERY) {
                                                recoveryFocusRequester.requestFocus()
                                            } else {
                                                passwordFocusRequester.requestFocus()
                                            }
                                        }
                                    },
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(emailFocusRequester)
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
                                    keyboardActions = KeyboardActions(
                                        onNext = { runCatching { passwordFocusRequester.requestFocus() } },
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(recoveryFocusRequester)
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
                                singleLine = true,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = if (activeMode == AuthMode.SIGN_IN) ImeAction.Done else ImeAction.Next,
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { runCatching { confirmFocusRequester.requestFocus() } },
                                    onDone = {
                                        if (activeMode == AuthMode.SIGN_IN) performSubmit()
                                    },
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(passwordFocusRequester)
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

                            // Live kinetic 4-segment Password Strength Gauge on Sign Up & Recovery
                            if (activeMode != AuthMode.SIGN_IN) {
                                AuthPasswordStrengthMeter(
                                    password = password,
                                    reducedMotion = reducedMotion,
                                )
                            }

                            if (activeMode == AuthMode.SIGN_UP || activeMode == AuthMode.RECOVERY) {
                                val confirmBorderTint by animateColorAsState(
                                    targetValue = when {
                                        confirmPassword.isEmpty() -> colors.divider.copy(alpha = 0.9f)
                                        passwordsMatch -> colors.recoveryGreen
                                        else -> colors.destructive
                                    },
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "confirm_border_tint",
                                )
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
                                    supportingText = if (confirmPassword.isNotEmpty()) {
                                        {
                                            Text(
                                                text = if (passwordsMatch) "PASSWORDS MATCH" else "PASSWORDS DO NOT MATCH",
                                                style = TrainingMonoStyles.microCaption,
                                                color = if (passwordsMatch) colors.recoveryGreen else colors.destructive,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    singleLine = true,
                                    visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = if (activeMode == AuthMode.SIGN_UP) ImeAction.Next else ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { runCatching { recoveryFocusRequester.requestFocus() } },
                                        onDone = { if (activeMode == AuthMode.RECOVERY) performSubmit() },
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors.copy(
                                        unfocusedIndicatorColor = confirmBorderTint,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(confirmFocusRequester)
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
                                    placeholder = { Text("e.g. iron-2026 (for offline reset)", color = colors.mutedText) },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Filled.Key, contentDescription = null)
                                    },
                                    supportingText = {
                                        Text(
                                            text = "Enables offline password reset if you ever forget your password",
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

                            AnimatedVisibility(
                                visible = successMessage != null,
                                enter = expandVertically(TrainingMotion.standardTween(reducedMotion)) +
                                    fadeIn(TrainingMotion.microTween(reducedMotion)),
                                exit = shrinkVertically(TrainingMotion.microTween(reducedMotion)) +
                                    fadeOut(TrainingMotion.microTween(reducedMotion)),
                            ) {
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

                            AnimatedVisibility(
                                visible = errorMessage != null,
                                enter = expandVertically(TrainingMotion.standardTween(reducedMotion)) +
                                    fadeIn(TrainingMotion.microTween(reducedMotion)),
                                exit = shrinkVertically(TrainingMotion.microTween(reducedMotion)) +
                                    fadeOut(TrainingMotion.microTween(reducedMotion)),
                            ) {
                                Surface(
                                    color = colors.destructive.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.destructive.copy(alpha = 0.55f)),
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
            }

            // Built-in VIP Test Account Pass Card with 5 weeks of rich randomized training data
            EditorialStaggerReveal(staggerIndex = 4, revealKey = "auth_demo_pass") {
                AuthDemoAthletePassCard(
                    isLaunchingDemo = isLaunchingDemo,
                    onInstantEnterDemo = { launchDemoTestAccount() },
                    onFillDemoCredentials = { autofillDemoCredentials() },
                )
            }

            // Transparent Offline-Vault Security Card
            EditorialStaggerReveal(staggerIndex = 5, revealKey = "auth_vault_note") {
                Surface(
                    color = colors.secondarySurface.copy(alpha = 0.62f),
                    shape = RoundedCornerShape(16.dp),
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
                                text = "Protected locally with salted PBKDF2-HMAC-SHA256 hashing. Your training data stays private on-device until you export a backup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                            )
                        }
                    }
                }
            }

            // Generous scroll clearance so focused fields & CTA stay comfortably reachable above any soft keyboard
            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}
