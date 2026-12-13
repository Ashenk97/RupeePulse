package lk.rupeepulse.app.core.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class InMemoryPaydayStore : PaydayPromptStore {
    private val state = MutableStateFlow<PaydayPrompt?>(null)
    override val prompt: Flow<PaydayPrompt?> = state
    val current: PaydayPrompt? get() = state.value

    override suspend fun publish(
        transactionId: Long,
        amountCents: Long,
    ) {
        if (transactionId <= 0L || amountCents <= 0L) return
        state.value = PaydayPrompt(transactionId, amountCents)
    }

    override suspend fun dismiss() {
        state.value = null
    }
}
