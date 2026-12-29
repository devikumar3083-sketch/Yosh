package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = PressVermilion,
    onPrimary = Color.White,
    primaryContainer = PressVermilionSoft,
    onPrimaryContainer = PressVermilionDeep,
    secondary = HalftoneCobalt,
    onSecondary = Color.White,
    secondaryContainer = HalftoneCobaltSoft,
    onSecondaryContainer = HalftoneCobaltDeep,
    tertiary = SunlitMustard,
    onTertiary = ObsidianInk,
    tertiaryContainer = SunlitMustardSoft,
    onTertiaryContainer = SunlitMustardDeep,
    background = ArchivalPaper,
    onBackground = ObsidianInk,
    surface = ArchivalPaper,
    onSurface = ObsidianInk,
    surfaceVariant = ArchivalPaperHigh,
    onSurfaceVariant = WarmSlateInk,
    surfaceContainerLowest = ArchivalPaperRaised,
    surfaceContainerLow = ArchivalPaperContainer,
    surfaceContainer = ArchivalPaperDim,
    surfaceContainerHigh = ArchivalPaperHigh,
    surfaceContainerHighest = Color(0xFFE7DAC6),
    outline = ObsidianInk,
    outlineVariant = SoftInkLine,
    error = PressVermilionDark,
    onError = Color.White,
    errorContainer = PressVermilionSoft,
    onErrorContainer = PressVermilionDeep
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF897B),
    onPrimary = Color(0xFF690005),
    primaryContainer = PressVermilionDark,
    onPrimaryContainer = PressVermilionSoft,
    secondary = Color(0xFFAEC6FF),
    onSecondary = Color(0xFF002D6F),
    secondaryContainer = HalftoneCobalt,
    onSecondaryContainer = HalftoneCobaltSoft,
    tertiary = Color(0xFFFFC95A),
    onTertiary = SunlitMustardDeep,
    tertiaryContainer = Color(0xFF5D3F00),
    onTertiaryContainer = SunlitMustardSoft,
    background = MidnightDesk,
    onBackground = ChalkPaperText,
    surface = MidnightDesk,
    onSurface = ChalkPaperText,
    surfaceVariant = MidnightRaised,
    onSurfaceVariant = MutedChalkText,
    surfaceContainerLowest = Color(0xFF100E0C),
    surfaceContainerLow = MidnightCard,
    surfaceContainer = MidnightRaised,
    surfaceContainerHigh = MidnightHigh,
    surfaceContainerHighest = Color(0xFF413B34),
    outline = ChalkPaperText.copy(alpha = 0.65f),
    outlineVariant = DarkInkBorder,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = PressVermilionSoft
)

val ComicShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun PagePanelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Use intentional editorial comic palette instead of generic dynamic colors so the brand stays bold.
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = ComicShapes,
        content = content
    )
}
