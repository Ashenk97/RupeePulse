package lk.rupeepulse.app.core.parser

import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.parser.model.ParseResult
import lk.rupeepulse.app.core.parser.model.ParsedTransaction
import lk.rupeepulse.app.core.parser.rules.SriLankanBankParser
import lk.rupeepulse.app.core.parser.util.MoneyParser
import lk.rupeepulse.app.core.parser.util.SmsFingerprint
import lk.rupeepulse.app.core.parser.util.SmsHasher
import lk.rupeepulse.app.core.parser.util.SmsPreFilter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource

class SriLankanBankParserTest {
    private val parser = SriLankanBankParser()

    @ParameterizedTest(name = "{0}")
    @MethodSource("successfulParses")
    fun `parses sri lankan bank sms into exact cents`(case: ParseCase) {
        val result = parser.parse(case.body, RECEIVED_AT, case.senderId)

        assertTrue(result is ParseResult.Success, result.toString())
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(case.bankCode, transaction.bankCode)
        assertEquals(case.accountSuffix, transaction.accountSuffix)
        assertEquals(case.accountTypeHint, transaction.accountTypeHint)
        assertEquals(case.type, transaction.type)
        assertEquals(case.amountCents, transaction.amountCents)
        assertEquals(case.currency, transaction.currency)
        assertEquals(case.merchantRaw, transaction.merchantRaw)
        assertEquals(case.reportedBalanceCents, transaction.reportedBalanceCents)
        assertEquals(case.body, transaction.rawBody)
        assertEquals(RECEIVED_AT, transaction.timestamp)
        assertEquals(expectedHash(transaction), transaction.smsHash)
    }

    @ParameterizedTest
    @CsvSource(
        "EUR,12.50,1250",
        "GBP,8.00,800",
        "SGD,20.00,2000",
        "AUD,15.75,1575",
    )
    fun `parses foreign card currencies in minor units`(
        currency: String,
        amount: String,
        cents: Long,
    ) {
        val body = "Purchase of $currency $amount at NTUC FAIRPRICE on Card **8812. Avl Bal LKR 142,000.00"
        val transaction = success(body)

        assertEquals("COMBANK", transaction.bankCode)
        assertEquals(AccountType.CREDIT_CARD, transaction.accountTypeHint)
        assertEquals(currency, transaction.currency)
        assertEquals(cents, transaction.amountCents)
        assertEquals("NTUC FAIRPRICE", transaction.merchantRaw)
    }

    @Test
    fun `parses a foreign currency card spend in minor units`() {
        val body = "Purchase of USD 14.99 at CURSOR AI on Card **8812. Avl Bal LKR 142,000.00"
        val transaction = success(body)

        assertEquals("COMBANK", transaction.bankCode)
        assertEquals("8812", transaction.accountSuffix)
        assertEquals(AccountType.CREDIT_CARD, transaction.accountTypeHint)
        assertEquals(TransactionType.DEBIT, transaction.type)
        assertEquals(1_499L, transaction.amountCents)
        assertEquals("USD", transaction.currency)
        assertEquals("CURSOR AI", transaction.merchantRaw)
        assertEquals(14_200_000L, transaction.reportedBalanceCents)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejectedMessages")
    fun `rejects otp failures and promotional sms`(case: RejectedCase) {
        val result = parser.parse(case.body, RECEIVED_AT)

        assertTrue(result is ParseResult.Ignored, result.toString())
        assertEquals(case.reason, (result as ParseResult.Ignored).reason)
    }

    @Test
    fun `dedup hash stays inside the five minute bucket and changes outside it`() {
        assertEquals(300_000L, SmsHasher.WINDOW_MILLIS)
        val bucketStart = RECEIVED_AT / SmsHasher.WINDOW_MILLIS * SmsHasher.WINDOW_MILLIS
        val body = COMBANK_POS
        val first = success(body, bucketStart)
        val insideWindow = success(body, bucketStart + SmsHasher.WINDOW_MILLIS - 1)
        val outsideWindow = success(body, bucketStart + SmsHasher.WINDOW_MILLIS)
        val differentAmount =
            success(
                "Your A/C **4521 has been debited by LKR 3,451.00 on 12/12/2026 " +
                    "for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50",
                bucketStart,
            )

        assertEquals(first.smsHash, insideWindow.smsHash)
        assertEquals(first.smsHash, success(body, bucketStart).smsHash)
        assertNotEquals(first.smsHash, outsideWindow.smsHash)
        assertNotEquals(first.smsHash, differentAmount.smsHash)
        assertNotEquals(
            SmsHasher.hash(SmsFingerprint("COMBANK", "4521", TransactionType.DEBIT, 345_000L, bucketStart)),
            SmsHasher.hash(SmsFingerprint("COMBANK", "4521", TransactionType.CREDIT, 345_000L, bucketStart)),
        )
        assertEquals(64, first.smsHash.length)
        assertTrue(first.smsHash.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = [
            "12,450.50|1245050",
            "4500|450000",
            "14.99|1499",
            "1,200|120000",
            "0.01|1",
            "31,400.25|3140025",
            "10.005|1001",
        ],
    )
    fun `money parser converts decimal strings to cents`(
        amount: String,
        expectedCents: Long,
    ) {
        assertEquals(expectedCents, MoneyParser.toCents(amount))
    }

    @Test
    fun `money parser rejects values that are not positive decimals`() {
        assertThrows(IllegalArgumentException::class.java) { MoneyParser.toCents("nope") }
        assertThrows(IllegalArgumentException::class.java) { MoneyParser.toCents("-1.00") }
        assertThrows(IllegalArgumentException::class.java) { MoneyParser.toCents(" ") }
    }

    @Test
    fun `collapsed whitespace still parses a combank debit`() {
        val body =
            """
            Your A/C **4521 has been debited by LKR 3,450.00
            on 12/12/2026 for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50
            """.trimIndent()
        val transaction = success(body)

        assertEquals(345_000L, transaction.amountCents)
        assertEquals("POS PURCHASE KEELLS SUPER", transaction.merchantRaw)
        assertEquals(body, transaction.rawBody)
    }

    private fun success(
        body: String,
        timestamp: Long = RECEIVED_AT,
        senderId: String = "",
    ): ParsedTransaction {
        val result = parser.parse(body, timestamp, senderId)
        assertTrue(result is ParseResult.Success, result.toString())
        return (result as ParseResult.Success).transaction
    }

    private fun expectedHash(transaction: ParsedTransaction): String =
        SmsHasher.hash(
            SmsFingerprint(
                bankCode = transaction.bankCode,
                accountSuffix = transaction.accountSuffix,
                type = transaction.type,
                amountCents = transaction.amountCents,
                timestamp = transaction.timestamp,
                merchant = transaction.merchantRaw,
            ),
        )

    companion object {
        private const val RECEIVED_AT: Long = 1_735_000_000_000L
        private const val COMBANK_POS =
            "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 " +
                "for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50"

        @JvmStatic
        fun successfulParses(): List<ParseCase> =
            listOf(
                parseCase(
                    name = "ComBank POS debit",
                    body = COMBANK_POS,
                    bankCode = "COMBANK",
                    accountSuffix = "4521",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 345_000L,
                    merchantRaw = "POS PURCHASE KEELLS SUPER",
                    reportedBalanceCents = 8_421_050L,
                ),
                parseCase(
                    name = "ComBank card purchase",
                    body = "Purchase of LKR 1,850.00 at PICKME COLOMBO on Card **8812. Avl Bal LKR 142,000.00",
                    bankCode = "COMBANK",
                    accountSuffix = "8812",
                    accountTypeHint = AccountType.CREDIT_CARD,
                    type = TransactionType.DEBIT,
                    amountCents = 185_000L,
                    merchantRaw = "PICKME COLOMBO",
                    reportedBalanceCents = 14_200_000L,
                ),
                parseCase(
                    name = "ComBank CEFT fund transfer",
                    body =
                        "Your A/C **4521 has been credited with LKR 185,000.00 " +
                            "from CEFT TRANSFER. Avl Bal LKR 269,210.50",
                    bankCode = "COMBANK",
                    accountSuffix = "4521",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.TRANSFER,
                    amountCents = 18_500_000L,
                    merchantRaw = "CEFT TRANSFER",
                    reportedBalanceCents = 26_921_050L,
                ),
                parseCase(
                    name = "ComBank salary credit",
                    body = "Your A/C **4521 has been credited with LKR 185,000.00 from SALARY. Avl Bal LKR 269,210.50",
                    bankCode = "COMBANK",
                    accountSuffix = "4521",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.CREDIT,
                    amountCents = 18_500_000L,
                    merchantRaw = "SALARY",
                    reportedBalanceCents = 26_921_050L,
                ),
                parseCase(
                    name = "ComBank whole rupees without decimals",
                    body =
                        "Your A/C **4521 has been debited by LKR 4500 on 12/12/2026 " +
                            "for ATM WITHDRAWAL. Avl Bal LKR 80,000.00",
                    bankCode = "COMBANK",
                    accountSuffix = "4521",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 450_000L,
                    merchantRaw = "ATM WITHDRAWAL",
                    reportedBalanceCents = 8_000_000L,
                ),
                parseCase(
                    name = "ComBank USD card spend",
                    body = "Purchase of USD 14.99 at CURSOR AI on Card **8812. Avl Bal LKR 142,000.00",
                    bankCode = "COMBANK",
                    accountSuffix = "8812",
                    accountTypeHint = AccountType.CREDIT_CARD,
                    type = TransactionType.DEBIT,
                    amountCents = 1_499L,
                    currency = "USD",
                    merchantRaw = "CURSOR AI",
                    reportedBalanceCents = 14_200_000L,
                ),
                parseCase(
                    name = "ComBank card payment",
                    body = "Card **8812 credited with LKR 45,000.00",
                    bankCode = "COMBANK",
                    accountSuffix = "8812",
                    accountTypeHint = AccountType.CREDIT_CARD,
                    type = TransactionType.CREDIT,
                    amountCents = 4_500_000L,
                    merchantRaw = "Card Settlement",
                    reportedBalanceCents = null,
                ),
                parseCase(
                    name = "Sampath Vishwa debit",
                    body =
                        "Sampath Bank: A/C **1104 debited by Rs. 2,500.00 (VISHWA TRANSFER) " +
                            "on 12-12-2026. Avl Bal: Rs. 45,120.00",
                    bankCode = "SAMPATH",
                    accountSuffix = "1104",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.TRANSFER,
                    amountCents = 250_000L,
                    merchantRaw = "VISHWA TRANSFER",
                    reportedBalanceCents = 4_512_000L,
                ),
                parseCase(
                    name = "Sampath card purchase",
                    body = "SampathCard **3390 used for LKR 6,200.00 at CARGILLS FOOD CITY. Avail Bal: LKR 93,800.00",
                    bankCode = "SAMPATH",
                    accountSuffix = "3390",
                    accountTypeHint = AccountType.CREDIT_CARD,
                    type = TransactionType.DEBIT,
                    amountCents = 620_000L,
                    merchantRaw = "CARGILLS FOOD CITY",
                    reportedBalanceCents = 9_380_000L,
                ),
                parseCase(
                    name = "HNB account debit",
                    body = "HNB Alert: A/C **7723 Debited LKR 1,200.00 at DIALOG AXIATA. Avl Bal LKR 31,400.25",
                    bankCode = "HNB",
                    accountSuffix = "7723",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 120_000L,
                    merchantRaw = "DIALOG AXIATA",
                    reportedBalanceCents = 3_140_025L,
                ),
                parseCase(
                    name = "HNB card authorization",
                    body = "HNB Card **5510 Auth LKR 4,990.00 at UBER EATS. Avl Limit LKR 195,010.00",
                    bankCode = "HNB",
                    accountSuffix = "5510",
                    accountTypeHint = AccountType.CREDIT_CARD,
                    type = TransactionType.DEBIT,
                    amountCents = 499_000L,
                    merchantRaw = "UBER EATS",
                    reportedBalanceCents = null,
                ),
                parseCase(
                    name = "BOC ATM debit",
                    body = "BOC: A/C **9012 Debited with LKR 5,000.00 on 12/12/26 ATM WITHDRAWAL. Bal LKR 22,300.00",
                    bankCode = "BOC",
                    accountSuffix = "9012",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 500_000L,
                    merchantRaw = "ATM WITHDRAWAL",
                    reportedBalanceCents = 2_230_000L,
                ),
                parseCase(
                    name = "Seylan account debit",
                    body = "Seylan Bank: A/C **2288 debited LKR 1,250.00 at KEELLS. Avl Bal LKR 18,750.00",
                    bankCode = "SEYLAN",
                    accountSuffix = "2288",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 125_000L,
                    merchantRaw = "KEELLS",
                    reportedBalanceCents = 1_875_000L,
                ),
                parseCase(
                    name = "Seylan salary credit",
                    body = "Seylan Bank: A/C **2288 credited with Rs. 75,000.00 from SALARY. Avl Bal Rs. 93,750.00",
                    bankCode = "SEYLAN",
                    accountSuffix = "2288",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.CREDIT,
                    amountCents = 7_500_000L,
                    merchantRaw = "SALARY",
                    reportedBalanceCents = 9_375_000L,
                ),
                parseCase(
                    name = "Seylan QR payment",
                    body = "Seylan: QR Payment of LKR 750.00 to NANDOS from A/C **2288. Avl Bal LKR 18,000.00",
                    bankCode = "SEYLAN",
                    accountSuffix = "2288",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 75_000L,
                    merchantRaw = "NANDOS",
                    reportedBalanceCents = 1_800_000L,
                ),
                parseCase(
                    name = "Seylan card purchase",
                    body = "Seylan Card **4410 purchase of LKR 3,300.00 at DIALOG. Avl Bal LKR 46,700.00",
                    bankCode = "SEYLAN",
                    accountSuffix = "4410",
                    accountTypeHint = AccountType.CREDIT_CARD,
                    type = TransactionType.DEBIT,
                    amountCents = 330_000L,
                    merchantRaw = "DIALOG",
                    reportedBalanceCents = 4_670_000L,
                ),
                parseCase(
                    name = "NTB account debit",
                    body = "NTB: A/C **4455 debited Rs. 3,200.00 for POS KEELLS. Avl Bal Rs. 18,400.00",
                    bankCode = "NTB",
                    accountSuffix = "4455",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 320_000L,
                    merchantRaw = "POS KEELLS",
                    reportedBalanceCents = 1_840_000L,
                ),
                parseCase(
                    name = "NTB salary credit",
                    body = "NTB: A/C **4455 credited with LKR 50,000.00 from SALARY. Avl Bal LKR 68,400.00",
                    bankCode = "NTB",
                    accountSuffix = "4455",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.CREDIT,
                    amountCents = 5_000_000L,
                    merchantRaw = "SALARY",
                    reportedBalanceCents = 6_840_000L,
                ),
                parseCase(
                    name = "NTB card purchase",
                    body = "NTB Card **7781 purchase LKR 2,150.00 at UBER. Avl Limit LKR 47,850.00",
                    bankCode = "NTB",
                    accountSuffix = "7781",
                    accountTypeHint = AccountType.CREDIT_CARD,
                    type = TransactionType.DEBIT,
                    amountCents = 215_000L,
                    merchantRaw = "UBER",
                    reportedBalanceCents = null,
                ),
                parseCase(
                    name = "FriMi payment",
                    body = "FriMi: You paid LKR 850.00 to KEELLS. Avl Bal LKR 2,150.00",
                    bankCode = "FRIMI",
                    accountSuffix = "MAIN",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 85_000L,
                    merchantRaw = "KEELLS",
                    reportedBalanceCents = 215_000L,
                ),
                parseCase(
                    name = "FriMi receipt",
                    body = "FriMi: You received LKR 1,000.00 from NIMAL. Avl Bal LKR 3,150.00",
                    bankCode = "FRIMI",
                    accountSuffix = "MAIN",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.CREDIT,
                    amountCents = 100_000L,
                    merchantRaw = "NIMAL",
                    reportedBalanceCents = 315_000L,
                ),
                parseCase(
                    name = "FriMi QR payment",
                    body = "FriMi QR: Paid Rs. 450.00 to TEA SHOP. Bal Rs. 1,700.00",
                    bankCode = "FRIMI",
                    accountSuffix = "MAIN",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 45_000L,
                    merchantRaw = "TEA SHOP",
                    reportedBalanceCents = 170_000L,
                ),
                parseCase(
                    name = "FriMi payment without a reported balance",
                    body = "FriMi: You paid LKR 850.00 to KEELLS.",
                    bankCode = "FRIMI",
                    accountSuffix = "MAIN",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 85_000L,
                    merchantRaw = "KEELLS",
                    reportedBalanceCents = null,
                ),
                parseCase(
                    name = "DFCC sender uses the generic account rule",
                    body = "A/C **3210 debited LKR 900.00 at FOOD CITY. Avl Bal LKR 4,100.00",
                    bankCode = "DFCC",
                    accountSuffix = "3210",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 90_000L,
                    merchantRaw = "FOOD CITY",
                    reportedBalanceCents = 410_000L,
                    senderId = "DFCC-ALERT",
                ),
                parseCase(
                    name = "NDB credit uses the generic account rule",
                    body = "NDB: A/C **6543 credited with LKR 15,000.00 from SALARY. Avl Bal LKR 40,000.00",
                    bankCode = "NDB",
                    accountSuffix = "6543",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.CREDIT,
                    amountCents = 1_500_000L,
                    merchantRaw = "SALARY",
                    reportedBalanceCents = 4_000_000L,
                ),
                parseCase(
                    name = "Unknown sender still parses a standard account sms",
                    body = "Alert: A/C **9999 debited LKR 10.00 at CORNER SHOP. Avl Bal LKR 20.00",
                    bankCode = "UNKNOWN",
                    accountSuffix = "9999",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 1_000L,
                    merchantRaw = "CORNER SHOP",
                    reportedBalanceCents = 2_000L,
                ),
                parseCase(
                    name = "Cargills debit without a suffix lands on the unassigned account",
                    body = "Cargills Bank: Your account has been debited LKR 1,250.00 at KEELLS. Avl Bal LKR 8,000.00",
                    bankCode = "CARGILLS",
                    accountSuffix = "MAIN",
                    accountTypeHint = AccountType.SAVINGS,
                    type = TransactionType.DEBIT,
                    amountCents = 125_000L,
                    merchantRaw = "KEELLS",
                    reportedBalanceCents = 800_000L,
                    senderId = "CARGILLS",
                ),
            )

        @JvmStatic
        fun rejectedMessages(): List<RejectedCase> =
            listOf(
                RejectedCase(
                    "Your OTP is 482193. Do not share it.",
                    SmsPreFilter.SECURITY_REASON,
                ),
                RejectedCase(
                    "Your one time password is 559911.",
                    SmsPreFilter.SECURITY_REASON,
                ),
                RejectedCase(
                    "HNB verification code 102938.",
                    SmsPreFilter.SECURITY_REASON,
                ),
                RejectedCase(
                    "Never share the CVV printed on your card.",
                    SmsPreFilter.SECURITY_REASON,
                ),
                RejectedCase(
                    "Your PIN is 4488. Do not share it with anyone.",
                    SmsPreFilter.SECURITY_REASON,
                ),
                RejectedCase(
                    "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 " +
                        "for POS PURCHASE KEELLS SUPER. OTP 123456. Avl Bal LKR 84,210.50",
                    SmsPreFilter.SECURITY_REASON,
                ),
                RejectedCase(
                    "Your A/C **4521 purchase of LKR 3,450.00 at KEELLS was declined.",
                    SmsPreFilter.FAILURE_REASON,
                ),
                RejectedCase(
                    "Payment of LKR 500.00 failed at DIALOG.",
                    SmsPreFilter.FAILURE_REASON,
                ),
                RejectedCase(
                    "CEFT of LKR 2,000.00 was unsuccessful.",
                    SmsPreFilter.FAILURE_REASON,
                ),
                RejectedCase(
                    "Debit of LKR 9,000.00 stopped for insufficient funds.",
                    SmsPreFilter.FAILURE_REASON,
                ),
                RejectedCase(
                    "Enjoy exclusive offers at Keells this weekend. Visit our nearest branch.",
                    SmsPreFilter.NO_AMOUNT_REASON,
                ),
                RejectedCase(
                    "",
                    SmsPreFilter.NO_AMOUNT_REASON,
                ),
                RejectedCase(
                    "Get LKR 500 off your next grocery shop.",
                    "No matching bank rule",
                ),
            )

        private fun parseCase(
            name: String,
            body: String,
            bankCode: String,
            accountSuffix: String,
            accountTypeHint: AccountType,
            type: TransactionType,
            amountCents: Long,
            merchantRaw: String,
            reportedBalanceCents: Long?,
            currency: String = "LKR",
            senderId: String = "",
        ): ParseCase =
            ParseCase(
                name = name,
                body = body,
                bankCode = bankCode,
                accountSuffix = accountSuffix,
                accountTypeHint = accountTypeHint,
                type = type,
                amountCents = amountCents,
                currency = currency,
                merchantRaw = merchantRaw,
                reportedBalanceCents = reportedBalanceCents,
                senderId = senderId,
            )
    }
}

class ParseCase(
    val name: String,
    val body: String,
    val bankCode: String,
    val accountSuffix: String,
    val accountTypeHint: AccountType,
    val type: TransactionType,
    val amountCents: Long,
    val currency: String,
    val merchantRaw: String,
    val reportedBalanceCents: Long?,
    val senderId: String,
) {
    override fun toString(): String = name
}

class RejectedCase(
    val body: String,
    val reason: String,
) {
    override fun toString(): String = reason + ": " + body.take(48)
}
