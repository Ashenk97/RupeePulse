@file:Suppress("MatchingDeclarationName")

package lk.rupeepulse.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.ui.format.categoryIconOptions
import lk.rupeepulse.app.ui.transactions.sheetFieldColors

@Suppress("MatchingDeclarationName")
data class CategoryDraft(
    val id: Long?,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val income: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorSheet(
    initial: CategoryDraft,
    onDismiss: () -> Unit,
    onSave: (CategoryDraft) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var iconName by rememberSaveable { mutableStateOf(initial.iconName) }
    var colorHex by rememberSaveable { mutableStateOf(initial.colorHex) }
    var income by rememberSaveable { mutableStateOf(initial.income) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ElevatedContainer,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SheetInset)
                    .padding(bottom = SheetInset),
            verticalArrangement = Arrangement.spacedBy(RowGap),
        ) {
            Text(
                text = if (initial.id == null) "Create category" else "Edit category",
                style = MaterialTheme.typography.titleLarge,
                color = PrimaryText,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                singleLine = true,
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(FieldRadius),
            )
            RowIncome(income = income, onIncome = { income = it })
            IconPicker(selected = iconName, onSelect = { iconName = it })
            ColorPicker(selected = colorHex, onSelect = { colorHex = it })
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    onSave(CategoryDraft(initial.id, name.trim(), iconName, colorHex, income))
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) {
                Text("Save category")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconPicker(
    selected: String,
    onSelect: (String) -> Unit,
) {
    Text("Icon", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(RowGap), verticalArrangement = Arrangement.spacedBy(RowGap)) {
        categoryIconOptions.forEach { option ->
            Surface(
                modifier = Modifier.size(Badge).clickable { onSelect(option.name) },
                shape = CircleShape,
                color = if (selected == option.name) IncomeGreen else SurfaceCard,
                contentColor = if (selected == option.name) OledBlack else PrimaryText,
            ) {
                Icon(imageVector = option.icon, contentDescription = option.name, modifier = Modifier.padding(IconPad))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPicker(
    selected: String,
    onSelect: (String) -> Unit,
) {
    Text("Color", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(RowGap)) {
        SWATCHES.forEach { hex ->
            Surface(
                modifier = Modifier.size(Badge).clip(CircleShape).clickable { onSelect(hex) },
                shape = CircleShape,
                color = Color(android.graphics.Color.parseColor(hex)),
                border = BorderStroke(if (selected == hex) 2.dp else 0.dp, PrimaryText),
            ) {}
        }
    }
}

@Composable
private fun RowIncome(
    income: Boolean,
    onIncome: (Boolean) -> Unit,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (income) "Income category" else "Expense category",
            color = PrimaryText,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = income, onCheckedChange = onIncome)
    }
}

private val SWATCHES =
    listOf(
        "#FF8A65",
        "#00E676",
        "#38BDF8",
        "#FBBF24",
        "#C084FC",
        "#F472B6",
        "#34D399",
        "#FF5252",
        "#9CA3AF",
        "#F5F5F7",
    )

private val SheetInset = 20.dp
private val RowGap = 8.dp
private val Badge = 44.dp
private val IconPad = 10.dp
private val FieldRadius = 16.dp
