package lk.rupeepulse.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lk.rupeepulse.app.BuildConfig
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.domain.parseAmountCents
import lk.rupeepulse.app.core.security.AirGapCheck
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.debug.BankSmsPreset
import lk.rupeepulse.app.service.NotificationAccessHelper
import lk.rupeepulse.app.ui.budgets.centsToInput
import lk.rupeepulse.app.ui.format.lkr
import lk.rupeepulse.app.ui.security.readTextFile
import lk.rupeepulse.app.ui.security.writeTextFile
import lk.rupeepulse.app.ui.transactions.sheetFieldColors

@Composable
fun SettingsScreen(
    onOpenSubscriptions: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var accessGranted by remember { mutableStateOf(NotificationAccessHelper.isAccessGranted(context)) }
    var resumeToken by remember { mutableIntStateOf(0) }
    var airGap by remember { mutableStateOf<List<AirGapCheck>>(emptyList()) }
    var editing by remember { mutableStateOf<SettingsAccount?>(null) }
    var categoryDraft by remember { mutableStateOf<CategoryDraft?>(null) }
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    DisposableEffect(lifecycleOwner, context) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    accessGranted = NotificationAccessHelper.isAccessGranted(context)
                    resumeToken += 1
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val exportCsv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch { writeTextFile(context, uri, viewModel.exportAllCsv()) }
        }
    val exportJson =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch { writeTextFile(context, uri, viewModel.exportBackup()) }
        }
    val openJson =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            pendingRestore = readTextFile(context, uri)
        }
    val authenticators =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val biometricStatus =
        when (BiometricManager.from(context).canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS ->
                "Fingerprint, face, or device PIN. The ledger locks when you leave the app"
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Set a PIN or fingerprint in system settings first"
            else -> "This device can't confirm it's you"
        }

    LaunchedEffect(resumeToken) {
        val listener = accessGranted
        airGap =
            withContext(Dispatchers.IO) {
                readAirGapChecks(context, viewModel.keystoreBacking(), listener)
            }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard(title = "Security & Air-Gap Status") {
            if (airGap.isEmpty()) {
                Text("Checking this device…", color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            }
            airGap.forEach { check ->
                AirGapRow(check)
            }
        }
        SectionCard(title = "Privacy") {
            ToggleRow(
                title = "Biometric lock",
                detail = biometricStatus,
                checked = state.biometricEnabled,
                onChecked = viewModel::setBiometricLock,
            )
            ToggleRow(
                title = "Hide balances",
                detail = "Mask amounts as LKR ••••••",
                checked = state.hideBalances,
                onChecked = viewModel::setHideBalances,
            )
        }
        SectionCard(title = "Budget cycle") {
            BudgetCycleSection()
        }
        SectionCard(title = "SMS notification access") {
            Text(
                text = if (accessGranted) "Listener service: enabled" else "Listener service: not enabled",
                style = MaterialTheme.typography.bodyMedium,
                color = if (accessGranted) IncomeGreen else SecondaryText,
            )
            Text(
                text =
                    if (accessGranted) {
                        "Bank alerts are logged on this device"
                    } else {
                        "RupeePulse is not receiving bank notifications"
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText,
            )
            if (!accessGranted) {
                Button(
                    onClick = { context.startActivity(NotificationAccessHelper.settingsIntent()) },
                    colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
                ) {
                    Text("Grant SMS Notification Access")
                }
            }
        }
        if (BuildConfig.DEBUG) {
            SectionCard(title = "Simulate Bank SMS") {
                Text(
                    text =
                        "Preset alerts use the live ingestion path, so the ledger, " +
                            "budgets, and home-screen widget update.",
                    color = SecondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                )
                BankSmsPreset.entries.forEach { preset ->
                    Button(
                        onClick = { viewModel.simulateBankSms(preset) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
                    ) {
                        Text(preset.label)
                    }
                }
            }
        }
        SectionCard(title = "Subscriptions") {
            Text(
                text = "Bills that repeat are listed with a due date and a reminder two days before.",
                color = SecondaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = onOpenSubscriptions,
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) {
                Text("View monthly bills")
            }
        }
        SectionCard(title = "Bank accounts") {
            if (state.accounts.isEmpty()) {
                Text("No accounts yet", color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            }
            state.accounts.forEach { account ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { editing = account },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(account.displayName, color = PrimaryText, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (account.archived) "Archived" else account.type.name,
                            color = SecondaryText,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Text(lkr(account.balanceCents), color = PrimaryText, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        SectionCard(title = "Categories") {
            Button(
                onClick = {
                    categoryDraft = CategoryDraft(null, "", "category", "#00E676", false)
                },
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) {
                Text("Create / Edit Category")
            }
            state.categories.forEach { category ->
                Text(
                    text = category.name,
                    color = PrimaryText,
                    style = MaterialTheme.typography.titleMedium,
                    modifier =
                        Modifier.clickable {
                            categoryDraft =
                                CategoryDraft(
                                    id = category.id,
                                    name = category.name,
                                    iconName = category.iconName,
                                    colorHex = category.colorHex,
                                    income = category.income,
                                )
                        },
                )
            }
        }
        SectionCard(title = "Merchant rules") {
            if (state.rules.isEmpty()) {
                Text("No learned rules yet", color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            }
            state.rules.forEach { rule ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.cleanName, color = PrimaryText, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${rule.keyword} · ${rule.categoryName}" + if (rule.learned) " · Learned" else "",
                            color = SecondaryText,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    IconButton(onClick = { viewModel.deleteRule(rule.id) }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete rule", tint = ExpenseRed)
                    }
                }
            }
        }
        SectionCard(title = "Exchange rates") {
            Text(
                text = "LKR per 1 unit of foreign currency",
                color = SecondaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
            state.rates.forEach { (code, value) ->
                RateRow(code = code, initial = value, onSave = { viewModel.saveRate(code, it) })
            }
        }
        ListenerHealthSection()
        EncryptedBackupSection()
        MergeAccountSection()
        SectionCard(title = "Export and backup") {
            Text(
                text = state.notice ?: "CSV is the filtered ledger. JSON is the full backup.",
                color = if (state.notice == null) SecondaryText else IncomeGreen,
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = { exportCsv.launch("rupeepulse-transactions.csv") },
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) { Text("Export CSV") }
            Button(
                onClick = { exportJson.launch("rupeepulse-backup.json") },
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) { Text("Export JSON backup") }
            TextButton(onClick = { openJson.launch(arrayOf("application/json", "text/*")) }) {
                Text("Restore backup", color = SecondaryText)
            }
        }
    }
    editing?.let { account ->
        AccountEditor(
            account = account,
            onDismiss = { editing = null },
            onSave = { name, balance, limit, archived, statementDay, dueDay ->
                viewModel.saveAccount(account.id, name, balance, limit, archived, statementDay, dueDay)
                editing = null
            },
        )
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
    pendingRestore?.let { raw ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            containerColor = lk.rupeepulse.app.core.theme.ElevatedContainer,
            title = { Text("Replace this ledger?", color = PrimaryText) },
            text = {
                Text(
                    "Restore overwrites accounts, categories, rules, and transactions on this phone.",
                    color = SecondaryText,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val body = raw
                        pendingRestore = null
                        scope.launch { viewModel.restore(body) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("Cancel", color = SecondaryText) }
            },
        )
    }
}

@Composable
private fun AirGapRow(check: AirGapCheck) {
    Column {
        Text(
            text = check.label,
            color = if (check.ok) IncomeGreen else ExpenseRed,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(check.detail, color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = PrimaryText)
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    detail: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = PrimaryText, style = MaterialTheme.typography.titleMedium)
            Text(detail, color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun RateRow(
    code: String,
    initial: String,
    onSave: (String) -> Unit,
) {
    var text by remember(code, initial) { mutableStateOf(initial) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            label = { Text(code) },
            singleLine = true,
            colors = sheetFieldColors(),
            shape = RoundedCornerShape(16.dp),
        )
        TextButton(onClick = { onSave(text) }) { Text("Save", color = IncomeGreen) }
    }
}

@Composable
private fun AccountEditor(
    account: SettingsAccount,
    onDismiss: () -> Unit,
    onSave: (String, Long, Long?, Boolean, Int?, Int?) -> Unit,
) {
    var name by remember(account.id) { mutableStateOf(account.displayName) }
    var balance by remember(account.id) { mutableStateOf(centsToInput(account.balanceCents)) }
    var limit by remember(account.id) { mutableStateOf(account.creditLimitCents?.let(::centsToInput).orEmpty()) }
    var statementDay by remember(account.id) { mutableStateOf(account.statementDayOfMonth?.toString().orEmpty()) }
    var dueDay by remember(account.id) { mutableStateOf(account.dueDayOfMonth?.toString().orEmpty()) }
    var archived by remember(account.id) { mutableStateOf(account.archived) }
    val balanceCents = parseAmountCents(balance)
    val limitCents = if (limit.isBlank()) null else parseAmountCents(limit)
    val statement = statementDay.toIntOrNull()
    val due = dueDay.toIntOrNull()
    val daysValid =
        account.type != AccountType.CREDIT_CARD ||
            (
                (statementDay.isBlank() || (statement != null && statement in 1..28)) &&
                    (dueDay.isBlank() || (due != null && due in 1..28))
            )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = lk.rupeepulse.app.core.theme.ElevatedContainer,
        title = { Text(account.displayName, color = PrimaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                )
                OutlinedTextField(
                    value = balance,
                    onValueChange = { balance = it },
                    label = { Text("Balance") },
                    singleLine = true,
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                )
                if (account.type == AccountType.CREDIT_CARD) {
                    OutlinedTextField(
                        value = limit,
                        onValueChange = { limit = it },
                        label = { Text("Credit limit") },
                        singleLine = true,
                        colors = sheetFieldColors(),
                        shape = RoundedCornerShape(16.dp),
                    )
                    OutlinedTextField(
                        value = statementDay,
                        onValueChange = { statementDay = it },
                        label = { Text("Statement day (1–28)") },
                        singleLine = true,
                        colors = sheetFieldColors(),
                        shape = RoundedCornerShape(16.dp),
                    )
                    OutlinedTextField(
                        value = dueDay,
                        onValueChange = { dueDay = it },
                        label = { Text("Due day (1–28)") },
                        singleLine = true,
                        colors = sheetFieldColors(),
                        shape = RoundedCornerShape(16.dp),
                    )
                }
                ToggleRow(
                    title = "Archived",
                    detail = "Hidden from the dashboard",
                    checked = archived,
                    onChecked = { archived = it },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    balanceCents?.let {
                        onSave(
                            name,
                            it,
                            limitCents,
                            archived,
                            statementDay.toIntOrNull()?.takeIf { day -> day in 1..28 },
                            dueDay.toIntOrNull()?.takeIf { day -> day in 1..28 },
                        )
                    }
                },
                enabled =
                    name.isNotBlank() && balanceCents != null && (limit.isBlank() || limitCents != null) && daysValid,
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SecondaryText) }
        },
    )
}
