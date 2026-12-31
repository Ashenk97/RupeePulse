package lk.rupeepulse.app.core.parser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.parser.model.ParseResult
import lk.rupeepulse.app.core.parser.rules.SriLankanBankParser
import lk.rupeepulse.app.core.parser.util.SmsPreFilter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

class LiveSmsParserTest {
    private val parser = SriLankanBankParser()

    @ParameterizedTest(name = "{0}")
    @MethodSource("liveParses")
    fun `parses live sri lankan bank alerts`(case: LiveParseCase) {
        val result = parser.parse(case.sender, case.body, RECEIVED_AT)
        assertTrue(result is ParseResult.Success, result.toString())
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(case.bankCode, transaction.bankCode)
        assertEquals(case.accountSuffix, transaction.accountSuffix)
        assertEquals(AccountType.valueOf(case.accountTypeHint), transaction.accountTypeHint)
        assertEquals(TransactionType.valueOf(case.type), transaction.type)
        assertEquals(case.amountCents, transaction.amountCents)
        assertEquals(case.currency, transaction.currency)
        assertEquals(case.merchantRaw, transaction.merchantRaw)
        assertEquals(case.reportedBalanceCents, transaction.reportedBalanceCents)
    }

    @Test
    fun `hnb transfer footer that mentions otp still parses`() {
        val body =
            "LKR 15,000.00 credited to Ac No:01901XXXXX91 on 29/12/26 16:07:44 " +
                "Reason:CEFT-PAY Bal:LKR 22,500.00 Protect from scams *DO NOT SHARE ACCOUNT DETAILS /OTP*"
        val result = parser.parse("HNB", body, RECEIVED_AT)
        assertTrue(result is ParseResult.Success, result.toString())
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TransactionType.TRANSFER, transaction.type)
        assertEquals(1_500_000L, transaction.amountCents)
        assertEquals("91", transaction.accountSuffix)
    }

    @Test
    fun `otp issuance stays ignored`() {
        val result =
            parser.parse(
                "DFCC Cards",
                "OTP for transaction at PAYHERE for LKR 9,000.00 is 123456. Valid for 05 mins.",
                RECEIVED_AT,
            )
        assertEquals(SmsPreFilter.SECURITY_REASON, (result as ParseResult.Ignored).reason)
    }

    @Test
    fun `card statement reminders stay ignored`() {
        val result =
            parser.parse(
                "NDB ALERTS",
                "Dear Cardholder, Your NDB Credit Card ending ****1284. Last Statement Outstanding " +
                    "as at 15-Dec-26 is Rs. 12,000.00, min payment of Rs. 1,200.00 is due by 05-Jan-27",
                RECEIVED_AT,
            )
        assertTrue(result is ParseResult.Ignored)
    }

    companion object {
        private const val RECEIVED_AT: Long = 1_735_000_000_000L
        private const val RESOURCE: String = "live_bank_sms.json"

        @JvmStatic
        fun liveParses(): List<LiveParseCase> {
            val stream =
                checkNotNull(
                    LiveSmsParserTest::class.java.classLoader?.getResourceAsStream(RESOURCE),
                ) { "Missing test resource $RESOURCE" }
            val text = stream.bufferedReader().use { it.readText() }
            return Json.decodeFromString(text)
        }
    }
}

@Serializable
data class LiveParseCase(
    val name: String,
    val sender: String,
    val body: String,
    val bankCode: String,
    val accountSuffix: String,
    val accountTypeHint: String,
    val type: String,
    val amountCents: Long,
    val merchantRaw: String,
    val currency: String = "LKR",
    val reportedBalanceCents: Long? = null,
) {
    override fun toString(): String = name
}
