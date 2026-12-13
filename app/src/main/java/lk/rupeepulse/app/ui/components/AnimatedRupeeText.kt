package lk.rupeepulse.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import lk.rupeepulse.app.ui.format.HIDDEN_LKR
import lk.rupeepulse.app.ui.format.LocalHideBalances

@Composable
fun AnimatedRupeeText(
    text: String,
    style: TextStyle,
    color: Color,
    isBalanceHidden: Boolean = LocalHideBalances.current,
) {
    val shown = if (isBalanceHidden) HIDDEN_LKR else text
    val digits = style.copy(fontFeatureSettings = "tnum")
    Row {
        shown.forEachIndexed { index, character ->
            key(shown.length - index) {
                AnimatedContent(
                    targetState = character,
                    transitionSpec = {
                        (slideInVertically { height -> height } + fadeIn()) togetherWith
                            (slideOutVertically { height -> -height } + fadeOut())
                    },
                    label = "rupeeDigit$index",
                ) { digit ->
                    Text(
                        text = digit.toString(),
                        style = digits,
                        color = color,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
