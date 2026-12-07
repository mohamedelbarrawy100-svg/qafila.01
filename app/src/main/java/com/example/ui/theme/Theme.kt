package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class QafilahExtendedColors(
    val warningContainer: Color,
    val onWarning: Color,
    val successContainer: Color,
    val onSuccess: Color,
    val hairline: Color
)

private val LightExtended = QafilahExtendedColors(
    warningContainer = AmberSoft,
    onWarning = AmberWarm,
    successContainer = FoamMint,
    onSuccess = PalmDeep,
    hairline = LineHair
)

private val DarkExtended = QafilahExtendedColors(
    warningContainer = Color(0xFF3E2D0B),
    onWarning = Color(0xFFF6C768),
    successContainer = DarkPalmContainer,
    onSuccess = DarkPalm,
    hairline = DarkLine
)

val LocalQafilahColors = staticCompositionLocalOf { LightExtended }

private val QafilahLightScheme = lightColorScheme(
    primary = PalmGreen,
    onPrimary = OnPalm,
    primaryContainer = FoamMint,
    onPrimaryContainer = PalmDeep,
    secondary = AmberWarm,
    onSecondary = Color.White,
    secondaryContainer = SandWarm,
    onSecondaryContainer = InkPrimary,
    tertiary = PalmDeep,
    onTertiary = OnPalm,
    background = SandBg,
    onBackground = InkPrimary,
    surface = PaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = SandWarm,
    onSurfaceVariant = InkMuted,
    outline = LineHair,
    outlineVariant = LineHair,
    error = AlertClay,
    onError = OnAlert,
    errorContainer = AlertSoft,
    onErrorContainer = AlertClay
)

private val QafilahDarkScheme = darkColorScheme(
    primary = DarkPalm,
    onPrimary = DarkOnPalm,
    primaryContainer = DarkPalmContainer,
    onPrimaryContainer = DarkInk,
    secondary = Color(0xFFE0B45B),
    onSecondary = Color(0xFF281B00),
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = DarkInk,
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkMuted,
    outline = DarkLine,
    outlineVariant = DarkLine,
    error = DarkAlert,
    onError = Color(0xFF47100B),
    errorContainer = DarkAlertContainer,
    onErrorContainer = DarkAlert
)

val QafilahShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object QafilahTheme {
    val extraColors: QafilahExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalQafilahColors.current
}

@Composable
fun QafilahTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) QafilahDarkScheme else QafilahLightScheme
    val extended = if (darkTheme) DarkExtended else LightExtended
    CompositionLocalProvider(LocalQafilahColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = QafilahTypography,
            shapes = QafilahShapes,
            content = content
        )
    }
}
