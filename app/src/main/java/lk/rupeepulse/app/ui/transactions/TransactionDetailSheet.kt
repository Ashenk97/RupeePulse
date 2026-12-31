package lk.rupeepulse.app.ui.transactions

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.SplitEntryEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.LedgerEditor
import lk.rupeepulse.app.core.domain.SplitManager
import lk.rupeepulse.app.core.domain.SplitOutcome
import lk.rupeepulse.app.core.domain.TransactionEdits
import lk.rupeepulse.app.core.domain.normalizeTags
import lk.rupeepulse.app.core.storage.ReceiptStorageManager
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.ui.format.lkr
import javax.inject.Inject

data class TransactionDetailUi(
    val transaction: TransactionEntity? = null,
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val splits: List<SplitEntryEntity> = emptyList(),
    val notice: String? = null,
)

@HiltViewModel
class TransactionDetailViewModel
    @Inject
    constructor(
        private val transactionDao: TransactionDao,
        private val editor: LedgerEditor,
        private val splitManager: SplitManager,
        accountDao: AccountDao,
        categoryDao: CategoryDao,
        splitDao: SplitDao,
        private val storage: ReceiptStorageManager,
    ) : ViewModel() {
        private val transaction = MutableStateFlow<TransactionEntity?>(null)
        private val notice = MutableStateFlow<String?>(null)

        val ui: StateFlow<TransactionDetailUi> =
            combine(
                transaction,
                accountDao.observeActiveAccounts(),
                categoryDao.observeAll(),
                splitDao.observeAll(),
                notice,
            ) { current, accounts, categories, splits, message ->
                TransactionDetailUi(current, accounts, categories, splits, message)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionDetailUi())

        fun load(id: Long) {
            viewModelScope.launch {
                transaction.value = transactionDao.getById(id)
            }
        }

        fun setExcludedFromBudget(
            id: Long,
            excluded: Boolean,
        ) {
            viewModelScope.launch {
                transactionDao.setExcludedFromBudget(id, excluded)
                transaction.value = transactionDao.getById(id)
            }
        }

        fun save(
            edits: TransactionEdits,
            onDone: () -> Unit,
        ) {
            viewModelScope.launch {
                editor.saveDetails(edits)
                onDone()
            }
        }

        fun settle(
            creditId: Long,
            entryIds: List<Long>,
        ) {
            viewModelScope.launch {
                notice.value =
                    when (val outcome = splitManager.settle(creditId, entryIds)) {
                        is SplitOutcome.Settled ->
                            "Settled ${outcome.count} ${if (outcome.count == 1) "share" else "shares"}"
                        is SplitOutcome.Rejected -> outcome.reason
                        is SplitOutcome.Saved -> null
                    }
            }
        }

        fun receiptFile(path: String?): String? = storage.resolve(path)?.absolutePath

        fun attachBitmap(
            id: Long,
            bitmap: Bitmap,
        ) {
            viewModelScope.launch {
                try {
                    storeReceipt(id, bitmap)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
        }

        fun attachUri(
            id: Long,
            uri: Uri,
        ) {
            viewModelScope.launch {
                val bitmap = withContext(Dispatchers.IO) { storage.decode(uri) } ?: return@launch
                try {
                    storeReceipt(id, bitmap)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
        }

        private suspend fun storeReceipt(
            id: Long,
            bitmap: Bitmap,
        ) {
            val previous = transaction.value?.takeIf { it.id == id }?.receiptImagePath
            val path = storage.save(bitmap)
            transactionDao.updateReceiptPath(id, path)
            if (previous != null && previous != path) storage.delete(previous)
            transaction.value = transaction.value?.copy(receiptImagePath = path)
                ?: transactionDao.getById(id)
        }
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailSheet(
    transactionId: Long,
    onDismiss: () -> Unit,
    viewModel: TransactionDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    LaunchedEffect(transactionId) { viewModel.load(transactionId) }
    val transaction = state.transaction ?: return
    var merchant by rememberSaveable(transaction.id) { mutableStateOf(transaction.merchantClean) }
    var note by rememberSaveable(transaction.id) { mutableStateOf(transaction.note.orEmpty()) }
    var tags by rememberSaveable(transaction.id) { mutableStateOf(transaction.tagsCsv.orEmpty()) }
    var accountId by rememberSaveable(transaction.id) { mutableStateOf(transaction.accountId) }
    var counterAccountId by rememberSaveable(transaction.id) { mutableStateOf(transaction.counterAccountId) }
    var categoryId by rememberSaveable(transaction.id) { mutableStateOf(transaction.categoryId) }
    var learn by rememberSaveable(transaction.id) { mutableStateOf(false) }
    var excluded by rememberSaveable(transaction.id) { mutableStateOf(transaction.excludedFromBudget) }
    var smsOpen by rememberSaveable(transaction.id) { mutableStateOf(false) }
    var splitOpen by rememberSaveable(transaction.id) { mutableStateOf(false) }
    var selectedSplits by remember(transaction.id) { mutableStateOf(emptyList<Long>()) }
    var chooseReceipt by rememberSaveable(transaction.id) { mutableStateOf(false) }
    var viewingReceipt by remember(transaction.id) { mutableStateOf(false) }
    val categoryName = state.categories.find { it.id == categoryId }?.name
    val learnLabel = "Always categorize ${merchant.ifBlank { "this merchant" }} as ${categoryName ?: "this category"}"
    val fields = sheetFieldColors()
    val capture =
        rememberReceiptCapture(
            onBitmap = { bitmap -> viewModel.attachBitmap(transaction.id, bitmap) },
            onGallery = { uri -> viewModel.attachUri(transaction.id, uri) },
        )
    val receiptAbsolute = viewModel.receiptFile(transaction.receiptImagePath)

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Transaction", style = MaterialTheme.typography.titleLarge, color = PrimaryText)
            Text(
                text = lkr(transaction.amountCents, signed = transaction.type == TransactionType.CREDIT),
                style = MaterialTheme.typography.headlineSmall,
                color = PrimaryText,
            )
            Text(
                text = "${transaction.type.name.lowercase().replaceFirstChar { it.titlecase() }} · ${
                    java.time.Instant.ofEpochMilli(transaction.timestamp)
                        .atZone(java.time.ZoneId.systemDefault())
                        .toLocalDate()
                }",
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText,
            )
            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Merchant") },
                singleLine = true,
                colors = fields,
                shape = RoundedCornerShape(16.dp),
            )
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { smsOpen = !smsOpen },
                color = SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Hairline),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (smsOpen) "Hide SMS" else "Bank SMS",
                        style = MaterialTheme.typography.titleMedium,
                        color = PrimaryText,
                    )
                    if (smsOpen) {
                        Text(
                            text =
                                transaction.rawBody?.takeIf { it.isNotBlank() } ?: "No SMS was stored for this entry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryText,
                        )
                    }
                }
            }
            Text("Account", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.accounts.forEach { account ->
                    FilterChip(
                        selected = account.id == accountId,
                        onClick = { accountId = account.id },
                        label = { Text(account.displayName) },
                    )
                }
            }
            if (transaction.counterAccountId != null) {
                Text("Other account", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.accounts.forEach { account ->
                        FilterChip(
                            selected = account.id == counterAccountId,
                            onClick = { counterAccountId = account.id },
                            label = { Text(account.displayName) },
                        )
                    }
                }
            }
            Text("Category", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.categories.forEach { category ->
                    FilterChip(
                        selected = category.id == categoryId,
                        onClick = { categoryId = category.id },
                        label = { Text(category.name) },
                    )
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp),
                label = { Text("Note") },
                colors = fields,
                shape = RoundedCornerShape(16.dp),
            )
            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("#tags") },
                placeholder = { Text("#trip, #work") },
                singleLine = true,
                colors = fields,
                shape = RoundedCornerShape(16.dp),
            )
            if (transaction.type == TransactionType.DEBIT) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = SurfaceCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Hairline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Hide from budgets",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrimaryText,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = excluded,
                            onCheckedChange = { checked ->
                                excluded = checked
                                viewModel.setExcludedFromBudget(transaction.id, checked)
                            },
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Hairline),
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = learnLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PrimaryText,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = learn,
                        onCheckedChange = { learn = it },
                        enabled = categoryId != null && merchant.isNotBlank(),
                    )
                }
            }
            if (transaction.type == TransactionType.DEBIT) {
                val billSplits = state.splits.filter { it.transactionId == transaction.id }
                Button(
                    onClick = { splitOpen = true },
                    colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
                ) {
                    Text("Split Bill")
                }
                billSplits.forEach { share ->
                    Text(
                        text =
                            "${share.personName} · ${lkr(share.owedAmountCents)}" +
                                if (share.isSettled) " · settled" else " · open",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText,
                    )
                }
            }
            if (transaction.type == TransactionType.CREDIT) {
                val openSplits = state.splits.filter { !it.isSettled }
                Text("Settle an IOU", style = MaterialTheme.typography.titleMedium, color = PrimaryText)
                if (openSplits.isEmpty()) {
                    Text(
                        text = "No open shares to link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText,
                    )
                }
                openSplits.forEach { share ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = share.id in selectedSplits,
                            onCheckedChange = { checked ->
                                selectedSplits =
                                    if (checked) {
                                        selectedSplits + share.id
                                    } else {
                                        selectedSplits - share.id
                                    }
                            },
                        )
                        Text(
                            text = "${share.personName} · ${lkr(share.owedAmountCents)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrimaryText,
                        )
                    }
                }
                if (openSplits.isNotEmpty()) {
                    Button(
                        onClick = { viewModel.settle(transaction.id, selectedSplits) },
                        enabled = selectedSplits.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
                    ) {
                        Text("Settle selected")
                    }
                }
                state.notice?.let { message ->
                    Text(message, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                }
            }
            Button(
                onClick = {
                    viewModel.save(
                        TransactionEdits(
                            id = transaction.id,
                            merchantClean = merchant,
                            note = note,
                            accountId = accountId,
                            counterAccountId = counterAccountId,
                            categoryId = categoryId,
                            learnRule = learn,
                            tagsCsv = normalizeTags(tags),
                        ),
                        onDismiss,
                    )
                },
                enabled = merchant.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) {
                Text("Save")
            }
            Button(
                onClick = {
                    if (receiptAbsolute != null) viewingReceipt = true else chooseReceipt = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceCard, contentColor = PrimaryText),
            ) {
                Text("Attach / View Receipt")
            }
        }
    }
    ReceiptSourceDialog(
        visible = chooseReceipt,
        onDismiss = { chooseReceipt = false },
        capture = capture,
    )
    if (viewingReceipt && receiptAbsolute != null) {
        ReceiptPreview(
            absolutePath = receiptAbsolute,
            onClose = { viewingReceipt = false },
            onReplace = {
                viewingReceipt = false
                chooseReceipt = true
            },
        )
    }
    if (splitOpen && transaction.type == TransactionType.DEBIT) {
        SplitExpenseSheet(
            transaction = transaction,
            onDismiss = { splitOpen = false },
        )
    }
}

@Composable
internal fun sheetFieldColors() =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = IncomeGreen,
        unfocusedBorderColor = Hairline,
        focusedTextColor = PrimaryText,
        unfocusedTextColor = PrimaryText,
        cursorColor = IncomeGreen,
        focusedLabelColor = IncomeGreen,
        unfocusedLabelColor = SecondaryText,
    )
