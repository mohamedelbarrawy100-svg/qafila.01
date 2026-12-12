package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.core.AppColorPalette

// Makkah, Madinah & Sacred Sites Palette: Deep Green + Warm Beige + Crisp White
val PureWhiteBg = Color(0xFFFFFFFF)
val PureWhiteSurface = Color(0xFFFFFFFF)

// Warm Travertine & Mashair Sandstone Beige (Background & Tonal Panels)
val BeigeCanvas = Color(0xFFF5EFE2)
val BeigeCanvasDeep = Color(0xFFEBE1CD)
val BeigeSoft = Color(0xFFFAF6EC)
val BeigeWarm = Color(0xFFEFE6D2)
val BeigeHairline = Color(0xFFDFD3BA)

// Typography Ink (Deep Forest Charcoal & Muted Olive Slate)
val InkPrimary = Color(0xFF13221B)
val InkMuted = Color(0xFF56635A)

// Deep Haramain Green (Al-Masjid an-Nabawi Dark Green)
val EmeraldPrimary = Color(0xFF0B4631)
val EmeraldDeep = Color(0xFF073122)
val OnEmerald = Color(0xFFFFFFFF)
val EmeraldContainer = Color(0xFFE4EFE9)

// Semantic Urgent Alert
val AlertRed = Color(0xFFA92B22)
val OnAlert = Color(0xFFFFFFFF)
val AlertSoft = Color(0xFFFDECEC)

// Warm Makkah Sandstone Bronze (Harmonized Secondary Icon & Caution Accent)
val AmberWarm = Color(0xFF8C6B32)
val AmberSoft = Color(0xFFF4ECDA)

// Dark palette tokens (Night Haramain Green + Warm Sandstone Beige)
val DarkBg = Color(0xFF0B1611)
val DarkSurface = Color(0xFF12231B)
val DarkSurfaceHigh = Color(0xFF1A3025)
val DarkInk = Color(0xFFF4EEE1)
val DarkMuted = Color(0xFFBDB6A6)
val DarkLine = Color(0xFF284235)
val DarkEmerald = Color(0xFF72CFA0)
val DarkOnEmerald = Color(0xFF062619)
val DarkEmeraldContainer = Color(0xFF134430)
val DarkAlert = Color(0xFFF28B82)
val DarkAlertContainer = Color(0xFF541F19)

data class PalettePreviewSwatch(
    val primary: Color,
    val background: Color,
    val accent: Color
)

fun palettePreviewSwatch(palette: AppColorPalette): PalettePreviewSwatch = when (palette) {
    AppColorPalette.HARAMAIN_EMERALD -> PalettePreviewSwatch(
        primary = EmeraldPrimary,
        background = BeigeCanvas,
        accent = AmberWarm
    )
    AppColorPalette.KAABA_GOLD -> PalettePreviewSwatch(
        primary = Color(0xFF1C1917),
        background = Color(0xFFF6F1E6),
        accent = Color(0xFF9A7228)
    )
    AppColorPalette.MADINAH_TEAL -> PalettePreviewSwatch(
        primary = Color(0xFF0F5257),
        background = Color(0xFFF3F2EC),
        accent = Color(0xFF7A6340)
    )
    AppColorPalette.SAFA_SANDSTONE -> PalettePreviewSwatch(
        primary = Color(0xFF6B4423),
        background = Color(0xFFF7F0E6),
        accent = Color(0xFF1E5B45)
    )
    AppColorPalette.ROYAL_SAPPHIRE -> PalettePreviewSwatch(
        primary = Color(0xFF1A3A63),
        background = Color(0xFFF4F1EA),
        accent = Color(0xFF8F6B2E)
    )
    AppColorPalette.OLIVE_SANCTUARY -> PalettePreviewSwatch(
        primary = Color(0xFF3B5229),
        background = Color(0xFFF4F1E5),
        accent = Color(0xFF7D5B30)
    )
}

internal fun resolvePaletteSchemes(
    palette: AppColorPalette,
    darkTheme: Boolean
): Pair<ColorScheme, QafilahExtendedColors> {
    if (!darkTheme) {
        return when (palette) {
            AppColorPalette.HARAMAIN_EMERALD -> lightColorScheme(
                primary = EmeraldPrimary,
                onPrimary = OnEmerald,
                primaryContainer = EmeraldContainer,
                onPrimaryContainer = EmeraldDeep,
                secondary = AmberWarm,
                onSecondary = Color.White,
                secondaryContainer = AmberSoft,
                onSecondaryContainer = InkPrimary,
                tertiary = EmeraldDeep,
                onTertiary = OnEmerald,
                background = BeigeCanvas,
                onBackground = InkPrimary,
                surface = PureWhiteSurface,
                onSurface = InkPrimary,
                surfaceVariant = BeigeSoft,
                onSurfaceVariant = InkMuted,
                outline = BeigeHairline,
                outlineVariant = BeigeHairline,
                error = AlertRed,
                onError = OnAlert,
                errorContainer = AlertSoft,
                onErrorContainer = AlertRed
            ) to QafilahExtendedColors(
                warningContainer = AmberSoft,
                onWarning = AmberWarm,
                successContainer = EmeraldContainer,
                onSuccess = EmeraldDeep,
                beigePanel = BeigeSoft,
                beigeCanvasDeep = BeigeCanvasDeep,
                sacredGold = AmberWarm,
                sacredGoldContainer = AmberSoft,
                deepGreenBanner = EmeraldPrimary,
                hairline = BeigeHairline
            )

            AppColorPalette.KAABA_GOLD -> lightColorScheme(
                primary = Color(0xFF1C1917),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFEFE9DC),
                onPrimaryContainer = Color(0xFF14110E),
                secondary = Color(0xFF9A7228),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFF7EBD0),
                onSecondaryContainer = Color(0xFF281D08),
                tertiary = Color(0xFF423A30),
                onTertiary = Color.White,
                background = Color(0xFFF6F1E6),
                onBackground = Color(0xFF1A1714),
                surface = PureWhiteSurface,
                onSurface = Color(0xFF1A1714),
                surfaceVariant = Color(0xFFFAF6EE),
                onSurfaceVariant = Color(0xFF635B4E),
                outline = Color(0xFFE0D5BF),
                outlineVariant = Color(0xFFE0D5BF),
                error = AlertRed,
                onError = OnAlert,
                errorContainer = AlertSoft,
                onErrorContainer = AlertRed
            ) to QafilahExtendedColors(
                warningContainer = Color(0xFFF7EBD0),
                onWarning = Color(0xFF8C651C),
                successContainer = Color(0xFFE5EFE9),
                onSuccess = Color(0xFF0E4932),
                beigePanel = Color(0xFFFAF6EE),
                beigeCanvasDeep = Color(0xFFECE3CF),
                sacredGold = Color(0xFF9A7228),
                sacredGoldContainer = Color(0xFFF7EBD0),
                deepGreenBanner = Color(0xFF1C1917),
                hairline = Color(0xFFE0D5BF)
            )

            AppColorPalette.MADINAH_TEAL -> lightColorScheme(
                primary = Color(0xFF0F5257),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE0F0F1),
                onPrimaryContainer = Color(0xFF083539),
                secondary = Color(0xFF7A6340),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFF2EBDD),
                onSecondaryContainer = Color(0xFF1F1A12),
                tertiary = Color(0xFF09383C),
                onTertiary = Color.White,
                background = Color(0xFFF3F2EC),
                onBackground = Color(0xFF122123),
                surface = PureWhiteSurface,
                onSurface = Color(0xFF122123),
                surfaceVariant = Color(0xFFF8F7F2),
                onSurfaceVariant = Color(0xFF536365),
                outline = Color(0xFFD6DCD8),
                outlineVariant = Color(0xFFD6DCD8),
                error = AlertRed,
                onError = OnAlert,
                errorContainer = AlertSoft,
                onErrorContainer = AlertRed
            ) to QafilahExtendedColors(
                warningContainer = Color(0xFFF2EBDD),
                onWarning = Color(0xFF7A6340),
                successContainer = Color(0xFFE0F0F1),
                onSuccess = Color(0xFF09383C),
                beigePanel = Color(0xFFF8F7F2),
                beigeCanvasDeep = Color(0xFFE6E5DC),
                sacredGold = Color(0xFF7A6340),
                sacredGoldContainer = Color(0xFFF2EBDD),
                deepGreenBanner = Color(0xFF0F5257),
                hairline = Color(0xFFD6DCD8)
            )

            AppColorPalette.SAFA_SANDSTONE -> lightColorScheme(
                primary = Color(0xFF6B4423),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF3E7DA),
                onPrimaryContainer = Color(0xFF422710),
                secondary = Color(0xFF1E5B45),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE2EFEA),
                onSecondaryContainer = Color(0xFF0B2E21),
                tertiary = Color(0xFF4D2F16),
                onTertiary = Color.White,
                background = Color(0xFFF7F0E6),
                onBackground = Color(0xFF231911),
                surface = PureWhiteSurface,
                onSurface = Color(0xFF231911),
                surfaceVariant = Color(0xFFFCF7F0),
                onSurfaceVariant = Color(0xFF6B5A4B),
                outline = Color(0xFFE3D5C3),
                outlineVariant = Color(0xFFE3D5C3),
                error = AlertRed,
                onError = OnAlert,
                errorContainer = AlertSoft,
                onErrorContainer = AlertRed
            ) to QafilahExtendedColors(
                warningContainer = Color(0xFFF4E8D4),
                onWarning = Color(0xFF7D5324),
                successContainer = Color(0xFFE2EFEA),
                onSuccess = Color(0xFF1E5B45),
                beigePanel = Color(0xFFFCF7F0),
                beigeCanvasDeep = Color(0xFFEDE1D0),
                sacredGold = Color(0xFF1E5B45),
                sacredGoldContainer = Color(0xFFE2EFEA),
                deepGreenBanner = Color(0xFF5D3A1C),
                hairline = Color(0xFFE3D5C3)
            )

            AppColorPalette.ROYAL_SAPPHIRE -> lightColorScheme(
                primary = Color(0xFF1A3A63),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE3EAF5),
                onPrimaryContainer = Color(0xFF0E2340),
                secondary = Color(0xFF8F6B2E),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFF5EBDA),
                onSecondaryContainer = Color(0xFF2A1F0B),
                tertiary = Color(0xFF112744),
                onTertiary = Color.White,
                background = Color(0xFFF4F1EA),
                onBackground = Color(0xFF131D2B),
                surface = PureWhiteSurface,
                onSurface = Color(0xFF131D2B),
                surfaceVariant = Color(0xFFF9F7F2),
                onSurfaceVariant = Color(0xFF556070),
                outline = Color(0xFFD9D8D3),
                outlineVariant = Color(0xFFD9D8D3),
                error = AlertRed,
                onError = OnAlert,
                errorContainer = AlertSoft,
                onErrorContainer = AlertRed
            ) to QafilahExtendedColors(
                warningContainer = Color(0xFFF5EBDA),
                onWarning = Color(0xFF8F6B2E),
                successContainer = Color(0xFFE3EFE8),
                onSuccess = Color(0xFF104B32),
                beigePanel = Color(0xFFF9F7F2),
                beigeCanvasDeep = Color(0xFFE7E2D6),
                sacredGold = Color(0xFF8F6B2E),
                sacredGoldContainer = Color(0xFFF5EBDA),
                deepGreenBanner = Color(0xFF1A3A63),
                hairline = Color(0xFFD9D8D3)
            )

            AppColorPalette.OLIVE_SANCTUARY -> lightColorScheme(
                primary = Color(0xFF3B5229),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE8EFE1),
                onPrimaryContainer = Color(0xFF233316),
                secondary = Color(0xFF7D5B30),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFF2E9DB),
                onSecondaryContainer = Color(0xFF261C0E),
                tertiary = Color(0xFF283A1B),
                onTertiary = Color.White,
                background = Color(0xFFF4F1E5),
                onBackground = Color(0xFF1C2317),
                surface = PureWhiteSurface,
                onSurface = Color(0xFF1C2317),
                surfaceVariant = Color(0xFFF9F7EF),
                onSurfaceVariant = Color(0xFF5E6556),
                outline = Color(0xFFDCD8C7),
                outlineVariant = Color(0xFFDCD8C7),
                error = AlertRed,
                onError = OnAlert,
                errorContainer = AlertSoft,
                onErrorContainer = AlertRed
            ) to QafilahExtendedColors(
                warningContainer = Color(0xFFF2E9DB),
                onWarning = Color(0xFF7D5B30),
                successContainer = Color(0xFFE8EFE1),
                onSuccess = Color(0xFF283A1B),
                beigePanel = Color(0xFFF9F7EF),
                beigeCanvasDeep = Color(0xFFE8E3D0),
                sacredGold = Color(0xFF7D5B30),
                sacredGoldContainer = Color(0xFFF2E9DB),
                deepGreenBanner = Color(0xFF3B5229),
                hairline = Color(0xFFDCD8C7)
            )
        }
    }

    // Dark themes per palette
    return when (palette) {
        AppColorPalette.HARAMAIN_EMERALD -> darkColorScheme(
            primary = DarkEmerald,
            onPrimary = DarkOnEmerald,
            primaryContainer = DarkEmeraldContainer,
            onPrimaryContainer = DarkInk,
            secondary = Color(0xFFD6BC8B),
            onSecondary = Color(0xFF281E0B),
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
        ) to QafilahExtendedColors(
            warningContainer = Color(0xFF3A2C12),
            onWarning = Color(0xFFE0C285),
            successContainer = DarkEmeraldContainer,
            onSuccess = DarkEmerald,
            beigePanel = DarkSurfaceHigh,
            beigeCanvasDeep = Color(0xFF08110D),
            sacredGold = Color(0xFFD6BC8B),
            sacredGoldContainer = Color(0xFF332815),
            deepGreenBanner = Color(0xFF0E3827),
            hairline = DarkLine
        )

        AppColorPalette.KAABA_GOLD -> darkColorScheme(
            primary = Color(0xFFE2C070),
            onPrimary = Color(0xFF231A05),
            primaryContainer = Color(0xFF3C3016),
            onPrimaryContainer = Color(0xFFF7EEDB),
            secondary = Color(0xFFC7B07B),
            onSecondary = Color(0xFF221A09),
            secondaryContainer = Color(0xFF2B2418),
            onSecondaryContainer = Color(0xFFF3EBDC),
            background = Color(0xFF100F0C),
            onBackground = Color(0xFFF5EFE2),
            surface = Color(0xFF1A1712),
            onSurface = Color(0xFFF5EFE2),
            surfaceVariant = Color(0xFF252119),
            onSurfaceVariant = Color(0xFFC0B6A2),
            outline = Color(0xFF3A3325),
            outlineVariant = Color(0xFF3A3325),
            error = DarkAlert,
            onError = Color(0xFF47100B),
            errorContainer = DarkAlertContainer,
            onErrorContainer = DarkAlert
        ) to QafilahExtendedColors(
            warningContainer = Color(0xFF3C3016),
            onWarning = Color(0xFFE8C97E),
            successContainer = Color(0xFF163D2B),
            onSuccess = Color(0xFF7DD2A4),
            beigePanel = Color(0xFF252119),
            beigeCanvasDeep = Color(0xFF0B0A08),
            sacredGold = Color(0xFFE2C070),
            sacredGoldContainer = Color(0xFF352A13),
            deepGreenBanner = Color(0xFF221C12),
            hairline = Color(0xFF3A3325)
        )

        AppColorPalette.MADINAH_TEAL -> darkColorScheme(
            primary = Color(0xFF69D0D7),
            onPrimary = Color(0xFF032629),
            primaryContainer = Color(0xFF114246),
            onPrimaryContainer = Color(0xFFE2F3F4),
            secondary = Color(0xFFD4C096),
            onSecondary = Color(0xFF261E0E),
            secondaryContainer = Color(0xFF1B2E31),
            onSecondaryContainer = Color(0xFFECF1F0),
            background = Color(0xFF0A1517),
            onBackground = Color(0xFFEDF2F1),
            surface = Color(0xFF112124),
            onSurface = Color(0xFFEDF2F1),
            surfaceVariant = Color(0xFF1A2F33),
            onSurfaceVariant = Color(0xFFB3C3C4),
            outline = Color(0xFF274247),
            outlineVariant = Color(0xFF274247),
            error = DarkAlert,
            onError = Color(0xFF47100B),
            errorContainer = DarkAlertContainer,
            onErrorContainer = DarkAlert
        ) to QafilahExtendedColors(
            warningContainer = Color(0xFF382C16),
            onWarning = Color(0xFFDFC793),
            successContainer = Color(0xFF114246),
            onSuccess = Color(0xFF69D0D7),
            beigePanel = Color(0xFF1A2F33),
            beigeCanvasDeep = Color(0xFF071012),
            sacredGold = Color(0xFFD4C096),
            sacredGoldContainer = Color(0xFF2F2818),
            deepGreenBanner = Color(0xFF0B393E),
            hairline = Color(0xFF274247)
        )

        AppColorPalette.SAFA_SANDSTONE -> darkColorScheme(
            primary = Color(0xFFE4B387),
            onPrimary = Color(0xFF2D1906),
            primaryContainer = Color(0xFF4B3019),
            onPrimaryContainer = Color(0xFFF6EBE0),
            secondary = Color(0xFF82CEAE),
            onSecondary = Color(0xFF09281B),
            secondaryContainer = Color(0xFF2D2219),
            onSecondaryContainer = Color(0xFFF3EAE0),
            background = Color(0xFF16100B),
            onBackground = Color(0xFFF5ECE2),
            surface = Color(0xFF211811),
            onSurface = Color(0xFFF5ECE2),
            surfaceVariant = Color(0xFF2D2218),
            onSurfaceVariant = Color(0xFFC5B4A3),
            outline = Color(0xFF463527),
            outlineVariant = Color(0xFF463527),
            error = DarkAlert,
            onError = Color(0xFF47100B),
            errorContainer = DarkAlertContainer,
            onErrorContainer = DarkAlert
        ) to QafilahExtendedColors(
            warningContainer = Color(0xFF422C17),
            onWarning = Color(0xFFE6BA90),
            successContainer = Color(0xFF173F2E),
            onSuccess = Color(0xFF82CEAE),
            beigePanel = Color(0xFF2D2218),
            beigeCanvasDeep = Color(0xFF100B07),
            sacredGold = Color(0xFF82CEAE),
            sacredGoldContainer = Color(0xFF183629),
            deepGreenBanner = Color(0xFF442A14),
            hairline = Color(0xFF463527)
        )

        AppColorPalette.ROYAL_SAPPHIRE -> darkColorScheme(
            primary = Color(0xFF8FB8EE),
            onPrimary = Color(0xFF091D38),
            primaryContainer = Color(0xFF173359),
            onPrimaryContainer = Color(0xFFE5EDF9),
            secondary = Color(0xFFDBBE86),
            onSecondary = Color(0xFF291E09),
            secondaryContainer = Color(0xFF1D283B),
            onSecondaryContainer = Color(0xFFECEFF6),
            background = Color(0xFF0B111A),
            onBackground = Color(0xFFEEF0F6),
            surface = Color(0xFF131C2B),
            onSurface = Color(0xFFEEF0F6),
            surfaceVariant = Color(0xFF1D293D),
            onSurfaceVariant = Color(0xFFB3BDCD),
            outline = Color(0xFF2C3D59),
            outlineVariant = Color(0xFF2C3D59),
            error = DarkAlert,
            onError = Color(0xFF47100B),
            errorContainer = DarkAlertContainer,
            onErrorContainer = DarkAlert
        ) to QafilahExtendedColors(
            warningContainer = Color(0xFF392D15),
            onWarning = Color(0xFFE2C68C),
            successContainer = Color(0xFF153E2D),
            onSuccess = Color(0xFF7CD1A4),
            beigePanel = Color(0xFF1D293D),
            beigeCanvasDeep = Color(0xFF070C13),
            sacredGold = Color(0xFFDBBE86),
            sacredGoldContainer = Color(0xFF322814),
            deepGreenBanner = Color(0xFF132B4B),
            hairline = Color(0xFF2C3D59)
        )

        AppColorPalette.OLIVE_SANCTUARY -> darkColorScheme(
            primary = Color(0xFFA9CD8A),
            onPrimary = Color(0xFF17250C),
            primaryContainer = Color(0xFF2E421E),
            onPrimaryContainer = Color(0xFFEAF2E3),
            secondary = Color(0xFFD6BA8E),
            onSecondary = Color(0xFF281D0D),
            secondaryContainer = Color(0xFF242D1C),
            onSecondaryContainer = Color(0xFFEEEFE6),
            background = Color(0xFF0F140B),
            onBackground = Color(0xFFF0EFE5),
            surface = Color(0xFF182012),
            onSurface = Color(0xFFF0EFE5),
            surfaceVariant = Color(0xFF222C1A),
            onSurfaceVariant = Color(0xFFBABFA8),
            outline = Color(0xFF344229),
            outlineVariant = Color(0xFF344229),
            error = DarkAlert,
            onError = Color(0xFF47100B),
            errorContainer = DarkAlertContainer,
            onErrorContainer = DarkAlert
        ) to QafilahExtendedColors(
            warningContainer = Color(0xFF3A2D17),
            onWarning = Color(0xFFE0C494),
            successContainer = Color(0xFF2E421E),
            onSuccess = Color(0xFFA9CD8A),
            beigePanel = Color(0xFF222C1A),
            beigeCanvasDeep = Color(0xFF0A0E07),
            sacredGold = Color(0xFFD6BA8E),
            sacredGoldContainer = Color(0xFF322918),
            deepGreenBanner = Color(0xFF273919),
            hairline = Color(0xFF344229)
        )
    }
}
