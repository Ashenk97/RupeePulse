package lk.rupeepulse.app.ui.paste

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import lk.rupeepulse.app.core.domain.PasteSmsUseCase
import lk.rupeepulse.app.core.domain.PasteSummary
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import javax.inject.Inject

@HiltViewModel
class PasteSmsViewModel
    @Inject
    constructor(
        private val pasteSms: PasteSmsUseCase,
    ) : ViewModel() {
        private val summary = MutableStateFlow<PasteSummary?>(null)
        val result: StateFlow<PasteSummary?> = summary

        fun preview(rawText: String) = pasteSms.preview(rawText)

        fun paste(rawText: String) {
            viewModelScope.launch {
                summary.value = pasteSms.paste(rawText)
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasteSmsScreen(
    onBack: () -> Unit,
    viewModel: PasteSmsViewModel = hiltViewModel(),
) {
    val result by viewModel.result.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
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
                title = { Text("Paste SMS") },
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
            Text(
                text = "Paste one or more bank messages. Blank lines and sender headers split them.",
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Bank SMS") },
                minLines = 8,
                colors = fieldColors,
                shape = RoundedCornerShape(16.dp),
            )
            Button(
                onClick = { viewModel.paste(text) },
                enabled = text.isNotBlank(),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = IncomeGreen,
                        contentColor = OledBlack,
                        disabledContainerColor = Hairline,
                        disabledContentColor = SecondaryText,
                    ),
            ) {
                Text("Add to ledger")
            }
            result?.let { summary ->
                Text(
                    text =
                        "Added ${summary.addedCount} · Duplicates ${summary.duplicateCount} · " +
                            "Ignored ${summary.ignoredCount}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = PrimaryText,
                )
            }
        }
    }
}
