package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class TrainingSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 40.dp,
    val screenHorizontal: Dp = 20.dp,
    val sectionGap: Dp = 28.dp,
)

/**
 * Architectural, sharp-edged editorial shapes — avoiding repetitive bubbly rounded cards.
 */
val TrainingShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val EditorialDarkColorScheme = darkColorScheme(
    primary = TrainingPalette.Accent,
    onPrimary = TrainingPalette.OnAccent,
    primaryContainer = TrainingPalette.ElevatedSurface,
    onPrimaryContainer = TrainingPalette.Accent,
    secondary = TrainingPalette.PrimaryText,
    onSecondary = TrainingPalette.Background,
    secondaryContainer = TrainingPalette.SecondarySurface,
    onSecondaryContainer = TrainingPalette.PrimaryText,
    tertiary = TrainingPalette.Warning,
    onTertiary = TrainingPalette.Background,
    background = TrainingPalette.Background,
    onBackground = TrainingPalette.PrimaryText,
    surface = TrainingPalette.Background,
    onSurface = TrainingPalette.PrimaryText,
    surfaceVariant = TrainingPalette.SecondarySurface,
    onSurfaceVariant = TrainingPalette.SecondaryText,
    surfaceContainerLowest = TrainingPalette.Background,
    surfaceContainerLow = TrainingPalette.SecondarySurface,
    surfaceContainer = TrainingPalette.SecondarySurface,
    surfaceContainerHigh = TrainingPalette.ElevatedSurface,
    surfaceContainerHighest = TrainingPalette.ElevatedSurface,
    outline = TrainingPalette.Divider,
    outlineVariant = TrainingPalette.Divider,
    error = TrainingPalette.Destructive,
    onError = TrainingPalette.PrimaryText,
)

val LocalTrainingColors = staticCompositionLocalOf { TrainingColors() }
val LocalTrainingSpacing = staticCompositionLocalOf { TrainingSpacing() }
val LocalReducedMotion = staticCompositionLocalOf { false }

object TrainingTheme {
    val colors: TrainingColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTrainingColors.current

    val spacing: TrainingSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalTrainingSpacing.current

    val reducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current
}

@Composable
fun TrainingAppTheme(
    forceReducedMotion: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemReducedMotion = remember(context, forceReducedMotion) {
        forceReducedMotion ?: runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            scale == 0f
        }.getOrDefault(false)
    }

    val colors = remember { TrainingColors() }
    val spacing = remember { TrainingSpacing() }

    CompositionLocalProvider(
        LocalTrainingColors provides colors,
        LocalTrainingSpacing provides spacing,
        LocalReducedMotion provides systemReducedMotion,
    ) {
        MaterialTheme(
            colorScheme = EditorialDarkColorScheme,
            typography = TrainingTypography,
            shapes = TrainingShapes,
            content = content,
        )
    }
}
