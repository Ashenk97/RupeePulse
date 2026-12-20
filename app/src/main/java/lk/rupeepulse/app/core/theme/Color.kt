package lk.rupeepulse.app.core.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Midnight Navy & Cyan-Aqua Bento Fintech palette. */

val MidnightCanvas = Color(0xFF07131E)
val NavySurface = Color(0xFF0D1E2E)
val NavySurfaceElevated = Color(0xFF13293D)
val NavyTrackMuted = Color(0xFF1B344B)
val NavyBorderRim = Color(0xFF23425E)
val PillTrackInset = Color(0xFF091724)
val PillInk = Color(0xFF041019)
val HeroNavyStart = Color(0xFF0B1C2C)
val HeroNavyEnd = Color(0xFF10283E)
val PillBarMuted = Color(0xFF253B52)

val AquaCyan = Color(0xFF22D3EE)
val BrightTurquoise = Color(0xFF06B6D4)
val CobaltBlue = Color(0xFF3B82F6)
val DeepCerulean = Color(0xFF2563EB)
val OceanSky = Color(0xFF0EA5E9)
val DeepOcean = Color(0xFF1E3A5F)
val TealMint = Color(0xFF2DD4BF)
val CoralSoft = Color(0xFFFB7185)
val UtilizationAmber = Color(0xFFFBBF24)

val DaylightCanvas = Color(0xFFEEF3F8)
val DaylightCard = Color(0xFFF8FAFC)
val DaylightTrack = Color(0xFFDCE5EF)
val DaylightBorder = Color(0xFFFFFFFF)

val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)
val DaylightTextPrimary = Color(0xFF0F172A)
val DaylightTextSecondary = Color(0xFF475569)

val DockFill = Color(0xF0091724)

val IncomeTeal = TealMint
val ExpenseRose = CoralSoft
val TransferSky = AquaCyan
val PrimaryMint = AquaCyan
val AccentIndigo = CobaltBlue

/** Compatibility aliases for screens not yet on the bento names. */
val ObsidianBg = MidnightCanvas
val SurfaceCard = NavySurface
val SurfaceElevated = NavySurfaceElevated
val RimLightTop = NavyBorderRim
val RimLightBottom = NavyTrackMuted
val OledBlack = MidnightCanvas
val ElevatedContainer = NavySurfaceElevated
val Hairline = NavyBorderRim
val IncomeGreen = AquaCyan
val ExpenseRed = CoralSoft
val TransferBlue = AquaCyan
val PrimaryText = TextPrimary
val SecondaryText = TextSecondary

val OceanDonutStops =
    listOf(
        AquaCyan,
        CobaltBlue,
        OceanSky,
        TealMint,
        DeepOcean,
    )

data class RupeePulseColors(
    val canvas: Color,
    val card: Color,
    val elevated: Color,
    val track: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val daylight: Boolean,
)

val MidnightColors =
    RupeePulseColors(
        canvas = MidnightCanvas,
        card = NavySurface,
        elevated = NavySurfaceElevated,
        track = NavyTrackMuted,
        border = NavyBorderRim,
        textPrimary = TextPrimary,
        textSecondary = TextSecondary,
        daylight = false,
    )

val DaylightColors =
    RupeePulseColors(
        canvas = DaylightCanvas,
        card = DaylightCard,
        elevated = Color.White,
        track = DaylightTrack,
        border = DaylightBorder,
        textPrimary = DaylightTextPrimary,
        textSecondary = DaylightTextSecondary,
        daylight = true,
    )

val LocalRupeePulseColors = staticCompositionLocalOf { MidnightColors }
