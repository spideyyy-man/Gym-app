package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Editorial Athletic centralized colour tokens for TRAINING.
 * Inspired by Nike Training Club & WHOOP dark telemetry aesthetics:
 * matte obsidian canvas, luminous acid-lime focus triggers, warm paper typography,
 * and crystal-clear photo vignette scrims that never muddy photography.
 */
object TrainingPalette {
    val Background = Color(0xFF10110F)
    val SecondarySurface = Color(0xFF171915)
    val ElevatedSurface = Color(0xFF21241E)
    val CardHighlight = Color(0xFF292C25)
    val PrimaryText = Color(0xFFF5F2EB)
    val SecondaryText = Color(0xFFA7A99F)
    val MutedText = Color(0xFF6B6E65)
    val Accent = Color(0xFFD9FF57)
    val OnAccent = Color(0xFF0E100C)
    val AccentSubtle = Color(0x1FD9FF57)
    val AccentGlow = Color(0x38D9FF57)
    val Divider = Color(0xFF282B24)

    // Restrained physiological / status accents
    val RecoveryGreen = Color(0xFF4ADE80)
    val Warning = Color(0xFFF0A254)
    val WarningSubtle = Color(0x26F0A254)
    val Destructive = Color(0xFFE55B50)
    val DestructiveSubtle = Color(0x24E55B50)

    // Clean photographic scrims — keep subject unobstructed, melt bottom seamlessly into canvas
    val ScrimTop = Color(0x7310110F)
    val ScrimMiddle = Color(0x0010110F)
    val ScrimBottom = Color(0xFF10110F)
    val GlassSurface = Color(0xA6141612)
    val GlassBorder = Color(0x29F5F2EB)
}

@Immutable
data class TrainingColors(
    val background: Color = TrainingPalette.Background,
    val secondarySurface: Color = TrainingPalette.SecondarySurface,
    val elevatedSurface: Color = TrainingPalette.ElevatedSurface,
    val cardHighlight: Color = TrainingPalette.CardHighlight,
    val primaryText: Color = TrainingPalette.PrimaryText,
    val secondaryText: Color = TrainingPalette.SecondaryText,
    val mutedText: Color = TrainingPalette.MutedText,
    val accent: Color = TrainingPalette.Accent,
    val onAccent: Color = TrainingPalette.OnAccent,
    val accentSubtle: Color = TrainingPalette.AccentSubtle,
    val accentGlow: Color = TrainingPalette.AccentGlow,
    val divider: Color = TrainingPalette.Divider,
    val recoveryGreen: Color = TrainingPalette.RecoveryGreen,
    val warning: Color = TrainingPalette.Warning,
    val warningSubtle: Color = TrainingPalette.WarningSubtle,
    val destructive: Color = TrainingPalette.Destructive,
    val destructiveSubtle: Color = TrainingPalette.DestructiveSubtle,
    val scrimTop: Color = TrainingPalette.ScrimTop,
    val scrimMiddle: Color = TrainingPalette.ScrimMiddle,
    val scrimBottom: Color = TrainingPalette.ScrimBottom,
    val glassSurface: Color = TrainingPalette.GlassSurface,
    val glassBorder: Color = TrainingPalette.GlassBorder,
)
