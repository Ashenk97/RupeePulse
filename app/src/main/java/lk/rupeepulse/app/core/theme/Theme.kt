package lk.rupeepulse.app.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AuroraColorScheme =
    darkColorScheme(
        primary = PrimaryMint,
        onPrimary = ObsidianBg,
        primaryContainer = Color(0xFF0B2F24),
        onPrimaryContainer = PrimaryMint,
        secondary = AccentIndigo,
        onSecondary = ObsidianBg,
        secondaryContainer = Color(0xFF1E1B4B),
        onSecondaryContainer = AccentIndigo,
        tertiary = ExpenseRose,
        onTertiary = ObsidianBg,
        error = ExpenseRose,
        onError = ObsidianBg,
        errorContainer = Color(0xFF3F1218),
        onErrorContainer = ExpenseRose,
        background = ObsidianBg,
        onBackground = TextPrimary,
        surface = SurfaceCard,
        onSurface = TextPrimary,
        surfaceVariant = SurfaceElevated,
        onSurfaceVariant = TextSecondary,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = ObsidianBg,
        surfaceContainerLow = ObsidianBg,
        surfaceContainer = SurfaceCard,
        surfaceContainerHigh = SurfaceElevated,
        surfaceContainerHighest = SurfaceElevated,
        outline = RimLightTop,
        outlineVariant = RimLightBottom,
        inverseSurface = TextPrimary,
        inverseOnSurface = ObsidianBg,
        scrim = Color(0xCC050608),
    )

@Composable
fun RupeePulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuroraColorScheme,
        typography = RupeePulseTypography,
        content = content,
    )
}
