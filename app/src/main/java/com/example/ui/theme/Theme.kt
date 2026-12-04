package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.domain.AppThemeMode

private val ColorTokensHigh = androidx.compose.ui.graphics.Color(0xFF312552)

private val CinematicDarkColorScheme = darkColorScheme(
    primary = LuminousAmethyst,
    onPrimary = OnAmethystDark,
    primaryContainer = DeepAmethystContainer,
    onPrimaryContainer = PearlWhite,
    secondary = LiturgicalGold,
    onSecondary = OnGoldDark,
    secondaryContainer = DeepGoldContainer,
    onSecondaryContainer = WarmAmberGlow,
    tertiary = EtherealSky,
    onTertiary = ObsidianNight,
    tertiaryContainer = DeepSkyContainer,
    onTertiaryContainer = PearlWhite,
    background = ObsidianNight,
    onBackground = PearlWhite,
    surface = DeepSanctuary,
    onSurface = PearlWhite,
    surfaceVariant = VelvetPlum,
    onSurfaceVariant = SoftLavenderText,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = DeepSanctuary,
    surfaceContainer = VelvetPlum,
    surfaceContainerHigh = RoyalSlate,
    surfaceContainerHighest = ColorTokensHigh,
    outline = MutedVioletBorder,
    outlineVariant = RoyalSlate,
    error = CoralError,
    errorContainer = ErrorContainerDark,
    onErrorContainer = PearlWhite
)

private val ParchmentLightColorScheme = lightColorScheme(
    primary = DeepPlumPrimary,
    onPrimary = ParchmentCard,
    primaryContainer = ParchmentSurface,
    onPrimaryContainer = DeepPlumPrimary,
    secondary = AntiqueGold,
    onSecondary = ParchmentCard,
    background = ParchmentCream,
    onBackground = InkCharcoal,
    surface = ParchmentCard,
    onSurface = InkCharcoal,
    surfaceVariant = ParchmentSurface,
    onSurfaceVariant = InkMuted,
    outline = androidx.compose.ui.graphics.Color(0xFFD7CBEB)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun GendevAudioBibleTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_CINEMATIC,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val colorScheme = when (themeMode) {
        AppThemeMode.DARK_CINEMATIC -> CinematicDarkColorScheme
        AppThemeMode.LIGHT_PARCHMENT -> ParchmentLightColorScheme
        AppThemeMode.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                CinematicDarkColorScheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
