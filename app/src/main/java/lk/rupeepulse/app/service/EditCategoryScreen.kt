package lk.rupeepulse.app.service

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import java.util.Locale
import javax.inject.Inject

data class CategoryChoice(
    val id: Long,
    val name: String,
    val colorHex: String,
)

data class EditCategoryUiState(
    val merchant: String = "",
    val amountLabel: String = "",
    val categories: List<CategoryChoice> = emptyList(),
    val selectedCategoryId: Long? = null,
    val missing: Boolean = false,
)

@HiltViewModel
class EditCategoryViewModel
    @Inject
    constructor(
        private val transactionDao: TransactionDao,
        categoryDao: CategoryDao,
        savedStateHandle: SavedStateHandle,
    ) : ViewModel() {
        private val transactionId = savedStateHandle.toRoute<EditCategoryRoute>().transactionId
        private val selectedCategoryId = MutableStateFlow<Long?>(null)

        val uiState: StateFlow<EditCategoryUiState> =
            combine(
                categoryDao.observeAll(),
                flow { emit(transactionDao.getById(transactionId)) },
                selectedCategoryId,
            ) { categories, transaction, picked ->
                if (transaction == null) {
                    EditCategoryUiState(missing = true)
                } else {
                    EditCategoryUiState(
                        merchant = transaction.merchantClean,
                        amountLabel = formatLedgerAmount(transaction.amountCents),
                        categories =
                            categories.map { category ->
                                CategoryChoice(
                                    id = category.id,
                                    name = category.name,
                                    colorHex = category.colorHex,
                                )
                            },
                        selectedCategoryId = picked ?: transaction.categoryId,
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EditCategoryUiState())

        fun select(
            categoryId: Long,
            onSaved: () -> Unit,
        ) {
            viewModelScope.launch {
                transactionDao.updateCategory(transactionId, categoryId)
                selectedCategoryId.value = categoryId
                onSaved()
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditCategoryScreen(
    onBack: () -> Unit,
    viewModel: EditCategoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = OledBlack,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Edit category") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                        )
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.missing) {
                Text(
                    text = "This transaction is no longer on the device.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SecondaryText,
                )
            } else {
                Text(
                    text = state.merchant.ifBlank { "Merchant" },
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText,
                )
                Text(
                    text = state.amountLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                )
                state.categories.forEach { category ->
                    val selected = category.id == state.selectedCategoryId
                    Surface(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.select(category.id, onBack) },
                        color = SurfaceCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (selected) IncomeGreen else Hairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(8.dp)
                                        .background(parseHex(category.colorHex), CircleShape),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = category.name,
                                color = PrimaryText,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = IncomeGreen,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatLedgerAmount(amountCents: Long): String {
    val absolute = if (amountCents < 0) -amountCents else amountCents
    val rupees = absolute / 100
    val fraction = (absolute % 100).toInt()
    val amount = String.format(Locale.US, "%,d.%02d", rupees, fraction)
    return "LKR $amount"
}

private fun parseHex(hex: String): Color {
    val normalized = hex.removePrefix("#")
    val argb =
        when (normalized.length) {
            6 -> "FF$normalized"
            8 -> normalized
            else -> "FF9CA3AF"
        }
    return Color(argb.toLong(16))
}
