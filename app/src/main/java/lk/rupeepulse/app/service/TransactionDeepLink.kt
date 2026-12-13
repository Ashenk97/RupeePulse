package lk.rupeepulse.app.service

import android.net.Uri
import kotlinx.serialization.Serializable

@Serializable
data class EditCategoryRoute(
    val transactionId: Long,
)

@Serializable
data class LedgerDetailRoute(
    val transactionId: Long,
)

object TransactionDeepLink {
    const val BASE_PATH: String = "rupeepulse://transaction"
    const val DETAIL_PATH: String = "rupeepulse://ledger"

    fun categoryUri(transactionId: Long): Uri = Uri.parse("$BASE_PATH/$transactionId")

    fun detailLink(transactionId: Long): String = "$DETAIL_PATH/$transactionId"

    fun detailUri(transactionId: Long): Uri = Uri.parse(detailLink(transactionId))
}
