package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParseResult
import lk.rupeepulse.app.core.parser.util.SmsPreFilter

class SriLankanBankParser(
    private val rules: List<BankParserRule> = DEFAULT_RULES,
) {
    fun parse(
        sender: String,
        body: String,
        timestamp: Long,
    ): ParseResult = parse(rawBody = body, timestamp = timestamp, senderId = sender)

    fun parse(
        rawBody: String,
        timestamp: Long,
        senderId: String = "",
    ): ParseResult {
        val body = rawBody.replace(Regex("\\s+"), " ").trim()
        SmsPreFilter.rejectionReason(body)?.let { reason ->
            return ParseResult.Ignored(reason)
        }
        for (rule in rules) {
            val transaction = rule.tryParse(body, timestamp, senderId, rawBody)
            if (transaction != null) {
                return ParseResult.Success(transaction)
            }
        }
        return ParseResult.Ignored("No matching bank rule")
    }

    companion object {
        val DEFAULT_RULES: List<BankParserRule> =
            listOf(
                ComBankParserRule,
                SampathParserRule,
                HnbParserRule,
                BocParserRule,
                SeylanParserRule,
                NtbParserRule,
                FrimiParserRule,
                PeoplesParserRule,
                NsbParserRule,
                NdbParserRule,
                DfccParserRule,
                StanChartParserRule,
                GenericSlBankParserRule,
            )
    }
}
