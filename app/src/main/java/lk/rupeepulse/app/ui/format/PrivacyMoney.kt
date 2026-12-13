package lk.rupeepulse.app.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalHideBalances = staticCompositionLocalOf { false }

@Composable
fun lkr(
    cents: Long,
    signed: Boolean = false,
): String = formatLkr(cents, signed = signed, hidden = LocalHideBalances.current)
