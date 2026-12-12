package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.AppColorPalette
import com.example.core.AppFontScale
import com.example.core.AppThemeMode

data class QafilahExtendedColors(
    val warningContainer: Color,
    val onWarning: Color,
    val successContainer: Color,
    val onSuccess: Color,
    val beigePanel: Color,
    val beigeCanvasDeep: Color,
    val sacredGold: Color,
    val sacredGoldContainer: Color,
    val deepGreenBanner: Color,
    val hairline: Color
)

private val DefaultLightExtended = resolvePaletteSchemes(
    palette = AppColorPalette.HARAMAIN_EMERALD,
    darkTheme = false
).second

val LocalQafilahColors = staticCompositionLocalOf { DefaultLightExtended }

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
    colorPalette: AppColorPalette = AppColorPalette.HARAMAIN_EMERALD,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    fontScale: AppFontScale = AppFontScale.NORMAL,
    darkThemeOverride: Boolean? = null,
    content: @Composable () -> Unit
) {
    val darkTheme = darkThemeOverride ?: when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val (scheme, extended) = remember(colorPalette, darkTheme) {
        resolvePaletteSchemes(colorPalette, darkTheme)
    }
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity, fontScale) {
        Density(
            density = currentDensity.density,
            fontScale = (currentDensity.fontScale * fontScale.multiplier).coerceIn(0.75f, 1.85f)
        )
    }

    CompositionLocalProvider(
        LocalQafilahColors provides extended,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = QafilahTypography,
            shapes = QafilahShapes,
            content = content
        )
    }
}
