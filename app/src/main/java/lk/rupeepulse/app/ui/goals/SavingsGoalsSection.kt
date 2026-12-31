package lk.rupeepulse.app.ui.goals

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lk.rupeepulse.app.core.domain.parseAmountCents
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.theme.TransferBlue
import lk.rupeepulse.app.ui.components.EmptyBudgetsIllustration
import lk.rupeepulse.app.ui.components.OledEmptyState
import lk.rupeepulse.app.ui.format.lkr
import lk.rupeepulse.app.ui.transactions.centsToKeypad
import lk.rupeepulse.app.ui.transactions.sheetFieldColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalsSection(
    modifier: Modifier = Modifier,
    viewModel: SavingsGoalsViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    var creating by rememberSaveable { mutableStateOf(false) }
    var fundingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val funding = state.goals.find { it.id == fundingId }
    val editing = state.goals.find { it.id == editingId }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Savings goals",
                style = MaterialTheme.typography.titleMedium,
                color = PrimaryText,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { creating = true }) {
                Text("New goal", color = TransferBlue)
            }
        }
        if (state.goals.isEmpty()) {
            OledEmptyState(
                illustration = { EmptyBudgetsIllustration(accent = TransferBlue) },
                title = "No jars yet",
                subtitle = "Add one and set money aside on payday.",
                actionLabel = "New goal",
                onAction = { creating = true },
            )
        }
        state.goals.forEach { goal ->
            GoalCard(
                goal = goal,
                onAddFunds = { fundingId = goal.id },
                onEdit = { editingId = goal.id },
            )
        }
    }
    GoalSheets(
        sheets =
            GoalSheetState(
                creating = creating,
                funding = funding,
                editing = editing,
                accounts = state.accounts.map { it.id to it.displayName },
            ),
        viewModel = viewModel,
        onCloseCreate = { creating = false },
        onCloseFund = { fundingId = null },
        onCloseEdit = { editingId = null },
    )
}

private data class GoalSheetState(
    val creating: Boolean,
    val funding: SavingsGoalUi?,
    val editing: SavingsGoalUi?,
    val accounts: List<Pair<Long, String>>,
)

@Composable
private fun GoalSheets(
    sheets: GoalSheetState,
    viewModel: SavingsGoalsViewModel,
    onCloseCreate: () -> Unit,
    onCloseFund: () -> Unit,
    onCloseEdit: () -> Unit,
) {
    if (sheets.creating) {
        NewGoalSheet(
            accounts = sheets.accounts,
            onDismiss = onCloseCreate,
            onCreate = { title, targetCents, months, accountId ->
                viewModel.create(title, targetCents, months, accountId)
                onCloseCreate()
            },
        )
    }
    sheets.funding?.let { goal ->
        AddFundsSheet(
            goal = goal,
            onDismiss = onCloseFund,
            onAdd = { cents ->
                viewModel.addFunds(goal.id, cents)
                onCloseFund()
            },
        )
    }
    sheets.editing?.let { goal ->
        EditGoalSheet(
            goal = goal,
            accounts = sheets.accounts,
            onDismiss = onCloseEdit,
            onSave = { title, targetCents, months, accountId ->
                viewModel.update(goal.id, title, targetCents, months, accountId)
                onCloseEdit()
            },
            onDelete = {
                viewModel.delete(goal.id)
                onCloseEdit()
            },
        )
    }
}

@Composable
private fun GoalCard(
    goal: SavingsGoalUi,
    onAddFunds: () -> Unit,
    onEdit: () -> Unit,
) {
    val color = parseHex(goal.colorHex)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceCard,
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GoalRing(progress = goal.progress, color = color)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(goal.title, style = MaterialTheme.typography.titleMedium, color = PrimaryText)
                Text(
                    text = "${lkr(goal.savedAmountCents)} of ${lkr(goal.targetAmountCents)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                )
                Text(
                    text =
                        when {
                            goal.savedAmountCents >= goal.targetAmountCents &&
                                goal.targetAmountCents > 0L -> "Goal reached"
                            goal.monthlyCents == null -> "No target date"
                            else -> "Need ${lkr(goal.monthlyCents)} / month"
                        },
                    style = MaterialTheme.typography.labelLarge,
                    color = color,
                )
                Row {
                    TextButton(onClick = onAddFunds) {
                        Text("+ Add Funds", color = TransferBlue)
                    }
                    TextButton(onClick = onEdit) {
                        Text("Edit", color = SecondaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalRing(
    progress: Float,
    color: Color,
) {
    val animated by animateFloatAsState(targetValue = progress, animationSpec = tween(700), label = "goalRing")
    Canvas(modifier = Modifier.size(72.dp)) {
        val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = Hairline,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            style = stroke,
        )
        if (animated > 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                style = stroke,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFundsSheet(
    goal: SavingsGoalUi,
    onDismiss: () -> Unit,
    onAdd: (Long) -> Unit,
) {
    var amount by rememberSaveable(goal.id) {
        mutableStateOf(
            goal.monthlyCents
                ?.takeIf { it > 0L }
                ?.let(::centsToKeypad)
                .orEmpty(),
        )
    }
    val cents = parseAmountCents(amount)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ElevatedContainer,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(goal.title, style = MaterialTheme.typography.titleLarge, color = PrimaryText)
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Amount") },
                singleLine = true,
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(16.dp),
            )
            Button(
                onClick = { cents?.let(onAdd) },
                enabled = cents != null && cents > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = TransferBlue, contentColor = OledBlack),
            ) {
                Text("+ Add Funds")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NewGoalSheet(
    accounts: List<Pair<Long, String>>,
    onDismiss: () -> Unit,
    onCreate: (String, Long, Int?, Long?) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    var months by rememberSaveable { mutableIntStateOf(0) }
    var accountId by rememberSaveable { mutableStateOf<Long?>(null) }
    val targetCents = parseAmountCents(target)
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
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("New goal", style = MaterialTheme.typography.titleLarge, color = PrimaryText)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Title") },
                singleLine = true,
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(16.dp),
            )
            OutlinedTextField(
                value = target,
                onValueChange = { target = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Target") },
                singleLine = true,
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(16.dp),
            )
            Text("Target date", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "None", 6 to "6 mo", 12 to "12 mo", 24 to "24 mo").forEach { (value, label) ->
                    FilterChip(
                        selected = months == value,
                        onClick = { months = value },
                        label = { Text(label) },
                    )
                }
            }
            if (accounts.isNotEmpty()) {
                Text("Linked account", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = accountId == null,
                        onClick = { accountId = null },
                        label = { Text("None") },
                    )
                    accounts.forEach { (id, name) ->
                        FilterChip(
                            selected = accountId == id,
                            onClick = { accountId = id },
                            label = { Text(name) },
                        )
                    }
                }
            }
            Button(
                onClick = {
                    val parsed = targetCents ?: return@Button
                    onCreate(title, parsed, months.takeIf { it > 0 }, accountId)
                },
                enabled = title.isNotBlank() && targetCents != null && targetCents > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = TransferBlue, contentColor = OledBlack),
            ) {
                Text("Save goal")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditGoalSheet(
    goal: SavingsGoalUi,
    accounts: List<Pair<Long, String>>,
    onDismiss: () -> Unit,
    onSave: (String, Long, Int, Long?) -> Unit,
    onDelete: () -> Unit,
) {
    var title by rememberSaveable(goal.id) { mutableStateOf(goal.title) }
    var target by rememberSaveable(goal.id) { mutableStateOf(centsToKeypad(goal.targetAmountCents)) }
    var months by rememberSaveable(goal.id) { mutableIntStateOf(KEEP_DATE) }
    var accountId by rememberSaveable(goal.id) { mutableStateOf(goal.linkedAccountId) }
    val targetCents = parseAmountCents(target)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ElevatedContainer,
    ) {
        EditGoalForm(
            draft = EditGoalDraft(title, target, months, accountId, accounts),
            canSave = title.isNotBlank() && targetCents != null && targetCents > 0L,
            actions =
                EditGoalActions(
                    onTitle = { title = it },
                    onTarget = { target = it },
                    onMonths = { months = it },
                    onAccount = { accountId = it },
                    onSave = onSave@{
                        val parsed = targetCents ?: return@onSave
                        onSave(title, parsed, months, accountId)
                    },
                    onDelete = onDelete,
                ),
        )
    }
}

private data class EditGoalDraft(
    val title: String,
    val target: String,
    val months: Int,
    val accountId: Long?,
    val accounts: List<Pair<Long, String>>,
)

private data class EditGoalActions(
    val onTitle: (String) -> Unit,
    val onTarget: (String) -> Unit,
    val onMonths: (Int) -> Unit,
    val onAccount: (Long?) -> Unit,
    val onSave: () -> Unit,
    val onDelete: () -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditGoalForm(
    draft: EditGoalDraft,
    canSave: Boolean,
    actions: EditGoalActions,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Edit goal", style = MaterialTheme.typography.titleLarge, color = PrimaryText)
        OutlinedTextField(
            value = draft.title,
            onValueChange = actions.onTitle,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Title") },
            singleLine = true,
            colors = sheetFieldColors(),
            shape = RoundedCornerShape(16.dp),
        )
        OutlinedTextField(
            value = draft.target,
            onValueChange = actions.onTarget,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Target") },
            singleLine = true,
            colors = sheetFieldColors(),
            shape = RoundedCornerShape(16.dp),
        )
        Text("Target date", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DATE_CHOICES.forEach { (value, label) ->
                FilterChip(
                    selected = draft.months == value,
                    onClick = { actions.onMonths(value) },
                    label = { Text(label) },
                )
            }
        }
        GoalAccountChips(draft, actions.onAccount)
        Button(
            onClick = actions.onSave,
            enabled = canSave,
            colors = ButtonDefaults.buttonColors(containerColor = TransferBlue, contentColor = OledBlack),
        ) {
            Text("Save goal")
        }
        TextButton(onClick = actions.onDelete) {
            Text("Delete goal", color = SecondaryText)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalAccountChips(
    draft: EditGoalDraft,
    onAccount: (Long?) -> Unit,
) {
    if (draft.accounts.isEmpty()) return
    Text("Linked account", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = draft.accountId == null,
            onClick = { onAccount(null) },
            label = { Text("None") },
        )
        draft.accounts.forEach { (id, name) ->
            FilterChip(
                selected = draft.accountId == id,
                onClick = { onAccount(id) },
                label = { Text(name) },
            )
        }
    }
}

private const val KEEP_DATE = -1
private val DATE_CHOICES = listOf(-1 to "Keep", 0 to "None", 6 to "6 mo", 12 to "12 mo", 24 to "24 mo")

private fun parseHex(hex: String): Color {
    val normalized = hex.removePrefix("#")
    val argb =
        when (normalized.length) {
            6 -> "FF$normalized"
            8 -> normalized
            else -> "FF38BDF8"
        }
    return Color(argb.toLong(16))
}
