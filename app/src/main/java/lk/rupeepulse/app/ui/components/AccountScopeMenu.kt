package lk.rupeepulse.app.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.domain.AccountScope
import lk.rupeepulse.app.core.domain.ScopeChoice
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SurfaceCard

@Composable
fun AccountScopeMenu(
    label: String,
    choices: List<ScopeChoice>,
    onSelect: (AccountScope) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(modifier = modifier, color = SurfaceCard, shape = RoundedCornerShape(PillRadius)) {
        TextButton(onClick = { open = true }) {
            Text(text = label, color = PrimaryText, style = MaterialTheme.typography.labelLarge)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choice.label) },
                    onClick = {
                        onSelect(choice.scope)
                        open = false
                    },
                )
            }
        }
    }
}

private val PillRadius = 50.dp
