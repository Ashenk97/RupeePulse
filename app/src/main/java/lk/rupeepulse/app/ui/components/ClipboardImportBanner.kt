package lk.rupeepulse.app.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.domain.BankClipboardOffer
import lk.rupeepulse.app.core.domain.ClipboardBankDetector
import lk.rupeepulse.app.core.domain.PasteSmsUseCase
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.ui.format.LocalHideBalances
import lk.rupeepulse.app.ui.format.formatLkr
import javax.inject.Inject

data class ClipboardOffer(
    val rawText: String,
    val amountCents: Long,
)

@HiltViewModel
class ClipboardImportViewModel
    @Inject
    constructor(
        private val detector: ClipboardBankDetector,
        private val pasteSms: PasteSmsUseCase,
    ) : ViewModel() {
        private val offerState = MutableStateFlow<ClipboardOffer?>(null)
        val offer: StateFlow<ClipboardOffer?> = offerState
        private var dismissed: String? = null

        fun inspect(raw: String?) {
            val text = raw?.trim().orEmpty()
            if (text.isEmpty() || text == dismissed) {
                if (text.isEmpty()) offerState.value = null
                return
            }
            viewModelScope.launch {
                offerState.value = detector.offer(text)?.toOffer()
            }
        }

        fun import() {
            val current = offerState.value ?: return
            dismissed = current.rawText
            offerState.value = null
            viewModelScope.launch { pasteSms.paste(current.rawText) }
        }

        fun dismiss() {
            dismissed = offerState.value?.rawText
            offerState.value = null
        }
    }

@Composable
fun ClipboardImportBanner(
    modifier: Modifier = Modifier,
    viewModel: ClipboardImportViewModel = hiltViewModel(),
) {
    val offer by viewModel.offer.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.inspect(clipboardText(context))
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val current = offer ?: return
    val hidden = LocalHideBalances.current
    Surface(
        modifier = modifier.clickable(onClick = viewModel::import),
        color = SurfaceCard,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, IncomeGreen),
    ) {
        Text(
            text = "Bank SMS detected in clipboard — Import ${formatLkr(current.amountCents, hidden = hidden)}?",
            color = PrimaryText,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

private fun BankClipboardOffer.toOffer() = ClipboardOffer(rawText, amountCents)

private fun clipboardText(context: Context): String? {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return null
    val clip = manager.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}
