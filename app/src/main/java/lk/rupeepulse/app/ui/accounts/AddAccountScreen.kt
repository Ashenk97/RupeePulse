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
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.model.AccountType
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
        fun save(
            bankCode: String,
            suffix: String,
            type: AccountType,
            onSaved: () -> Unit,
        ) {
            val code = bankCode.trim().uppercase()
            val accountSuffix = suffix.trim()
            if (code.isEmpty() || accountSuffix.isEmpty()) return
            viewModelScope.launch {
                accountDao.insert(
                    AccountEntity(
                        bankCode = code,
                        displayName = "$code **$accountSuffix",
                        accountSuffix = accountSuffix,
                        accountType = type,
                        balanceCents = 0,
                    ),
                )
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
    var typeName by rememberSaveable { mutableStateOf(AccountType.SAVINGS.name) }
    val type = AccountType.valueOf(typeName)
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
            Text(
                text = "Account type",
                style = MaterialTheme.typography.labelLarge,
                color = SecondaryText,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountType.entries.forEach { option ->
                    FilterChip(
                        selected = option == type,
                        onClick = { typeName = option.name },
                        label = { Text(option.name.replace('_', ' ')) },
                    )
                }
            }
            Button(
                onClick = { viewModel.save(bankCode, suffix, type, onBack) },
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
