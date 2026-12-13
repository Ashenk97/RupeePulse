package lk.rupeepulse.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText

@Composable
fun CategoriesRulesScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var categoryDraft by remember { mutableStateOf<CategoryDraft?>(null) }
    SettingsSubScaffold(title = "Categories & Rules", onBack = onBack) {
        SectionCard("Categories") {
            Button(
                onClick = { categoryDraft = CategoryDraft(null, "", "category", "#34D399", false) },
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) {
                Text("Create / Edit Category")
            }
            state.categories.forEach { category ->
                Text(
                    text = category.name,
                    color = PrimaryText,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.clickable { categoryDraft = category.toDraft() },
                )
            }
        }
        SectionCard("Merchant rules") {
            if (state.rules.isEmpty()) {
                Text("No learned rules yet", color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            }
            state.rules.forEach { rule ->
                RuleRow(rule = rule, onDelete = { viewModel.deleteRule(rule.id) })
            }
        }
        SectionCard("Budget cycle") { BudgetCycleSection() }
    }
    categoryDraft?.let { draft ->
        CategoryEditorSheet(
            initial = draft,
            onDismiss = { categoryDraft = null },
            onSave = { next ->
                viewModel.saveCategory(next)
                categoryDraft = null
            },
        )
    }
}

private fun SettingsCategory.toDraft(): CategoryDraft =
    CategoryDraft(
        id = id,
        name = name,
        iconName = iconName,
        colorHex = colorHex,
        income = income,
    )

@Composable
private fun RuleRow(
    rule: SettingsRule,
    onDelete: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(rule.cleanName, color = PrimaryText, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${rule.keyword} · ${rule.categoryName}" + if (rule.learned) " · Learned" else "",
                color = SecondaryText,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = "Delete rule", tint = ExpenseRed)
        }
    }
}
