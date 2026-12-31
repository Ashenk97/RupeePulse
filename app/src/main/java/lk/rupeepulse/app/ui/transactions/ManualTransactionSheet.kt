package lk.rupeepulse.app.ui.transactions

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lk.rupeepulse.app.core.database.DatabaseSeeder
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.LedgerEditor
import lk.rupeepulse.app.core.domain.ManualEntry
import lk.rupeepulse.app.core.domain.appendExpression
import lk.rupeepulse.app.core.domain.evaluateAmountCents
import lk.rupeepulse.app.core.ocr.ReceiptOcrExtractor
import lk.rupeepulse.app.core.ocr.ReceiptScan
import lk.rupeepulse.app.core.storage.ReceiptStorageManager
import lk.rupeepulse.app.core.theme.BalanceAmountStyle
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.time.AppClock
import javax.inject.Inject

@HiltViewModel
class ManualTransactionViewModel
    @Inject
    constructor(
        private val editor: LedgerEditor,
        private val accountDao: AccountDao,
        private val clock: AppClock,
        private val storage: ReceiptStorageManager,
        private val ocr: ReceiptOcrExtractor,
    ) : ViewModel() {
        val accounts: StateFlow<List<AccountEntity>> =
            accountDao
                .observeActiveAccounts()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        fun save(
            entry: ManualEntry,
            daysAgo: Int,
            onDone: () -> Unit,
        ) {
            viewModelScope.launch {
                val stamp = clock.now() - daysAgo.coerceIn(0, MAX_BACKDATE_DAYS).toLong() * DAY_MILLIS
                editor.recordManual(entry.copy(timestamp = stamp))
                onDone()
            }
        }

        fun useCashWallet(onReady: (Long) -> Unit) {
            viewModelScope.launch {
                val existing =
                    accountDao.findByBankAndSuffix(
                        DatabaseSeeder.CASH_WALLET_BANK,
                        DatabaseSeeder.CASH_WALLET_SUFFIX,
                    ) ?: accounts.value.firstOrNull { it.accountType == AccountType.WALLET }
                val id =
                    existing?.id ?: accountDao.insert(
                        AccountEntity(
                            bankCode = DatabaseSeeder.CASH_WALLET_BANK,
                            displayName = DatabaseSeeder.CASH_WALLET_NAME,
                            accountSuffix = DatabaseSeeder.CASH_WALLET_SUFFIX,
                            accountType = AccountType.WALLET,
                            balanceCents = 0,
                        ),
                    )
                onReady(id)
            }
        }

        fun scanBitmap(
            bitmap: Bitmap,
            onReady: (ReceiptScan, String) -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    val scan = ocr.read(bitmap)
                    val path = storage.save(bitmap)
                    onReady(scan, path)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
        }

        fun scanUri(
            uri: Uri,
            onReady: (ReceiptScan, String) -> Unit,
        ) {
            viewModelScope.launch {
                val bitmap = withContext(Dispatchers.IO) { storage.decode(uri) } ?: return@launch
                try {
                    val scan = ocr.read(bitmap)
                    val path = storage.save(bitmap)
                    onReady(scan, path)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManualTransactionSheet(
    initialType: TransactionType,
    onDismiss: () -> Unit,
    viewModel: ManualTransactionViewModel = hiltViewModel(),
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    var typeName by rememberSaveable { mutableStateOf(initialType.name) }
    var amount by rememberSaveable { mutableStateOf("0") }
    var merchant by rememberSaveable { mutableStateOf("") }
    var receiptPath by rememberSaveable { mutableStateOf<String?>(null) }
    var chooseReceipt by rememberSaveable { mutableStateOf(false) }
    var scanNote by rememberSaveable { mutableStateOf<String?>(null) }
    var accountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var counterId by rememberSaveable { mutableStateOf<Long?>(null) }
    var daysAgo by rememberSaveable { mutableStateOf(0) }
    val type = TransactionType.valueOf(typeName)
    val cents = evaluateAmountCents(amount)
    val selectedAccount = accountId ?: accounts.firstOrNull()?.id
    val selectedCounter = counterId ?: accounts.getOrNull(1)?.id

    fun applyScan(
        scan: ReceiptScan,
        path: String,
    ) {
        receiptPath = path
        if (scan.amountCents != null) amount = centsToKeypad(scan.amountCents)
        if (!scan.merchant.isNullOrBlank()) merchant = scan.merchant
        scanNote =
            if (scan.amountCents == null && scan.merchant.isNullOrBlank()) {
                "Couldn't read a total from that image."
            } else {
                null
            }
    }
    val capture =
        rememberReceiptCapture(
            onBitmap = { bitmap ->
                viewModel.scanBitmap(bitmap, ::applyScan)
            },
            onGallery = { uri ->
                viewModel.scanUri(uri, ::applyScan)
            },
        )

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
            Text(
                text =
                    when (type) {
                        TransactionType.DEBIT -> "Add Expense"
                        TransactionType.CREDIT -> "Add Income"
                        TransactionType.TRANSFER -> "Transfer"
                    },
                style = MaterialTheme.typography.titleLarge,
                color = PrimaryText,
            )
            Text(
                text = "LKR ${amount.ifBlank { "0" }}",
                style = BalanceAmountStyle,
                color = PrimaryText,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { option ->
                    FilterChip(
                        selected = option == type,
                        onClick = { typeName = option.name },
                        label = {
                            Text(
                                when (option) {
                                    TransactionType.DEBIT -> "Expense"
                                    TransactionType.CREDIT -> "Income"
                                    TransactionType.TRANSFER -> "Transfer"
                                },
                            )
                        },
                    )
                }
                FilterChip(
                    selected = accounts.find { it.id == selectedAccount }?.accountType == AccountType.WALLET,
                    onClick = { viewModel.useCashWallet { accountId = it } },
                    label = { Text("Cash Wallet") },
                )
            }
            Text("Account", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.forEach { account ->
                    FilterChip(
                        selected = account.id == selectedAccount,
                        onClick = { accountId = account.id },
                        label = { Text(account.displayName) },
                    )
                }
            }
            if (type == TransactionType.TRANSFER) {
                Text("To account", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    accounts.forEach { account ->
                        FilterChip(
                            selected = account.id == selectedCounter,
                            onClick = { counterId = account.id },
                            label = { Text(account.displayName) },
                        )
                    }
                }
            }
            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Merchant") },
                singleLine = true,
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(16.dp),
            )
            Text("Date", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Today", 1 to "Yesterday", 2 to "2 days ago").forEach { (value, label) ->
                    FilterChip(
                        selected = daysAgo == value,
                        onClick = { daysAgo = value },
                        label = { Text(label) },
                    )
                }
            }
            Button(
                onClick = { chooseReceipt = true },
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceCard, contentColor = PrimaryText),
            ) {
                Text("Scan Receipt")
            }
            scanNote?.let { message ->
                Text(message, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
            }
            ExpressionKeypad(onKey = { key -> amount = appendExpression(amount, key) })
            Button(
                onClick = {
                    val from = selectedAccount ?: return@Button
                    val parsed = cents ?: return@Button
                    viewModel.save(
                        ManualEntry(
                            type = type,
                            amountCents = parsed,
                            merchant = merchant,
                            accountId = from,
                            counterAccountId = if (type == TransactionType.TRANSFER) selectedCounter else null,
                            categoryId = null,
                            note = null,
                            timestamp = 0,
                            receiptImagePath = receiptPath,
                        ),
                        daysAgo,
                        onDismiss,
                    )
                },
                enabled =
                    cents != null &&
                        cents > 0 &&
                        selectedAccount != null &&
                        (
                            type != TransactionType.TRANSFER ||
                                (selectedCounter != null && selectedCounter != selectedAccount)
                        ),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = IncomeGreen,
                        contentColor = OledBlack,
                        disabledContainerColor = Hairline,
                        disabledContentColor = SecondaryText,
                    ),
            ) {
                Text("Save")
            }
        }
    }
    ReceiptSourceDialog(
        visible = chooseReceipt,
        onDismiss = { chooseReceipt = false },
        capture = capture,
    )
}

internal fun applyKey(
    current: String,
    key: String,
): String =
    when (key) {
        "⌫" -> current.dropLast(1).ifEmpty { "0" }
        "." -> if (current.contains('.')) current else "$current."
        else -> {
            val next = if (current == "0") key else current + key
            val fraction = next.substringAfter('.', "")
            if (fraction.length > 2) current else next
        }
    }

private const val HOURS_PER_DAY = 24L
private const val MINUTES_PER_HOUR = 60L
private const val SECONDS_PER_MINUTE = 60L
private const val MILLIS_PER_SECOND = 1000L
private const val MAX_BACKDATE_DAYS = 30
private const val DAY_MILLIS = HOURS_PER_DAY * MINUTES_PER_HOUR * SECONDS_PER_MINUTE * MILLIS_PER_SECOND

internal fun centsToKeypad(cents: Long): String {
    val rupees = cents / 100
    val fraction = (cents % 100).toString().padStart(2, '0')
    return if (cents % 100 == 0L) rupees.toString() else "$rupees.$fraction"
}
