package lk.rupeepulse.app.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val MidnightColorScheme =
    darkColorScheme(
        primary = AquaCyan,
        onPrimary = PillInk,
        primaryContainer = Color(0xFF083344),
        onPrimaryContainer = AquaCyan,
        secondary = CobaltBlue,
        onSecondary = TextPrimary,
        secondaryContainer = Color(0xFF102A4A),
        onSecondaryContainer = CobaltBlue,
        tertiary = TealMint,
        onTertiary = PillInk,
        error = CoralSoft,
        onError = PillInk,
        errorContainer = Color(0xFF3F1218),
        onErrorContainer = CoralSoft,
        background = MidnightCanvas,
        onBackground = TextPrimary,
        surface = NavySurface,
        onSurface = TextPrimary,
        surfaceVariant = NavySurfaceElevated,
        onSurfaceVariant = TextSecondary,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = MidnightCanvas,
        surfaceContainerLow = MidnightCanvas,
        surfaceContainer = NavySurface,
        surfaceContainerHigh = NavySurfaceElevated,
        surfaceContainerHighest = NavySurfaceElevated,
        outline = NavyBorderRim,
        outlineVariant = NavyTrackMuted,
        inverseSurface = TextPrimary,
        inverseOnSurface = MidnightCanvas,
        scrim = Color(0xCC07131E),
    )

private val DaylightColorScheme =
    lightColorScheme(
        primary = AquaCyan,
        onPrimary = PillInk,
        primaryContainer = Color(0xFFD7F6FB),
        onPrimaryContainer = DeepCerulean,
        secondary = CobaltBlue,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDCE8FA),
        onSecondaryContainer = DeepCerulean,
        tertiary = TealMint,
        onTertiary = PillInk,
        error = CoralSoft,
        onError = Color.White,
        background = DaylightCanvas,
        onBackground = DaylightTextPrimary,
        surface = DaylightCard,
        onSurface = DaylightTextPrimary,
        surfaceVariant = DaylightTrack,
        onSurfaceVariant = DaylightTextSecondary,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = DaylightCanvas,
        surfaceContainerLow = DaylightCanvas,
        surfaceContainer = DaylightCard,
        surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color.White,
        outline = DaylightBorder,
        outlineVariant = DaylightTrack,
        inverseSurface = NavySurface,
        inverseOnSurface = TextPrimary,
        scrim = Color(0x6607131E),
    )

@Composable
fun RupeePulseTheme(
    daylight: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalRupeePulseColors provides if (daylight) DaylightColors else MidnightColors) {
        MaterialTheme(
            colorScheme = if (daylight) DaylightColorScheme else MidnightColorScheme,
            typography = RupeePulseTypography,
            content = content,
        )
    }
}
