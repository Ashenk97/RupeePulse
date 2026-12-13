package lk.rupeepulse.app.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val OledColorScheme =
    darkColorScheme(
        primary = IncomeGreen,
        onPrimary = OledBlack,
        primaryContainer = Color(0xFF00391C),
        onPrimaryContainer = IncomeGreen,
        secondary = TransferBlue,
        onSecondary = OledBlack,
        secondaryContainer = Color(0xFF083044),
        onSecondaryContainer = TransferBlue,
        tertiary = ExpenseRed,
        onTertiary = OledBlack,
        error = ExpenseRed,
        onError = OledBlack,
        errorContainer = Color(0xFF3F1212),
        onErrorContainer = ExpenseRed,
        background = OledBlack,
        onBackground = PrimaryText,
        surface = SurfaceCard,
        onSurface = PrimaryText,
        surfaceVariant = ElevatedContainer,
        onSurfaceVariant = SecondaryText,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = OledBlack,
        surfaceContainerLow = OledBlack,
        surfaceContainer = SurfaceCard,
        surfaceContainerHigh = ElevatedContainer,
        surfaceContainerHighest = ElevatedContainer,
        outline = Hairline,
        outlineVariant = Hairline,
        inverseSurface = PrimaryText,
        inverseOnSurface = OledBlack,
        scrim = Color(0xCC000000),
    )

@Composable
fun RupeePulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OledColorScheme,
        typography = RupeePulseTypography,
        content = content,
    )
}
