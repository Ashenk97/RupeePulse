package lk.rupeepulse.app.ui.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.DatabaseSeeder
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.domain.accountSuffixesMatch
import lk.rupeepulse.app.core.domain.normalizeAccountSuffix
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import javax.inject.Inject

@HiltViewModel
class AddAccountViewModel
    @Inject
    constructor(
        private val accountDao: AccountDao,
    ) : ViewModel() {
        private val errorState = MutableStateFlow<String?>(null)
        val error: StateFlow<String?> = errorState

        fun save(
            bankCode: String,
            suffix: String,
            nickname: String,
            type: AccountType,
            onSaved: () -> Unit,
        ) {
            val code = bankCode.trim().uppercase()
            val accountSuffix = normalizeAccountSuffix(suffix)
            if (code.isEmpty() || accountSuffix.isEmpty()) return
            if (code == DatabaseSeeder.CASH_WALLET_BANK || type == AccountType.WALLET) return
            viewModelScope.launch {
                val existing =
                    accountDao.findByBankAndSuffix(code, accountSuffix)
                        ?: accountDao.getAll().firstOrNull { account ->
                            account.bankCode == code && accountSuffixesMatch(account.accountSuffix, accountSuffix)
                        }
                if (existing != null) {
                    errorState.value = "That account is already in the ledger"
                    return@launch
                }
                accountDao.insert(
                    AccountEntity(
                        bankCode = code,
                        displayName = accountDisplayName(code, accountSuffix, nickname),
                        accountSuffix = accountSuffix,
                        accountType = type,
                        balanceCents = 0,
                    ),
                )
                errorState.value = null
                onSaved()
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddAccountScreen(
    onBack: () -> Unit,
    viewModel: AddAccountViewModel = hiltViewModel(),
) {
    var bankCode by rememberSaveable { mutableStateOf("") }
    var suffix by rememberSaveable { mutableStateOf("") }
    var nickname by rememberSaveable { mutableStateOf("") }
    var typeName by rememberSaveable { mutableStateOf(AccountType.SAVINGS.name) }
    val type = AccountType.valueOf(typeName)
    val error by viewModel.error.collectAsStateWithLifecycle()
    val fieldColors =
        OutlinedTextFieldDefaults.colors(
            focusedBorderColor = IncomeGreen,
            unfocusedBorderColor = Hairline,
            focusedTextColor = PrimaryText,
            unfocusedTextColor = PrimaryText,
            cursorColor = IncomeGreen,
            focusedLabelColor = IncomeGreen,
            unfocusedLabelColor = SecondaryText,
        )
    Scaffold(
        containerColor = OledBlack,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Add Account") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = OledBlack,
                        titleContentColor = PrimaryText,
                        navigationIconContentColor = PrimaryText,
                    ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = bankCode,
                onValueChange = { bankCode = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Bank") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(16.dp),
            )
            OutlinedTextField(
                value = suffix,
                onValueChange = { suffix = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Suffix") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(16.dp),
            )
            OutlinedTextField(
                value = nickname,
                onValueChange = { nickname = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nickname (optional)") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(16.dp),
            )
            Text(
                text = "Account type",
                style = MaterialTheme.typography.labelLarge,
                color = SecondaryText,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ADDABLE_ACCOUNT_TYPES.forEach { option ->
                    FilterChip(
                        selected = option == type,
                        onClick = { typeName = option.name },
                        label = { Text(option.name.replace('_', ' ')) },
                    )
                }
            }
            if (error != null) {
                Text(text = error.orEmpty(), color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = { viewModel.save(bankCode, suffix, nickname, type, onBack) },
                enabled = bankCode.isNotBlank() && suffix.isNotBlank(),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = IncomeGreen,
                        contentColor = OledBlack,
                        disabledContainerColor = Hairline,
                        disabledContentColor = SecondaryText,
                    ),
            ) {
                Text("Save account")
            }
        }
    }
}

internal fun accountDisplayName(
    bankCode: String,
    suffix: String,
    nickname: String,
): String {
    val nick = nickname.trim()
    return nick.ifEmpty { "$bankCode **$suffix" }
}

private val ADDABLE_ACCOUNT_TYPES =
    listOf(
        AccountType.SAVINGS,
        AccountType.CURRENT,
        AccountType.CREDIT_CARD,
    )
