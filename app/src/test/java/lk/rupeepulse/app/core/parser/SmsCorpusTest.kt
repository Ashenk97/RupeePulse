package lk.rupeepulse.app.core.parser

import lk.rupeepulse.app.core.parser.model.ParseResult
import lk.rupeepulse.app.core.parser.rules.SriLankanBankParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

class SmsCorpusTest {
    private val parser = SriLankanBankParser()

    @Test
    fun `the golden corpus covers every bank and the trap messages`() {
        val cases = SmsCorpusFixtures.load()
        assertTrue(cases.size >= 40)
        assertTrue(cases.count { it.expectedOutcome == "IGNORED" } >= 6)
        assertEquals(
            setOf("COMBANK", "SAMPATH", "HNB", "BOC", "SEYLAN", "NTB", "FRIMI", "DFCC", "NDB"),
            cases.map { it.bankCode }.filterNotNull().toSet() - "UNKNOWN",
        )
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("corpus")
    fun `golden sms matches the corpus`(case: SmsCorpusCase) {
        val result = parser.parse(case.sender, case.body, case.timestamp)
        when (case.expectedOutcome) {
            "IGNORED" -> {
                val ignored = result as ParseResult.Ignored
                case.expectedReason?.let { assertEquals(it, ignored.reason) }
            }
            "SUCCESS" -> {
                val transaction = (result as ParseResult.Success).transaction
                assertEquals(case.bankCode, transaction.bankCode)
                assertEquals(case.accountSuffix, transaction.accountSuffix)
                assertEquals(case.accountTypeHint, transaction.accountTypeHint.name)
                assertEquals(case.type, transaction.type.name)
                assertEquals(case.amountCents, transaction.amountCents)
                assertEquals(case.currency, transaction.currency)
                assertEquals(case.merchantRaw, transaction.merchantRaw)
                assertEquals(case.reportedBalanceCents, transaction.reportedBalanceCents)
            }
            else -> error("Unknown outcome ${case.expectedOutcome}")
        }
    }

    companion object {
        @JvmStatic
        fun corpus(): List<SmsCorpusCase> = SmsCorpusFixtures.load()
    }
}
